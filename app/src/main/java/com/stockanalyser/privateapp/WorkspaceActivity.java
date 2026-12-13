package com.stockanalyser.privateapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.CheckBox;
import android.widget.ArrayAdapter;
import android.text.InputType;
import java.net.URI;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.io.OutputStream;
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

/** Read-only workspace, isolated from provider WebView. Private runtime performs locked analysis; no trading authority. */
public final class WorkspaceActivity extends Activity {
    private static final int IMPORT=451;
    private WebView web;
    private JSONObject capture,catalog,report;
    private String hash,symbol,assetHtml;
    private boolean loaded,busy;
    private byte[] rawBytes;
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private static String sessionHost="", sessionToken="";
    private static final java.util.Map<String,String[]> sessionScopes=new java.util.HashMap<>();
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
            catalog=new JSONObject(asset("workspace-catalog.json"));
            assetHtml=asset("workspace.html").replace("/* EDU_RENDERER */",asset("edu-drawLayers.js"));
        }catch(Exception e){Toast.makeText(this,"Cannot open verified local capture",Toast.LENGTH_LONG).show();finish();return;}
        web=new WebView(this);web.setFitsSystemWindows(true);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);s.setDomStorageEnabled(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setSafeBrowsingEnabled(true);
        web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(!r.isForMainFrame())return true;Uri u=r.getUrl();if("sta-workspace".equals(u.getScheme())){if("close".equals(u.getHost()))finish();else if("assess".equals(u.getHost())){configureRuntime();}else if("import".equals(u.getHost())){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,IMPORT);}}return true;}
            @Override public void onPageFinished(WebView v,String url){if(!loaded){loaded=true;send();if(getIntent().getBooleanExtra("offer_analysis",false)){String[] scope=sessionScopes.get(symbol);if(scope!=null&&!sessionHost.isEmpty())runAssessment(sessionHost,sessionToken,scope[0],scope[1]);else configureRuntime();}}}
        });setContentView(web);web.loadDataWithBaseURL("https://workspace.invalid/",assetHtml,"text/html","UTF-8",null);
    }
    private void send(){if(!loaded||web==null)return;try{JSONObject p=new JSONObject();p.put("capture",capture);p.put("catalog",catalog);p.put("capture_sha256",hash);p.put("report",report==null?JSONObject.NULL:report);web.evaluateJavascript("window.receiveWorkspace("+jsString(p.toString())+")",null);}catch(Exception e){Toast.makeText(this,"Workspace data could not be presented",Toast.LENGTH_LONG).show();}}
    private JSONObject validateResult(byte[] bytes)throws Exception{
        if(bytes.length>8*1024*1024)throw new Exception("Result too large");JSONObject r=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
        if(!"AT-STA-R45-READONLY-RESULT-1".equals(r.optString("schema"))||!symbol.equals(r.optString("symbol"))||!hash.equals(r.optString("source_sha256"))||!"NONE".equals(r.optString("authorization"))||r.optBoolean("execution_eligible",true)||r.optBoolean("production_eligible",true))throw new Exception("Result identity or authority mismatch");return r;
    }
    private EditText field(LinearLayout root,String hint,String value,int type){EditText x=new EditText(this);x.setSingleLine(true);x.setHint(hint);x.setText(value);x.setInputType(type);root.addView(x);return x;}
    private void configureRuntime(){if(busy||isFinishing())return;
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(24,8,24,8);
        EditText host=field(root,"https://your-private-host:9443",sessionHost,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        EditText token=field(root,"Private runtime token",sessionToken,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText year=field(root,"Fiscal year (YYYY)","",InputType.TYPE_CLASS_NUMBER);
        Spinner sector=new Spinner(this);sector.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Choose sector","NON_FINANCIAL","BANK"}));root.addView(sector);
        CheckBox reuse=new CheckBox(this);reuse.setText("Automatically reuse this scope for this stock during this app session");root.addView(reuse);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Run full assessment").setMessage("Send this completed capture only to your trusted private HTTPS engine. Use original research settings; unqualified trade, valuation and simulation evidence remains unavailable.").setView(root).setNegativeButton("Cancel",null).setPositiveButton("Analyse",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{
            String h=host.getText().toString().trim(),t=token.getText().toString().trim(),y=year.getText().toString().trim();URI u=new URI(h);if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!(u.getPath().isEmpty()||"/".equals(u.getPath()))||t.length()<32||!t.matches("[A-Za-z0-9_-]+")||!y.matches("[0-9]{4}")||sector.getSelectedItemPosition()==0)throw new Exception("Enter trusted HTTPS origin, token, year and sector");
            String sec=sector.getSelectedItem().toString();if(h.endsWith("/"))h=h.substring(0,h.length()-1);if(!h.equals(sessionHost)||!t.equals(sessionToken))sessionScopes.clear();sessionHost=h;sessionToken=t;if(reuse.isChecked())sessionScopes.put(symbol,new String[]{y,sec});else sessionScopes.remove(symbol);dialog.dismiss();runAssessment(h,t,y,sec);
        }catch(Exception e){Toast.makeText(this,"Enter trusted HTTPS origin, private token, fiscal year and sector",Toast.LENGTH_LONG).show();}}));dialog.show();
    }
    private void runAssessment(String origin,String token,String year,String sector){
        busy=true;ProgressDialog progress=new ProgressDialog(this);progress.setMessage("Analysing captured data…");progress.setIndeterminate(true);progress.setCancelable(false);progress.show();
        executor.submit(()->{JSONObject result=null;String error=null;HttpsURLConnection conn=null;
            try{URL url=new URL(origin+"/v1/assess?year="+year+"&sector="+sector);conn=(HttpsURLConnection)url.openConnection();conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(15000);conn.setReadTimeout(300000);conn.setRequestMethod("POST");conn.setRequestProperty("Authorization","Bearer "+token);conn.setRequestProperty("Content-Type","application/json");conn.setRequestProperty("X-STA-SHA256",hash);conn.setDoOutput(true);conn.setFixedLengthStreamingMode(rawBytes.length);try(OutputStream out=conn.getOutputStream()){out.write(rawBytes);}int status=conn.getResponseCode();if(status!=200){error="Private engine returned HTTP "+status;}else try(InputStream in=conn.getInputStream()){result=validateResult(ExportBytes.read(in));}
            }catch(Exception e){error="Private engine unavailable or response did not qualify. Check TLS, host and token.";}finally{if(conn!=null)conn.disconnect();}
            final JSONObject response=result;final String failure=error;runOnUiThread(()->{busy=false;if(isFinishing()||isDestroyed())return;progress.dismiss();if(response!=null){report=response;send();Toast.makeText(this,"Assessment received",Toast.LENGTH_SHORT).show();}else Toast.makeText(this,failure==null?"Assessment unavailable":failure,Toast.LENGTH_LONG).show();});
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=IMPORT||result!=RESULT_OK||data==null||data.getData()==null)return;
        try(InputStream in=getContentResolver().openInputStream(data.getData())){report=validateResult(ExportBytes.read(in));send();Toast.makeText(this,"Matching research result imported (read-only)",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Result rejected: expected matching capture and read-only result schema",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onDestroy(){executor.shutdownNow();if(web!=null){web.destroy();web=null;}super.onDestroy();}
}
