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
    private WorkspaceSession session;
    private boolean exportPending,preparingExport,savingExport;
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
            if(!symbol.equals("EGX:"+getIntent().getStringExtra("symbol"))||!"structured_partial".equals(raw.optString("status")))throw new Exception("Capture identity mismatch");
            capture=new JSONObject();for(String key:new String[]{"requested_symbol","requested_interval","captured_at_utc","status","groups","limitations","history_coverage"})if(raw.has(key))capture.put(key,raw.get(key));
            JSONObject financial=raw.optJSONObject("financial_capture");if(financial!=null){JSONObject summary=new JSONObject();for(String key:new String[]{"status","pages_with_any_numerical_values"})if(financial.has(key))summary.put(key,financial.get(key));JSONArray pages=financial.optJSONArray("pages"),out=new JSONArray();if(pages!=null)for(int i=0;i<pages.length();i++){JSONObject page=pages.optJSONObject(i);if(page!=null){JSONObject item=new JSONObject();item.put("category",page.optString("category"));item.put("status",page.optString("status"));out.put(item);}}summary.put("pages",out);capture.put("financial_capture",summary);}
            if(state!=null&&state.containsKey("workspace_hash")&&!hash.equals(state.getString("workspace_hash")))throw new Exception("Restored capture identity mismatch");
            exportPending=state!=null&&state.getBoolean("workspace_export_pending",false);
            session=new WorkspaceSession(getFilesDir(),hash,exportPending?state.getString("workspace_token"):null);
            try{report=validateResult(session.readAssessment());}catch(Exception ignored){report=null;}
            catalog=new JSONObject(asset("workspace-catalog.json"));
            assetHtml=asset("workspace.html").replace("/* EDU_RENDERER */",asset("edu-drawLayers.js")).replace("/* STA_REPORT_BOOTSTRAP */",asset("static-report.js"));
        }catch(Exception e){Toast.makeText(this,"Cannot open verified local capture",Toast.LENGTH_LONG).show();finish();return;}
        web=new WebView(this);web.setFitsSystemWindows(true);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);s.setDomStorageEnabled(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setSafeBrowsingEnabled(true);
        web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(!r.isForMainFrame())return true;Uri u=r.getUrl();if("sta-workspace".equals(u.getScheme())){if("close".equals(u.getHost()))finish();else if("assess".equals(u.getHost())){runLocal(new JSONObject());}else if("export".equals(u.getHost())){prepareHtmlExport();}else if("import".equals(u.getHost())){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,IMPORT);}}return true;}
            @Override public void onPageFinished(WebView v,String url){if(!loaded){loaded=true;send();if(report==null&&!exportPending&&getIntent().getBooleanExtra("offer_analysis",false))runLocal(new JSONObject());}}
        });frame=new android.widget.FrameLayout(this);frame.addView(web,new android.widget.FrameLayout.LayoutParams(-1,-1));setContentView(frame);web.loadDataWithBaseURL("https://workspace.invalid/",assetHtml,"text/html","UTF-8",null);
    }
    private JSONObject workspacePayload() throws JSONException {JSONObject p=new JSONObject();p.put("capture",capture);p.put("catalog",catalog);p.put("capture_sha256",hash);p.put("report",report==null?JSONObject.NULL:report);return p;}
    private void send(){if(!loaded||web==null)return;try{JSONObject p=workspacePayload();web.evaluateJavascript("window.receiveWorkspace("+jsString(p.toString())+")",null);}catch(Exception e){Toast.makeText(this,"Workspace data could not be presented",Toast.LENGTH_LONG).show();}}
    private JSONObject validateResult(byte[] bytes)throws Exception{
        if(bytes.length>8*1024*1024)throw new Exception("Result too large");JSONObject r=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
        if(!"AT-STA-R45-READONLY-RESULT-1".equals(r.optString("schema"))||!symbol.equals(r.optString("symbol"))||!hash.equals(r.optString("source_sha256"))||!"NONE".equals(r.optString("authorization"))||r.optBoolean("execution_eligible",true)||r.optBoolean("production_eligible",true))throw new Exception("Result identity or authority mismatch");return r;
    }
    private boolean rememberAssessment(JSONObject result){
        report=result;
        try{session.saveAssessment(result.toString().getBytes(StandardCharsets.UTF_8));return true;}
        catch(Exception e){return false;}
    }
    private void clearPendingExport(){
        try{session.clearPending();}catch(Exception ignored){}
        exportPending=false;
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        if(session!=null){state.putString("workspace_hash",hash);state.putString("workspace_token",session.token());state.putBoolean("workspace_export_pending",exportPending);}
    }
    private void clearEngine(){if(engineWeb!=null){frame.removeView(engineWeb);engineWeb.removeJavascriptInterface("STALocal");engineWeb.destroy();engineWeb=null;}}
    private void finishRun(){busy=false;clearEngine();if(progress!=null){progress.dismiss();progress=null;}}
    private void scopeFallback(){LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);EditText year=new EditText(this);year.setHint("Fiscal year");year.setInputType(InputType.TYPE_CLASS_NUMBER);layout.addView(year);Spinner sector=new Spinner(this);sector.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Select sector","NON_FINANCIAL","BANK"}));layout.addView(sector);new AlertDialog.Builder(this).setTitle("Financial scope needs review").setMessage("The captured statements do not identify a unique annual reporting scope. Select only if known.").setView(layout).setNegativeButton("Cancel",null).setPositiveButton("Analyse",(d,w)->{try{String y=year.getText().toString().trim();if(!y.matches("[0-9]{4}")||sector.getSelectedItemPosition()==0)throw new Exception();runLocal(new JSONObject().put("year",y).put("sector",sector.getSelectedItem().toString()));}catch(Exception e){Toast.makeText(this,"Select a valid financial scope",Toast.LENGTH_LONG).show();}}).show();}
    private void runLocal(JSONObject override){if(busy||isFinishing())return;busy=true;currentScope=override;progress=new ProgressDialog(this);progress.setMessage("Preparing local analytical engines…");progress.setIndeterminate(true);progress.setCancelable(false);progress.show();
        executor.submit(()->{try{java.io.File root=LocalEngine.install(this);LocalEngine local=new LocalEngine(this,root,rawBytes,override,new LocalEngine.Callback(){
            public void progress(String s){if(progress!=null&&!isFinishing())progress.setMessage(s+"…");}
            public void complete(String s){if(!busy||isFinishing()||isDestroyed())return;try{JSONObject result=validateResult(s.getBytes(StandardCharsets.UTF_8));if(!"LOCAL_R46".equals(result.optString("runtime")))throw new Exception("Invalid runtime");boolean cached=rememberAssessment(result);finishRun();send();Toast.makeText(WorkspaceActivity.this,cached?"Local assessment complete":"Assessment complete; session storage unavailable",Toast.LENGTH_SHORT).show();}catch(Exception e){fail("Local result identity mismatch");}}
            public void fail(String s){if(!busy||isFinishing()||isDestroyed())return;finishRun();if(s.contains("FINANCIAL_SCOPE_REVIEW_REQUIRED")){scopeFallback();return;}new AlertDialog.Builder(WorkspaceActivity.this).setTitle("Local assessment unavailable").setMessage(s.substring(0,Math.min(400,s.length()))).setPositiveButton("Close",null).show();}
        });runOnUiThread(()->{if(isFinishing()||isDestroyed())return;engineWeb=local.create();android.widget.FrameLayout.LayoutParams p=new android.widget.FrameLayout.LayoutParams(1,1);engineWeb.setAlpha(0f);frame.addView(engineWeb,p);engineWeb.loadUrl(LocalEngine.ORIGIN+"/local/index.html");});}catch(Exception e){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){finishRun();new AlertDialog.Builder(this).setTitle("Local engine package unavailable").setMessage("Install the complete signed R46 application, not the public build host.").setPositiveButton("Close",null).show();}});}});
    }
    private void prepareHtmlExport(){
        if(busy||preparingExport||exportPending||savingExport||isFinishing())return;
        if(report==null){Toast.makeText(this,"Complete an assessment before exporting",Toast.LENGTH_LONG).show();return;}
        preparingExport=true;
        Toast.makeText(this,"Preparing script-free analysis report…",Toast.LENGTH_SHORT).show();
        web.evaluateJavascript("window.buildStaticReport()", raw->{
            preparingExport=false;
            if(isFinishing()||isDestroyed()||exportPending)return;
            try{
                Object value=new JSONTokener(raw==null?"null":raw).nextValue();
                if(!(value instanceof String))throw new IllegalArgumentException("Report renderer failed");
                byte[] bytes=HtmlReport.validate((String)value,hash);
                // Commit the exact reviewed report before leaving this Activity.
                session.savePending(bytes);
                exportPending=true;
                Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/html");i.putExtra(Intent.EXTRA_TITLE,HtmlReport.filename(symbol,capture.optString("captured_at_utc")));startActivityForResult(i,EXPORT);
            }catch(Exception e){clearPendingExport();Toast.makeText(this,"Could not prepare or store static HTML report",Toast.LENGTH_LONG).show();}
        });
    }
    private void saveHtmlExport(int result,Intent data){
        if(result!=RESULT_OK||data==null||data.getData()==null){clearPendingExport();return;}
        if(session==null)return;
        // Recover the committed bytes, not a new render or another analytical run.
        final WorkspaceSession snapshot=session;
        final Uri uri=data.getData();
        exportPending=false;savingExport=true;
        executor.submit(()->{try{
            byte[] bytes=snapshot.readPending();
            byte[] validated=HtmlReport.validate(new String(bytes,StandardCharsets.UTF_8),hash);
            if(!MessageDigest.isEqual(bytes,validated))throw new IllegalArgumentException("Report encoding mismatch");
            new CaptureExport(this).writeAndVerify(uri,bytes);
            snapshot.clearPending();
            runOnUiThread(()->{savingExport=false;if(!isFinishing()&&!isDestroyed())Toast.makeText(this,"Complete analysis HTML saved",Toast.LENGTH_LONG).show();});
        }catch(Exception e){runOnUiThread(()->{savingExport=false;if(!isFinishing()&&!isDestroyed())Toast.makeText(this,"HTML export could not be saved; reopen Reports and retry",Toast.LENGTH_LONG).show();});}});
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==EXPORT){saveHtmlExport(result,data);return;}if(request!=IMPORT||result!=RESULT_OK||data==null||data.getData()==null)return;
        try(InputStream in=getContentResolver().openInputStream(data.getData())){boolean cached=rememberAssessment(validateResult(ExportBytes.read(in)));send();Toast.makeText(this,cached?"Matching research result imported (read-only)":"Matching result imported; session storage unavailable",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Result rejected: expected matching capture and read-only result schema",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onDestroy(){if(savingExport)executor.shutdown();else executor.shutdownNow();if(progress!=null)progress.dismiss();clearEngine();if(web!=null){web.destroy();web=null;}super.onDestroy();}
}
