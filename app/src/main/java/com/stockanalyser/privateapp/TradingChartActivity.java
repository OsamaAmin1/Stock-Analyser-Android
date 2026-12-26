package com.stockanalyser.privateapp;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Isolated local-only Trading Chart. Original CaptureCatalog is read, never changed. */
public final class TradingChartActivity extends Activity {
    private static final String ORIGIN="https://sta-tce.invalid";
    private static final int PICK=5201, SAVE=5202;
    private static final Set<String> ASSETS=new HashSet<>(Arrays.asList("/index.html","/adapter.js","/app.js","/builtins.json","/vendor/vela.global.min.js","/vendor/vela-pinets.global.min.js"));
    private WebView web;
    private byte[] payload;
    private ValueCallback<Uri[]> chooser;
    private volatile byte[] pending;
    private volatile boolean closed;
    private byte[] asset(String path)throws Exception {try(InputStream in=getAssets().open(path)){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return out.toByteArray();}}
    @Override public void onCreate(Bundle saved){super.onCreate(saved);
        try {
            String hash=getIntent().getStringExtra("capture_hash"), symbol=getIntent().getStringExtra("symbol");
            JSONObject registry=new JSONObject(new String(asset("registry.json"),StandardCharsets.UTF_8));
            CaptureCatalog library=new CaptureCatalog(this,registry);
            if(!library.summary(hash,false).getString("symbol").equals(symbol))throw new IOException("Symbol mismatch");
            JSONObject x=new JSONObject(new String(library.read(hash),StandardCharsets.UTF_8));
            payload=new JSONObject().put("symbol",x.getString("requested_symbol")).put("sha256",hash).put("interval",x.getString("requested_interval")).put("groups",x.getJSONArray("groups")).toString().getBytes(StandardCharsets.UTF_8);
            for(String v:ASSETS)if(v.startsWith("/vendor/")&&asset("tce"+v).length<1000)throw new IOException("Incomplete local vendor");
        } catch(Exception e){Toast.makeText(this,"Trading workspace unavailable: verified capture or local runtime missing",Toast.LENGTH_LONG).show();finish();return;}
        web=new WebView(this); WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setSafeBrowsingEnabled(true);s.setBlockNetworkLoads(true);
        web.addJavascriptInterface(new ExportBridge(),"STATceExport");
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                Uri u=r.getUrl();try{
                    if(!"https".equals(u.getScheme())||!"sta-tce.invalid".equals(u.getHost())||u.getPort()!=-1||u.getUserInfo()!=null||u.getQuery()!=null|| (u.getFragment()!=null&&(!"/index.html".equals(u.getEncodedPath())||!Arrays.asList("chart","editor","library","tester").contains(u.getFragment())))||!"GET".equals(r.getMethod()))return blocked();
                    String p=u.getEncodedPath();if("/capture.json".equals(p))return response("application/json",payload);
                    if(!ASSETS.contains(p))return blocked();
                    return response(p.endsWith(".html")?"text/html":p.endsWith(".json")?"application/json":"application/javascript",asset("tce"+p));
                }catch(Exception e){return blocked();}
            }
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){if(web==v){web=null;v.destroy();}finish();return true;}
        });
        web.setWebChromeClient(new WebChromeClient(){@Override public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> cb,FileChooserParams p){if(chooser!=null)chooser.onReceiveValue(null);chooser=cb;try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,p.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE);startActivityForResult(i,PICK);return true;}catch(Exception e){chooser=null;cb.onReceiveValue(null);return true;}}});
        String page=getIntent().getStringExtra("entry_page");if(!"editor".equals(page)&&!"library".equals(page)&&!"tester".equals(page))page="chart";
        setContentView(web);web.loadUrl(ORIGIN+"/index.html#"+page);
    }
    private WebResourceResponse response(String mime,byte[] b){return new WebResourceResponse(mime,"UTF-8",200,"OK",Collections.singletonMap("Cache-Control","no-store"),new ByteArrayInputStream(b));}
    private WebResourceResponse blocked(){return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
    private final class ExportBridge {
        @JavascriptInterface public void home(){runOnUiThread(()->{if(!closed&&pending==null){startActivity(new Intent(TradingChartActivity.this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));finish();}});}
        @JavascriptInterface public synchronized boolean save(String name,String mime,String content){
            if(closed||pending!=null||name==null||!name.matches("[a-zA-Z0-9._-]{1,180}")||!(name.endsWith(".json")||name.endsWith(".pine"))||!("application/json".equals(mime)||"text/plain".equals(mime))||content==null||content.length()>20_000_000)return false;
            byte[] bytes=content.getBytes(StandardCharsets.UTF_8);if(bytes.length>20_000_000)return false;pending=bytes;
            runOnUiThread(()->{try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE,name),SAVE);}catch(Exception e){pending=null;Toast.makeText(TradingChartActivity.this,"Export unavailable",Toast.LENGTH_SHORT).show();}});return true;
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==PICK){ValueCallback<Uri[]> cb=chooser;chooser=null;if(cb!=null)cb.onReceiveValue(result==RESULT_OK?WebChromeClient.FileChooserParams.parseResult(result,data):null);}else if(request==SAVE){byte[] b=pending;pending=null;if(result==RESULT_OK&&data!=null&&data.getData()!=null&&b!=null){try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){if(out==null)throw new IOException("No output stream");out.write(b);out.flush();Toast.makeText(this,"Export saved",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Export failed",Toast.LENGTH_LONG).show();}}}}
    @Override protected void onDestroy(){closed=true;if(chooser!=null){chooser.onReceiveValue(null);chooser=null;}if(web!=null){web.removeJavascriptInterface("STATceExport");web.destroy();web=null;}super.onDestroy();}
}
