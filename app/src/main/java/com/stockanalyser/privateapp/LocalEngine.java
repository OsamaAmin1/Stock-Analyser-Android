package com.stockanalyser.privateapp;

import android.app.Activity;
import android.net.Uri;
import android.util.Base64;
import android.webkit.*;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipEntry;

/** Private, offline engine bridge, never installed on the acquisition WebView. */
final class LocalEngine {
    static final String ORIGIN="https://sta-local.invalid";
    static final long MAX_PACK=64L*1024*1024, MAX_EXTRACTED=96L*1024*1024, MAX_FILE=16L*1024*1024;
    final Activity host; final File root; final byte[] capture; final JSONObject scope,manifest; final Callback callback;
    interface Callback { void progress(String s); void complete(String s); void fail(String s); }
    static String sha(byte[] b)throws Exception {StringBuilder out=new StringBuilder();for(byte x:MessageDigest.getInstance("SHA-256").digest(b))out.append(String.format(java.util.Locale.US,"%02x",x&255));return out.toString();}
    static byte[] read(InputStream in,long max)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;long size=0;while((n=in.read(buf))!=-1){size+=n;if(size>max)throw new IOException("LOCAL_SIZE_LIMIT");out.write(buf,0,n);}return out.toByteArray();}
    static byte[] asset(Activity a,String p,long max)throws Exception{try(InputStream in=a.getAssets().open(p)){return read(in,max);}}
    static File inside(File root,String p)throws Exception{if(p.isEmpty()||p.startsWith("/")||p.contains("\\")||p.contains(":"))throw new IOException("INVALID_LOCAL_PATH");File f=new File(root,p).getCanonicalFile();if(!f.getPath().startsWith(root.getCanonicalPath()+File.separator))throw new IOException("LOCAL_PATH_ESCAPE");return f;}
    static void remove(File f){if(f.isDirectory()){File[] list=f.listFiles();if(list!=null)for(File x:list)remove(x);}f.delete();}
    static synchronized File install(Activity a)throws Exception{
        String digest=new String(asset(a,"private-engine.sha256",256),StandardCharsets.UTF_8).trim();if(!digest.matches("[0-9a-f]{64}"))throw new IOException("PRIVATE_ENGINE_MANIFEST_REQUIRED");
        File base=new File(a.getFilesDir(),"r46-engine-"+digest.substring(0,16)),marker=new File(base,".installed");
        if(marker.isFile()&&digest.equals(new String(Files.readAllBytes(marker.toPath()),StandardCharsets.UTF_8)))return base;
        byte[] packed=asset(a,"private-engine.zip",MAX_PACK);if(!digest.equals(sha(packed)))throw new IOException("ENGINE_PACKAGE_HASH_MISMATCH");
        File temp=new File(a.getFilesDir(),"r46-engine-install");remove(temp);if(!temp.mkdirs())throw new IOException("ENGINE_STORAGE_UNAVAILABLE");long total=0;HashSet<String> names=new HashSet<>();
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(packed))){ZipEntry e;while((e=zip.getNextEntry())!=null){String name=e.getName();if(e.isDirectory())continue;if(names.size()>=2500||!names.add(name))throw new IOException("INVALID_ENGINE_ZIP");File target=inside(temp,name);if(!target.getParentFile().isDirectory()&&!target.getParentFile().mkdirs())throw new IOException("ENGINE_STORAGE_UNAVAILABLE");byte[] b=read(zip,MAX_FILE);total+=b.length;if(total>MAX_EXTRACTED)throw new IOException("ENGINE_PACKAGE_LIMIT");Files.write(target.toPath(),b);}}
        JSONObject m=new JSONObject(new String(Files.readAllBytes(inside(temp,"private-manifest.json").toPath()),StandardCharsets.UTF_8));JSONObject pins=m.getJSONObject("files");if(!"AT-STA-R46-PRIVATE-ENGINE-1".equals(m.optString("schema"))||pins.length()+1!=names.size())throw new IOException("ENGINE_FILE_MANIFEST_MISMATCH");for(java.util.Iterator<String> i=pins.keys();i.hasNext();){String p=i.next();if(!sha(Files.readAllBytes(inside(temp,p).toPath())).equals(pins.getString(p)))throw new IOException("ENGINE_PIN_MISMATCH");}
        Files.write(new File(temp,".installed").toPath(),digest.getBytes(StandardCharsets.UTF_8));remove(base);if(!temp.renameTo(base))throw new IOException("ENGINE_INSTALL_FAILED");return base;
    }
    LocalEngine(Activity host,File root,byte[] capture,JSONObject scope,Callback c)throws Exception{this.host=host;this.root=root;this.capture=capture;this.scope=scope;callback=c;manifest=new JSONObject(new String(Files.readAllBytes(inside(root,"private-manifest.json").toPath()),StandardCharsets.UTF_8)).getJSONObject("files");}
    byte[] get(String path)throws Exception{
        if("/capture.json".equals(path))return capture;
        if(path.startsWith("/local/")){String p=path.substring(1);if(!p.matches("local/[a-z-]+\\.(mjs|html)"))throw new IOException("LOCAL_ASSET_DENIED");return asset(host,p,MAX_FILE);}
        if(!path.startsWith("/private/"))throw new IOException("LOCAL_ASSET_DENIED");String name=path.substring(9);String expected=manifest.optString(name,"");if(expected.isEmpty())throw new IOException("UNPINNED_ENGINE_FILE");byte[] b=Files.readAllBytes(inside(root,name).toPath());if(!expected.equals(sha(b)))throw new IOException("ENGINE_FILE_HASH_MISMATCH");return b;
    }
    @JavascriptInterface public String read(String path){try{byte[] b=get(path);return new JSONObject().put("bytes",Base64.encodeToString(b,Base64.NO_WRAP)).put("sha256",sha(b)).toString();}catch(Exception e){return "{\"error\":\"LOCAL_READ_FAILED\"}";}}
    @JavascriptInterface public synchronized String python(String path,String args,String input){try{
        if(!path.startsWith("/private/runtime/engine/")||!path.endsWith(".py")||input.length()>64*1024*1024)throw new IOException("PYTHON_SCRIPT_DENIED");get(path);
        if(!Python.isStarted())Python.start(new AndroidPlatform(host.getApplicationContext()));
        return Python.getInstance().getModule("sta_local").callAttr("invoke",root.getAbsolutePath(),path.substring(9),args,input).toString();
    }catch(Exception e){return "{\"status\":1,\"stdout\":\"\",\"stderr\":\"LOCAL_PYTHON_UNAVAILABLE\"}";}}
    @JavascriptInterface public String scope(){return scope.toString();}
    @JavascriptInterface public void progress(String s){host.runOnUiThread(()->callback.progress(s));}
    @JavascriptInterface public void complete(String s){host.runOnUiThread(()->callback.complete(s));}
    @JavascriptInterface public void fail(String s){host.runOnUiThread(()->callback.fail(s));}
    WebView create(){WebView w=new WebView(host);WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setDomStorageEnabled(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setSafeBrowsingEnabled(true);w.addJavascriptInterface(this,"STALocal");
        w.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){Uri u=r.getUrl();try{if(!"https".equals(u.getScheme())||!"sta-local.invalid".equals(u.getHost())||u.getPort()!=-1||u.getQuery()!=null||u.getFragment()!=null||!"GET".equals(r.getMethod()))throw new IOException("LOCAL_ORIGIN_ONLY");String p=u.getPath();if(p==null||!(p.equals("/local/index.html")||p.endsWith(".mjs")))throw new IOException("MODULE_ONLY");byte[] b=get(p);return new WebResourceResponse(p.endsWith(".html")?"text/html":"text/javascript","UTF-8",new ByteArrayInputStream(b));}catch(Exception e){return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",java.util.Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){callback.fail("Local engine renderer stopped");return true;}
        });return w;}
}
