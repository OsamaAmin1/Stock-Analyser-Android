package com.stockanalyser.privateapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.view.View;
import android.webkit.*;
import android.widget.*;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import org.json.JSONObject;
import org.json.JSONArray;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;

/** R38: explicit manual login, chart and capture; no automatic authentication or chart interaction. */
public final class MainActivity extends Activity {
    private static final String LOCAL="file:///android_asset/home.html", SIGNIN="https://www.tradingview.com/accounts/signin/";
    private static final int EXPORT=307;
    private WebView home,provider;
    private LinearLayout work;
    private TextView status,detail,report;
    private ScrollView resultScroll;
    private Button back,export,chooseExport,manualLogin,manualChart,manualCapture; private LinearLayout manualControls; private CaptureExport captureExport; private boolean exportBusy,captureBusy;
    private String selected="",chartUrl="",phase="idle",exportJson="";
    private JSONObject registry;
    private long navEpoch,generation;
    private boolean observerSupported;

    private String asset(String file)throws Exception{
        try(InputStream in=getAssets().open(file)){
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    private boolean allowed(String url){try{Uri u=Uri.parse(url);return "https".equals(u.getScheme())&&("www.tradingview.com".equals(u.getHost())||"tradingview.com".equals(u.getHost()))&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443);}catch(Exception e){return false;}}
    private boolean active(){return phase.equals("manual");}
    private boolean chart(String url){if(!allowed(url))return false;Uri u=Uri.parse(url);return u.getPath()!=null&&u.getPath().startsWith("/chart/")&&("EGX:"+selected).equals(u.getQueryParameter("symbol"));}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        captureExport=new CaptureExport(this);
        String script;
        try{registry=new JSONObject(asset("registry.json"));script=asset("daily-observer.js");}
        catch(Exception e){TextView err=new TextView(this);err.setText("Bundled acquisition assets unavailable");setContentView(err);return;}
        FrameLayout root=new FrameLayout(this);root.setFitsSystemWindows(true);setContentView(root);
        home=new WebView(this);configure(home,true);home.getSettings().setBlockNetworkLoads(true);root.addView(home,new FrameLayout.LayoutParams(-1,-1));
        home.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();if(r.isForMainFrame()&&"sta-action".equals(u.getScheme())&&"start".equals(u.getHost())){String s=u.getQueryParameter("symbol");if(s!=null&&registry.has(s))begin(s);}return true;}});
        work=new LinearLayout(this);work.setOrientation(LinearLayout.VERTICAL);work.setBackgroundColor(Color.rgb(244,247,250));root.addView(work,new FrameLayout.LayoutParams(-1,-1));
        TextView heading=text("Stock Analyser  ·  Osama Amin™",20);heading.setTextColor(Color.WHITE);heading.setBackgroundColor(Color.rgb(18,43,71));work.addView(heading);
        status=text("",19);work.addView(status);detail=text("",14);work.addView(detail);
        provider=new WebView(this);configure(provider,false);work.addView(provider,new LinearLayout.LayoutParams(-1,0,1));
        resultScroll=new ScrollView(this);report=text("",14);report.setTextIsSelectable(true);resultScroll.addView(report);work.addView(resultScroll,new LinearLayout.LayoutParams(-1,0,1));resultScroll.setVisibility(View.GONE);
        export=new Button(this);export.setText("Save JSON to Downloads");export.setVisibility(View.GONE);work.addView(export);
        export.setOnClickListener(v->{if(android.os.Build.VERSION.SDK_INT>=29)saveDownloads();else chooseDestination();});
        chooseExport=new Button(this);chooseExport.setText("Choose another save location");chooseExport.setVisibility(View.GONE);work.addView(chooseExport);
        chooseExport.setOnClickListener(v->chooseDestination());
        manualControls=new LinearLayout(this);manualControls.setOrientation(LinearLayout.HORIZONTAL);work.addView(manualControls);
        manualLogin=new Button(this);manualLogin.setText("1. Login");manualControls.addView(manualLogin,new LinearLayout.LayoutParams(0,-2,1));
        manualChart=new Button(this);manualChart.setText("2. Chart");manualControls.addView(manualChart,new LinearLayout.LayoutParams(0,-2,1));
        manualCapture=new Button(this);manualCapture.setText("3. Capture");manualControls.addView(manualCapture,new LinearLayout.LayoutParams(0,-2,1));
        manualControls.setVisibility(View.GONE);
        manualLogin.setOnClickListener(v->{
            if(!active())return;
            captureBusy=false;manualCapture.setEnabled(true);navEpoch++;
            detail.setText("Sign in on the official page yourself. When ready, tap Chart. No automatic login checks. Use Email if external sign-in is unsupported.");
            provider.loadUrl(SIGNIN);
        });
        manualChart.setOnClickListener(v->{
            if(!active())return;
            captureBusy=false;manualCapture.setEnabled(true);navEpoch++;CookieManager.getInstance().flush();
            detail.setText("On the chart, select D, then Date Range: 5 years. Wait until it finishes loading. Tap Capture when ready.");
            provider.loadUrl(chartUrl);
        });
        manualCapture.setOnClickListener(v->{
            if(!active()||captureBusy)return;
            if(!chart(provider.getUrl())){detail.setText("Open the selected stock using Chart, then set D and 5 years.");return;}
            new android.app.AlertDialog.Builder(this).setTitle("Capture daily data?")
                .setMessage("Confirm you have completed any required login, selected D and 5 years, and waited for the chart to load. Only observed daily bars will be saved.")
                .setNegativeButton("Not yet",null).setPositiveButton("Capture",(dialog,which)->captureManual()).show();
        });
        back=new Button(this);back.setText("Cancel / back to stocks");work.addView(back);back.setOnClickListener(v->{if(!exportBusy)returnHome();});
        observerSupported=WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);
        if(observerSupported){try{WebViewCompat.addDocumentStartJavaScript(provider,script,new java.util.HashSet<>(java.util.Arrays.asList("https://www.tradingview.com","https://tradingview.com")));}catch(Exception e){observerSupported=false;}}
        provider.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                if(!r.isForMainFrame()||allowed(r.getUrl().toString()))return false;
                if(active())detail.setText("External navigation blocked. Use the official provider Email login, or tap Chart if already signed in.");
                return true;
            }
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){
                navEpoch++;captureBusy=false;manualCapture.setEnabled(true);
                if(active()&&!allowed(url)&&!"about:blank".equals(url)){v.stopLoading();detail.setText("External navigation blocked. Use Login or Chart to continue.");}
            }
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();if(active())detail.setText("TLS validation failed. Retry only on the official provider page.");}
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(active()&&r.isForMainFrame())detail.setText("Provider connection failed. Tap Login or Chart to retry.");}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(active()&&r.isForMainFrame())detail.setText("Provider returned HTTP "+e.getStatusCode()+". Follow the provider's instructions; access restrictions are not bypassed.");}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){return false;}
        });
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(provider,false);
        work.setVisibility(View.GONE);home.loadUrl(LOCAL);
        if(state!=null&&state.getBoolean("completed_capture")){
            try{
                JSONObject saved=new JSONObject(new String(captureExport.readLatest(),StandardCharsets.UTF_8));
                String sym=state.getString("captured_symbol","");
                if(registry.has(sym)&&("EGX:"+sym).equals(saved.optString("requested_symbol"))){
                    selected=sym;home.setVisibility(View.GONE);work.setVisibility(View.VISIBLE);provider.setVisibility(View.GONE);accept(saved,true);
                }
            }catch(Exception ex){Toast.makeText(this,"Could not restore saved capture. Acquire again.",Toast.LENGTH_LONG).show();}
        }
    }
    private TextView text(String val,int sp){TextView t=new TextView(this);t.setText(val);t.setTextSize(sp);t.setTextColor(Color.rgb(23,37,54));t.setPadding(18,12,18,12);return t;}
    private void configure(WebView w,boolean local){WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(!local);s.setAllowContentAccess(false);s.setAllowFileAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setSafeBrowsingEnabled(true);}
    private void begin(String sym){
        chartUrl=registry.optString(sym,"");if(!allowed(chartUrl)||!("EGX:"+sym).equals(Uri.parse(chartUrl).getQueryParameter("symbol")))return;
        selected=sym;generation++;navEpoch++;phase="manual";exportJson="";captureBusy=false;
        home.setVisibility(View.GONE);work.setVisibility(View.VISIBLE);provider.setVisibility(View.VISIBLE);resultScroll.setVisibility(View.GONE);export.setVisibility(View.GONE);chooseExport.setVisibility(View.GONE);
        manualControls.setVisibility(View.VISIBLE);manualCapture.setEnabled(true);
        back.setText("Cancel / back to stocks");status.setText("Manual acquisition · EGX:"+sym);
        detail.setText("Tap Login if required, then Chart. Manually select D and 5 years, wait for loading, then Capture. No automatic checks or chart switching.");
        if(!observerSupported){fail("This Android System WebView does not support document-start observation. Update it and retry.");return;}
        provider.loadUrl("about:blank");
    }
    private void captureManual(){
        if(!active()||captureBusy||!chart(provider.getUrl()))return;
        captureBusy=true;manualCapture.setEnabled(false);
        final long g=generation,e=navEpoch;final String url=provider.getUrl();
        provider.evaluateJavascript("typeof window.__staManualSnapshot==='function'?window.__staManualSnapshot():null",value->{
            if(g!=generation||e!=navEpoch||!active())return;
            captureBusy=false;manualCapture.setEnabled(true);
            if(!url.equals(provider.getUrl())||!chart(provider.getUrl())){detail.setText("Chart changed. Reopen the selected stock and retry.");return;}
            try{
                JSONObject x=new JSONObject(value);
                String state=x.optString("status","unverified");
                if("structured_partial".equals(state)){accept(x);return;}
                detail.setText("No capture saved: "+state+". Chart messages: "+x.optInt("framesSeen")+" · Daily requests: "+x.optInt("freshRequests")+". Keep the selected chart on D, wait, then tap Capture again.");
            }catch(Exception ex){detail.setText("No readable chart snapshot. Keep the selected chart open, wait, then tap Capture again.");}
        });
    }
    private String date(long time){return Instant.ofEpochSecond(time).atZone(ZoneOffset.UTC).toLocalDate().toString();}
    private String price(double x){return String.format(Locale.US,"%.2f",x);}
    private void accept(JSONObject x)throws Exception{accept(x,false);}
    private void accept(JSONObject x,boolean restoring)throws Exception{
        JSONObject manual=x.optJSONObject("manual_workflow");
        boolean manualConfirmed=manual!=null&&"R38".equals(manual.optString("release"))&&manual.optBoolean("login_user_confirmed")&&"1D".equals(manual.optString("interval_user_confirmed"))&&"5Y".equals(manual.optString("range_user_confirmed"));
        if((!manualConfirmed&&!(restoring&&x.optBoolean("interval_change_verified")))||!x.optBoolean("fresh_response_detected")||!"1D".equals(x.optString("requested_interval"))||x.optInt("freshRequests")<=0||x.optInt("invalid")!=0){fail("Daily evidence flags are incomplete.");return;}
        JSONArray groups=x.getJSONArray("groups");if(groups.length()==0||groups.length()>20){fail("Missing or ambiguous series groups.");return;}
        StringBuilder out=new StringBuilder();int total=0;
        for(int k=0;k<groups.length();k++){
            JSONObject group=groups.getJSONObject(k);String sym=group.getString("symbol");
            if(!(sym.equals("EGX:"+selected)||sym.equals("EGX_DLY:"+selected))||!"1D".equals(group.getString("resolution"))||!"websocket".equals(group.getString("transport"))){fail("Series does not match selected stock or daily interval.");return;}
            JSONArray bars=group.getJSONArray("bars");if(bars.length()==0||bars.length()>15000){fail("Invalid series size.");return;}
            long prev=0;int missing=0;
            for(int i=0;i<bars.length();i++){JSONObject b=bars.getJSONObject(i);long time=b.getLong("time");double o=b.getDouble("open"),h=b.getDouble("high"),l=b.getDouble("low"),c=b.getDouble("close");
                if(time<=prev||time>4102444800L||!Double.isFinite(o)||!Double.isFinite(h)||!Double.isFinite(l)||!Double.isFinite(c)||Math.min(Math.min(o,h),Math.min(l,c))<=0||h<Math.max(Math.max(o,c),l)||l>Math.min(Math.min(o,c),h)){fail("Daily bars failed native price/time validation.");return;}
                prev=time;if(b.isNull("volume"))missing++;else{double vol=b.getDouble("volume");if(!Double.isFinite(vol)||vol<0){fail("Invalid volume value.");return;}}
            }
            total+=bars.length();JSONObject first=bars.getJSONObject(0),last=bars.getJSONObject(bars.length()-1);
            out.append("SERIES ").append(k+1).append(" · ").append(sym).append(" · 1D\n").append(bars.length()).append(" bars · ").append(date(first.getLong("time"))).append(" → ").append(date(last.getLong("time"))).append("\nLatest close: ").append(price(last.getDouble("close"))).append(" ").append(group.optString("currency","unspecified")).append("\nAdjustment: ").append(group.optString("adjustment","unspecified")).append(" · Session: ").append(group.optString("session","unspecified")).append("\nMissing volume: ").append(missing).append("\n\nDate | O / H / L / C | Volume\n");
            for(int i=Math.max(0,bars.length()-15);i<bars.length();i++){JSONObject b=bars.getJSONObject(i);out.append(date(b.getLong("time"))).append("\n").append(price(b.getDouble("open"))).append(" / ").append(price(b.getDouble("high"))).append(" / ").append(price(b.getDouble("low"))).append(" / ").append(price(b.getDouble("close"))).append(" | ").append(b.isNull("volume")?"—":String.format(Locale.US,"%.0f",b.getDouble("volume"))).append("\n");}out.append("\n");
        }
        if(!restoring){
            x.put("requested_symbol","EGX:"+selected);x.put("requested_history_range",HistoryPolicy.RANGE);x.put("history_coverage",HistoryPolicy.coverage(false));x.put("captured_at_utc",Instant.now().toString());x.put("source","TradingView provider WebView observed chart response");x.put("limitations","Structured partial: completeness, final-bar closure, execution qualification and financial data are not verified. Groups are not merged.");
        }else if(!("EGX:"+selected).equals(x.optString("requested_symbol"))){throw new java.io.IOException("Stored symbol mismatch");}
        exportJson=x.toString(2);phase="complete";generation++;manualControls.setVisibility(View.GONE);provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);
        status.setText("Daily data captured · EGX:"+selected);detail.setText(total+" bars across "+groups.length()+" series · structured_partial\nObserved prices only; completeness and bar closure are not verified.");report.setText(out.toString());resultScroll.setVisibility(View.VISIBLE);export.setVisibility(View.VISIBLE);chooseExport.setVisibility(View.VISIBLE);back.setText("Back to stocks");CookieManager.getInstance().flush();
        if(!restoring){try{captureExport.saveLatest(ExportBytes.encode(exportJson));}catch(Exception ex){detail.append("\nLocal recovery copy could not be saved; export before leaving this screen.");}}
        if(android.os.Build.VERSION.SDK_INT<29){export.setText("Choose save location (JSON)");chooseExport.setVisibility(View.GONE);}
        if(manualConfirmed)detail.append("\nManual confirmation: D and 5 years. Actual coverage is given by series dates; full range not verified.");
        detail.append("\nGoal: All available daily data\nCoverage: "+HistoryPolicy.displayCoverage(false)+"\nJSON ready: "+ExportBytes.encode(exportJson).length+" bytes.");
    }
    private void fail(String msg){manualControls.setVisibility(View.GONE);phase="blocked";generation++;captureBusy=false;provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);status.setText("Acquisition not verified");detail.setText(msg+"\n"+detail.getText());exportJson="";export.setVisibility(View.GONE);chooseExport.setVisibility(View.GONE);back.setText("Back to stocks");}
    private void returnHome(){manualControls.setVisibility(View.GONE);phase="idle";generation++;navEpoch++;captureBusy=false;provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);CookieManager.getInstance().flush();work.setVisibility(View.GONE);home.setVisibility(View.VISIBLE);}
    private byte[] currentExport()throws Exception{
        if(!"complete".equals(phase))throw new java.io.IOException("No completed capture");
        byte[] bytes=ExportBytes.encode(exportJson);
        JSONObject x=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
        if(!("EGX:"+selected).equals(x.optString("requested_symbol"))||!"structured_partial".equals(x.optString("status"))||x.getJSONArray("groups").length()==0)throw new java.io.IOException("Capture identity missing");
        return bytes;
    }
    private void setExportBusy(boolean busy){
        exportBusy=busy;export.setEnabled(!busy);chooseExport.setEnabled(!busy);back.setEnabled(!busy);
    }
    private void showExportMessage(String message){
        if(isDestroyed()||isFinishing())return;
        setExportBusy(false);
        if("complete".equals(phase))detail.append("\n"+message);
        else new android.app.AlertDialog.Builder(this).setTitle("Stock Analyser export").setMessage(message).setPositiveButton("OK",null).show();
        Toast.makeText(this,message,Toast.LENGTH_LONG).show();
    }
    private void saveDownloads(){
        if(exportBusy)return;
        try{
            final byte[] bytes=currentExport();final String name=CaptureExport.filename(selected);
            setExportBusy(true);detail.append("\nSaving and checking JSON in Downloads…");
            new Thread(()->{
                try{
                    String saved=captureExport.saveDownloads(bytes,name);
                    runOnUiThread(()->showExportMessage("Saved and verified: Downloads/StockAnalyser/"+saved+" · "+bytes.length+" bytes"));
                }catch(Exception ex){runOnUiThread(()->showExportMessage("Downloads save not verified. Choose another save location. Capture retained. ("+ex.getClass().getSimpleName()+")"));}
            },"sta-json-download").start();
        }catch(Exception ex){showExportMessage("No valid capture to export. Acquire again.");}
    }
    private void chooseDestination(){
        if(exportBusy)return;
        try{
            byte[] bytes=currentExport();captureExport.savePending(bytes);
            setExportBusy(true);
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,CaptureExport.filename(selected));
            startActivityForResult(i,EXPORT);
        }catch(Exception ex){showExportMessage("Could not prepare export. Capture retained.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=EXPORT)return;
        if(result!=RESULT_OK||data==null||data.getData()==null){captureExport.clearPending();showExportMessage("Export cancelled.");return;}
        final Uri destination=data.getData();setExportBusy(true);
        new Thread(()->{
            try{
                byte[] bytes=captureExport.readPending();
                captureExport.writeAndVerify(destination,bytes);
                captureExport.clearPending();
                runOnUiThread(()->showExportMessage("JSON saved and verified · "+bytes.length+" bytes"));
            }catch(Exception ex){runOnUiThread(()->showExportMessage("Export not verified. Saved capture retained; retry. ("+ex.getClass().getSimpleName()+")"));}
        },"sta-json-document").start();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        state.putBoolean("completed_capture","complete".equals(phase)&&!exportJson.isEmpty());state.putString("captured_symbol",selected);super.onSaveInstanceState(state);
    }
    @Override protected void onPause(){CookieManager.getInstance().flush();super.onPause();}
    @Override public void onBackPressed(){if(exportBusy)return;if(work!=null&&work.getVisibility()==View.VISIBLE)returnHome();else super.onBackPressed();}
    @Override protected void onDestroy(){phase="idle";generation++;if(provider!=null)provider.destroy();if(home!=null)home.destroy();super.onDestroy();}
}
