package com.stockanalyser.privateapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.text.InputType;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import android.content.Intent;
import android.os.Bundle;
import android.net.Uri;
import android.util.Base64;
import android.webkit.*;
import android.widget.Toast;
import org.json.*;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Read-only workspace, isolated from provider WebView. Local runtime performs locked analysis; no trading authority. */
public final class WorkspaceActivity extends Activity {
    private static final int IMPORT=451, EXPORT=452;
    private volatile boolean preparingExport,savingExport,exportPicker; private volatile ReportTransfer transfer; private String exportToken=""; private AssessmentCache cache; private PendingHtml pendingHtml; private int sendGeneration; private volatile int initialScreen=2;
    private WebView web;
    private JSONObject capture,catalog,report;
    private String hash,symbol,assetHtml;
    private boolean loaded,busy;
    private byte[] rawBytes;
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private WebView engineWeb; private android.widget.FrameLayout frame; private ProgressDialog progress; private JSONObject currentScope=new JSONObject();
    private String asset(String name)throws Exception{try(InputStream in=getAssets().open(name)){return new String(ExportBytes.read(in),StandardCharsets.UTF_8);}}
    private static String sha(byte[] bytes)throws Exception{StringBuilder b=new StringBuilder();for(byte x:MessageDigest.getInstance("SHA-256").digest(bytes))b.append(String.format(java.util.Locale.US,"%02x",x&255));return b.toString();}
    private static String jsString(String text){return "'"+Base64.encodeToString(text.getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP)+"'";}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        try{
            byte[] bytes=new CaptureExport(this).readLatest();rawBytes=bytes;hash=sha(bytes);JSONObject raw=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
            symbol=raw.getString("requested_symbol");
            String expected=getIntent().getStringExtra("capture_hash");if(expected!=null&&!hash.equals(expected))throw new Exception("Capture hash mismatch");
            initialScreen=getIntent().getIntExtra("screen",2);if(initialScreen<2||initialScreen>10)initialScreen=2;
            if(state!=null){initialScreen=state.getInt("screen",initialScreen);exportPicker=state.getBoolean("exportPicker",false);}
            pendingHtml=new PendingHtml(this,hash);try{cache=new AssessmentCache(this,hash,asset("private-engine.sha256").trim());report=validateResult(cache.load());}catch(Exception ignored){}
            if(!symbol.equals("EGX:"+getIntent().getStringExtra("symbol"))||!"structured_partial".equals(raw.optString("status")))throw new Exception("Capture identity mismatch");
            capture=new JSONObject();for(String key:new String[]{"requested_symbol","requested_interval","captured_at_utc","status","groups","limitations","history_coverage"})if(raw.has(key))capture.put(key,raw.get(key));
            JSONObject financial=raw.optJSONObject("financial_capture");if(financial!=null){JSONObject summary=new JSONObject();for(String key:new String[]{"status","pages_with_any_numerical_values"})if(financial.has(key))summary.put(key,financial.get(key));JSONArray pages=financial.optJSONArray("pages"),out=new JSONArray();if(pages!=null)for(int i=0;i<pages.length();i++){JSONObject page=pages.optJSONObject(i);if(page!=null){JSONObject item=new JSONObject();item.put("category",page.optString("category"));item.put("status",page.optString("status"));out.put(item);}}summary.put("pages",out);capture.put("financial_capture",summary);}
            catalog=new JSONObject(asset("workspace-catalog.json"));
            assetHtml=asset("workspace.html").replace("/* EDU_RENDERER */",asset("edu-drawLayers.js")).replace("/* STA_REPORT_BOOTSTRAP */",asset("static-report.js"));
        }catch(Exception e){Toast.makeText(this,"Cannot open verified local capture",Toast.LENGTH_LONG).show();finish();return;}
        web=new WebView(this);web.setFitsSystemWindows(true);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);s.setDomStorageEnabled(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setSafeBrowsingEnabled(true);
        web.addJavascriptInterface(new ReportBridge(),"STAExport");web.addJavascriptInterface(new ViewBridge(),"STAView");
        web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(!r.isForMainFrame())return true;Uri u=r.getUrl();if("sta-workspace".equals(u.getScheme())){if("close".equals(u.getHost())&&!preparingExport&&!savingExport&&!exportPicker)finish();else if("pine-tester".equals(u.getHost())&&!preparingExport&&!savingExport&&!exportPicker){startActivity(new Intent(WorkspaceActivity.this,TradingChartActivity.class).putExtra("symbol",symbol).putExtra("capture_hash",hash).putExtra("entry_page","tester"));}else if("assess".equals(u.getHost())){runLocal(new JSONObject());}else if("export".equals(u.getHost())){prepareHtmlExport();}else if("import".equals(u.getHost())){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,IMPORT);}}return true;}
            @Override public void onPageFinished(WebView v,String url){if(!loaded){loaded=true;send();if(report==null&&!exportPicker&&getIntent().getBooleanExtra("offer_analysis",false))runLocal(new JSONObject());}}
        });frame=new android.widget.FrameLayout(this);frame.addView(web,new android.widget.FrameLayout.LayoutParams(-1,-1));setContentView(frame);web.loadDataWithBaseURL("https://workspace.invalid/",assetHtml,"text/html","UTF-8",null);
    }
    private JSONObject workspacePayload() throws JSONException {JSONObject p=new JSONObject();p.put("capture",capture);p.put("catalog",catalog);p.put("capture_sha256",hash);p.put("report",report==null?JSONObject.NULL:report);p.put("initial_screen",initialScreen);try{p.put("view_state",new JSONObject(getSharedPreferences("view-r51",MODE_PRIVATE).getString(hash,"{}")));}catch(Exception ignored){}return p;}
    private void send(){if(!loaded||web==null)return;try{String encoded=Base64.encodeToString(workspacePayload().toString().getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP);int g=++sendGeneration;web.evaluateJavascript("window.__staPayload=[];true",v->sendChunk(encoded,0,g));}catch(Exception e){Toast.makeText(this,"Workspace data could not be presented",Toast.LENGTH_LONG).show();}}
    private void sendChunk(String data,int offset,int generation){if(generation!=sendGeneration||web==null||isFinishing()||isDestroyed())return;if(offset==data.length()){web.evaluateJavascript("window.receiveWorkspace(window.__staPayload.join(''));window.__staPayload=[];true",null);return;}int end=Math.min(offset+32768,data.length());web.evaluateJavascript("window.__staPayload.push('"+data.substring(offset,end)+"');true",v->sendChunk(data,end,generation));}
    private void cacheResult(JSONObject value){report=value;if(cache!=null)try{cache.save(value.toString().getBytes(StandardCharsets.UTF_8));}catch(Exception e){Toast.makeText(this,"Assessment available for this session only",Toast.LENGTH_LONG).show();}}
    private JSONObject validateResult(byte[] bytes)throws Exception{
        if(bytes.length>8*1024*1024)throw new Exception("Result too large");JSONObject r=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
        if(!"AT-STA-R45-READONLY-RESULT-1".equals(r.optString("schema"))||!symbol.equals(r.optString("symbol"))||!hash.equals(r.optString("source_sha256"))||!"NONE".equals(r.optString("authorization"))||r.optBoolean("execution_eligible",true)||r.optBoolean("production_eligible",true))throw new Exception("Result identity or authority mismatch");return r;
    }
    private void clearEngine(){if(engineWeb!=null){frame.removeView(engineWeb);engineWeb.removeJavascriptInterface("STALocal");engineWeb.destroy();engineWeb=null;}}
    private void finishRun(){busy=false;clearEngine();if(progress!=null){progress.dismiss();progress=null;}}
    private void runLocal(JSONObject override){if(busy||isFinishing())return;busy=true;try{JSONArray directory=new JSONArray(asset("company-directory.json"));for(int i=0;i<directory.length();i++){JSONObject c=directory.getJSONObject(i);if(symbol.equals("EGX:"+c.optString("symbol"))){override.put("registeredSector",c.optString("sector"));break;}}}catch(Exception ignored){}currentScope=override;progress=new ProgressDialog(this);progress.setMessage("Preparing local analytical engines…");progress.setIndeterminate(true);progress.setCancelable(false);progress.show();
        executor.submit(()->{try{java.io.File root=LocalEngine.install(this);LocalEngine local=new LocalEngine(this,root,rawBytes,override,new LocalEngine.Callback(){
            public void progress(String s){if(progress!=null&&!isFinishing())progress.setMessage(s+"…");}
            public void complete(String s){if(!busy||isFinishing()||isDestroyed())return;try{JSONObject result=validateResult(s.getBytes(StandardCharsets.UTF_8));if(!"LOCAL_R46".equals(result.optString("runtime")))throw new Exception("Invalid runtime");cacheResult(result);finishRun();send();Toast.makeText(WorkspaceActivity.this,"Local assessment complete",Toast.LENGTH_SHORT).show();}catch(Exception e){fail("Local result identity mismatch");}}
            public void fail(String s){if(!busy||isFinishing()||isDestroyed())return;finishRun();new AlertDialog.Builder(WorkspaceActivity.this).setTitle("Local assessment unavailable").setMessage(s.substring(0,Math.min(400,s.length()))).setPositiveButton("Close",null).show();}
        });runOnUiThread(()->{if(isFinishing()||isDestroyed())return;engineWeb=local.create();android.widget.FrameLayout.LayoutParams p=new android.widget.FrameLayout.LayoutParams(1,1);engineWeb.setAlpha(0f);frame.addView(engineWeb,p);engineWeb.loadUrl(LocalEngine.ORIGIN+"/local/index.html");});}catch(Exception e){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){finishRun();new AlertDialog.Builder(this).setTitle("Local engine package unavailable").setMessage("Install the complete signed R46 application, not the public build host.").setPositiveButton("Close",null).show();}});}});
    }
    private void prepareHtmlExport(){
        if(busy||preparingExport||savingExport||exportPicker||isFinishing())return;
        if(report==null){Toast.makeText(this,"Complete an assessment before exporting",Toast.LENGTH_LONG).show();return;}
        preparingExport=true;transfer=null;exportToken=java.util.UUID.randomUUID().toString();
        Toast.makeText(this,"Preparing script-free analysis report…",Toast.LENGTH_SHORT).show();
        final String token=exportToken;web.evaluateJavascript("window.deliverStaticReport('"+token+"')",answer->{if(preparingExport&&token.equals(exportToken)&&!"true".equals(answer)){preparingExport=false;transfer=null;Toast.makeText(this,"Report rendering or transfer failed; no file published",Toast.LENGTH_LONG).show();}});
    }
    private final class ViewBridge {
        @JavascriptInterface public void save(String identity,String json){if(!hash.equals(identity)||json==null||json.length()>4096||isFinishing()||isDestroyed())return;try{JSONObject v=new JSONObject(json),out=new JSONObject();for(String key:new String[]{"route","tab","ftab","range","agg","chartType","cursor","finScope","profile","cards"})if(v.has(key))out.put(key,v.get(key));int screen=v.optInt("screen",initialScreen);if(screen>=2&&screen<=10)initialScreen=screen;getSharedPreferences("view-r51",MODE_PRIVATE).edit().putString(hash,out.toString()).apply();}catch(Exception ignored){}}
    }
    private final class ReportBridge {
        private boolean allowed(String token){return preparingExport&&token!=null&&token.equals(exportToken)&&!isFinishing()&&!isDestroyed();}
        @JavascriptInterface public synchronized boolean begin(String token,String identity,int size){try{if(!allowed(token)||!hash.equals(identity)||transfer!=null)return false;transfer=new ReportTransfer(identity,size);return true;}catch(Exception e){return false;}}
        @JavascriptInterface public synchronized int append(String token,int offset,String base64){try{if(!allowed(token)||transfer==null)return -1;return transfer.append(offset,base64);}catch(Exception e){return -1;}}
        @JavascriptInterface public synchronized boolean finish(String token){try{if(!allowed(token)||transfer==null)return false;byte[] bytes=transfer.finish();transfer=null;runOnUiThread(()->publishReport(bytes));return true;}catch(Exception e){return false;}}
    }
    private void publishReport(byte[] bytes){
        preparingExport=false;if(isFinishing()||isDestroyed())return;savingExport=true;
        executor.submit(()->{try{byte[] checked=HtmlReport.validate(new String(bytes,StandardCharsets.UTF_8),hash);if(!MessageDigest.isEqual(bytes,checked))throw new IllegalArgumentException("Report encoding mismatch");
            // Android 10+ publishes only after verified read-back. No empty visible document or picker lifecycle.
            if(android.os.Build.VERSION.SDK_INT>=29){String name=new CaptureExport(this).saveHtmlDownloads(bytes,HtmlReport.filename(symbol,capture.optString("captured_at_utc")));runOnUiThread(()->{savingExport=false;if(!isDestroyed()&&!isFinishing())new AlertDialog.Builder(this).setTitle("Analysis HTML saved").setMessage("Downloads/StockAnalyser/"+name+"\n"+bytes.length+" verified bytes · no scripts").setPositiveButton("OK",null).show();});}
            else {pendingHtml.save(bytes);runOnUiThread(()->{savingExport=false;if(isDestroyed()||isFinishing())return;exportPicker=true;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/html");i.putExtra(Intent.EXTRA_TITLE,HtmlReport.filename(symbol,capture.optString("captured_at_utc")));startActivityForResult(i,EXPORT);});}
        }catch(Exception e){runOnUiThread(()->{savingExport=false;if(!isDestroyed()&&!isFinishing())Toast.makeText(this,"Report export not verified; no completed download published. Retry from Reports.",Toast.LENGTH_LONG).show();});}});
    }
    private void saveHtmlExport(int result,Intent data){
        exportPicker=false;if(pendingHtml==null)return;if(result!=RESULT_OK||data==null||data.getData()==null){pendingHtml.clear();return;}
        final Uri uri=data.getData();savingExport=true;
        executor.submit(()->{try{byte[] bytes=pendingHtml.read();if(!MessageDigest.isEqual(bytes,HtmlReport.validate(new String(bytes,StandardCharsets.UTF_8),hash)))throw new IllegalArgumentException("Report encoding mismatch");new CaptureExport(this).writeAndVerify(uri,bytes);pendingHtml.clear();runOnUiThread(()->{savingExport=false;if(!isFinishing()&&!isDestroyed())Toast.makeText(this,"Verified HTML saved · "+bytes.length+" bytes",Toast.LENGTH_LONG).show();});}catch(Exception e){runOnUiThread(()->{savingExport=false;if(!isFinishing()&&!isDestroyed())Toast.makeText(this,"Destination not verified; retry export",Toast.LENGTH_LONG).show();});}});
    }
    @Override protected void onSaveInstanceState(Bundle state){state.putInt("screen",initialScreen);state.putBoolean("exportPicker",exportPicker);super.onSaveInstanceState(state);}
    @Override public void onBackPressed(){if(!busy&&!preparingExport&&!savingExport&&!exportPicker)super.onBackPressed();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==EXPORT){saveHtmlExport(result,data);return;}if(request!=IMPORT||result!=RESULT_OK||data==null||data.getData()==null)return;
        try(InputStream in=getContentResolver().openInputStream(data.getData())){cacheResult(validateResult(ExportBytes.read(in)));send();Toast.makeText(this,"Matching research result imported (read-only)",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Result rejected: expected matching capture and read-only result schema",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onDestroy(){if(savingExport)executor.shutdown();else executor.shutdownNow();if(progress!=null)progress.dismiss();clearEngine();if(web!=null){web.removeJavascriptInterface("STAExport");web.removeJavascriptInterface("STAView");web.destroy();web=null;}super.onDestroy();}
}
