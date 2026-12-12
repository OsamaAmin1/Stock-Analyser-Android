package com.stockanalyser.privateapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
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

/** R36: five-year Date Range experiment before daily capture; existing session and export remain. */
public final class MainActivity extends Activity {
    private static final String LOCAL="file:///android_asset/home.html", SIGNIN="https://www.tradingview.com/accounts/signin/", ACCOUNT_HOME="https://www.tradingview.com/";
    private static final int EXPORT=307;
    private final Handler clock=new Handler(Looper.getMainLooper());
    private WebView home,provider;
    private LinearLayout work;
    private TextView status,detail,report;
    private ScrollView resultScroll;
    private Button back,export,chooseExport,confirmRange; private boolean manualRangeOffered; private CaptureExport captureExport; private boolean exportBusy;
    private String selected="",chartUrl="",probe="",phase="idle",exportJson="";
    private JSONObject registry;
    private long deadline,navEpoch,generation,phaseStarted,probeStarted; private int probes; private boolean triedLogin,sessionVerified; private int externalLoginBlocks; private boolean recoveringLogin; private Button accountHelp; private String lastAuth="not_checked";
    private boolean loaded,probing,foreground,observerSupported;
    private final Runnable poll=this::tick;

    private String asset(String file)throws Exception{
        try(InputStream in=getAssets().open(file)){
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    private boolean allowed(String url){try{Uri u=Uri.parse(url);return "https".equals(u.getScheme())&&("www.tradingview.com".equals(u.getHost())||"tradingview.com".equals(u.getHost()))&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443);}catch(Exception e){return false;}}
    private boolean active(){return phase.equals("checking")||phase.equals("login")||phase.equals("rechecking")||phase.equals("capture");}
    private boolean chart(String url){if(!allowed(url))return false;Uri u=Uri.parse(url);return u.getPath()!=null&&u.getPath().startsWith("/chart/")&&("EGX:"+selected).equals(u.getQueryParameter("symbol"));}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        captureExport=new CaptureExport(this);
        String script;
        try{registry=new JSONObject(asset("registry.json"));probe=asset("auth-probe.js");script=asset("daily-observer.js");}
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
        accountHelp=new Button(this);accountHelp.setText("How to enable TradingView email login");accountHelp.setVisibility(View.GONE);work.addView(accountHelp);
        accountHelp.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.tradingview.com/support/solutions/43000599943-i-want-to-log-in-with-my-email-username-and-password-how-can-i-do-that/")));}catch(Exception e){Toast.makeText(this,"Open TradingView Help in your browser",Toast.LENGTH_LONG).show();}});
        confirmRange=new Button(this);confirmRange.setText("5 years selected — continue to daily");confirmRange.setVisibility(View.GONE);work.addView(confirmRange);
        confirmRange.setOnClickListener(v->{
            if(!phase.equals("capture")||!chart(provider.getUrl()))return;
            confirmRange.setEnabled(false);final long request=generation,epoch=navEpoch;
            provider.evaluateJavascript("typeof window.__staConfirmRange==='function'&&window.__staConfirmRange()",value->{
                if(request!=generation||epoch!=navEpoch||!phase.equals("capture"))return;
                confirmRange.setEnabled(true);
                if("true".equals(value)){confirmRange.setVisibility(View.GONE);detail.setText("Five-year range confirmed by user. Verifying daily interval.");schedule();}
            });
        });
        back=new Button(this);back.setText("Cancel / back to stocks");work.addView(back);back.setOnClickListener(v->{if(!exportBusy)returnHome();});
        observerSupported=WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);
        if(observerSupported){try{WebViewCompat.addDocumentStartJavaScript(provider,script,new java.util.HashSet<>(java.util.Arrays.asList("https://www.tradingview.com","https://tradingview.com")));}catch(Exception e){observerSupported=false;}}
        provider.setWebViewClient(new WebViewClient(){
            @Override public void onPageCommitVisible(WebView v,String url){if(active()&&allowed(url)){loaded=true;tick();}}
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){if(!r.isForMainFrame())return false;if(allowed(r.getUrl().toString()))return false;if(phase.equals("login"))recoverExternalLogin();else if(active())fail("External navigation blocked outside the login phase.");return true;}
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){navEpoch++;loaded=false;probing=false;if(active()&&!allowed(url)){v.stopLoading();if(phase.equals("login"))recoverExternalLogin();else fail("Unexpected provider origin");}}
            @Override public void onPageFinished(WebView v,String url){if(active()&&allowed(url)&&v.getUrl()!=null&&allowed(v.getUrl())){loaded=true;tick();}}
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();if(active())fail("TLS validation failed; certificate not bypassed.");}
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(active()&&r.isForMainFrame())fail("Provider unavailable or connection failed.");}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(active()&&r.isForMainFrame())fail("Provider returned HTTP "+e.getStatusCode()+". Access restrictions are not bypassed.");}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){if(active())fail("Provider browser renderer stopped. Restart application.");return false;}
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
        manualRangeOffered=false;confirmRange.setEnabled(true);confirmRange.setVisibility(View.GONE);
        selected=sym;generation++;navEpoch++;loaded=false;probing=false;phase="checking";exportJson="";triedLogin=false;sessionVerified=false;externalLoginBlocks=0;recoveringLogin=false;accountHelp.setVisibility(View.GONE);probes=0;lastAuth="not_checked";phaseStarted=SystemClock.elapsedRealtime();
        home.setVisibility(View.GONE);work.setVisibility(View.VISIBLE);provider.setVisibility(View.VISIBLE);resultScroll.setVisibility(View.GONE);export.setVisibility(View.GONE);chooseExport.setVisibility(View.GONE);
        back.setText("Cancel / back to stocks");status.setText("Checking saved session · EGX:"+sym);
        detail.setText("The app reuses its own saved TradingView session first. No Chrome cookies or passwords are copied.");
        if(!observerSupported){fail("This Android System WebView does not support document-start observation. Update it and retry.");return;}
        deadline=SystemClock.elapsedRealtime()+25000;provider.loadUrl(ACCOUNT_HOME);schedule();
    }
    private void schedule(){clock.removeCallbacks(poll);if(foreground&&active())clock.postDelayed(poll,1200);}
    private void recoverExternalLogin(){
        if(!phase.equals("login")||recoveringLogin)return;
        recoveringLogin=true;externalLoginBlocks++;navEpoch++;probing=false;loaded=false;
        provider.stopLoading();accountHelp.setVisibility(View.VISIBLE);
        detail.setText("External sign-in blocked safely. Choose Email on the official TradingView page. Google login is not supported inside this browser. Your stock selection is preserved.");
        final long request=generation;
        clock.post(()->{
            recoveringLogin=false;
            if(request!=generation||!phase.equals("login"))return;
            if(externalLoginBlocks>3){fail("Repeated external sign-in redirects. Enable TradingView email/password sign-in in your normal browser, then retry.");return;}
            deadline=SystemClock.elapsedRealtime()+300000;
            provider.loadUrl(SIGNIN);schedule();
        });
    }
    private void openLogin(){
        triedLogin=true;phase="login";phaseStarted=SystemClock.elapsedRealtime();deadline=phaseStarted+300000;loaded=false;probing=false;navEpoch++;
        status.setText("TradingView sign-in · EGX:"+selected);
        accountHelp.setVisibility(View.VISIBLE);
        detail.setText("Choose Email on the official TradingView login page. Google/social sign-in is not supported in this embedded browser. Successful sign-in resumes your stock automatically.");
        provider.loadUrl(SIGNIN);
    }
    private void openChart(){
        sessionVerified=true;accountHelp.setVisibility(View.GONE);CookieManager.getInstance().flush();phase="rechecking";phaseStarted=SystemClock.elapsedRealtime();deadline=phaseStarted+60000;
        loaded=false;probing=false;navEpoch++;status.setText("Session verified · opening EGX:"+selected);detail.setText("Opening the selected chart. No second login required.");
        provider.loadUrl(chartUrl);
    }
    private void tick(){
        clock.removeCallbacks(poll);if(!foreground||!active())return;
        long now=SystemClock.elapsedRealtime();
        if(now>=deadline){
            if(phase.equals("checking")&&!triedLogin){openLogin();schedule();return;}
            fail(phase.equals("capture")?"Daily capture timed out. No fresh verified daily series accepted.":"Phase "+phase+" timed out. Last auth result: "+lastAuth+" · Checks: "+probes);return;
        }
        if(recoveringLogin||!allowed(provider.getUrl())){schedule();return;}
        if(probing){if(now-probeStarted<6000){schedule();return;}probing=false;navEpoch++;}
        long g=generation,e=navEpoch;String url=provider.getUrl();probing=true;probeStarted=now;
        String expression=phase.equals("capture")||phase.equals("rechecking")?"(function(){const a="+probe+";return {auth:a,ready:document.readyState,observer:typeof window.__staDailyTick==='function',capture:"+(phase.equals("capture")?"(a==='access_review_required'||a==='login_required'?null:typeof window.__staDailyTick==='function'?window.__staDailyTick():null)":"null")+"};})()":probe;
        provider.evaluateJavascript(expression,value->{
            if(g!=generation||e!=navEpoch||!active())return;
            probing=false;
            if(!url.equals(provider.getUrl())){schedule();return;}
            probes++;
            if(phase.equals("capture")||phase.equals("rechecking")){
                try{
                    JSONObject packet=new JSONObject(value);String a=packet.optString("auth","unverified");lastAuth=a;
                    if(a.equals("access_review_required")){fail("Provider access review required. No data accepted.");return;}
                    if(a.equals("login_required")){sessionVerified=false;if(!triedLogin){openLogin();schedule();return;}fail("Provider no longer confirms the authenticated session.");return;}
                    if(!sessionVerified){fail("Session evidence missing.");return;}
                    if(!chart(url)){detail.setText("Selected chart URL not confirmed. Checks: "+probes);schedule();return;}
                    if(phase.equals("rechecking")){
                        boolean observer=packet.optBoolean("observer");
                        detail.setText("Session verified on provider page · chart observer: "+(observer?"ready":"waiting")+" · checks: "+probes);
                        if(observer){phase="capture";phaseStarted=SystemClock.elapsedRealtime();deadline=phaseStarted+90000;status.setText("Acquiring daily prices · EGX:"+selected);}
                    }else if(packet.optJSONObject("capture")!=null)handleCapture(packet.getJSONObject("capture").toString(),url);
                    else detail.setText("Waiting for chart observer · checks: "+probes);
                }catch(Exception ex){detail.setText("Waiting for readable chart probe · checks: "+probes);}
            }else{
                String a;
                try{a=(String)new org.json.JSONTokener(value==null?"null":value).nextValue();}catch(Exception ex){a="unverified";}
                if(a==null)a="unverified";lastAuth=a;
                if(a.equals("access_review_required")){fail("Provider access review required. No data accepted.");return;}
                if(a.equals("verified")){openChart();schedule();return;}
                if(phase.equals("checking")&&a.equals("login_required")){openLogin();schedule();return;}
                detail.setText((phase.equals("login")?(externalLoginBlocks>0?"External sign-in blocked. Choose Email; your selected stock is preserved.":"Choose Email on TradingView. Google/social sign-in needs a separate browser."):"Checking session on provider home page.")+"\nAuthentication: "+a+" · Checks: "+probes+" · Elapsed: "+((SystemClock.elapsedRealtime()-phaseStarted)/1000)+"s");
            }
            schedule();
        });schedule();
    }
    private void handleCapture(String value,String url){
        if(!chart(url)){fail("Selected chart identity changed.");return;}
        try{
            JSONObject x=new JSONObject(value);
            String state=x.optString("status","unverified");int frames=x.optInt("framesSeen"),requests=x.optInt("freshRequests");
            detail.setText("Status: "+state+"\nChart messages: "+frames+" · Fresh daily requests: "+requests+" · Rows observed: "+x.optInt("bars"));
            if(state.equals("manual_range_required")){
                if(!manualRangeOffered){manualRangeOffered=true;deadline=SystemClock.elapsedRealtime()+120000;}
                confirmRange.setVisibility(View.VISIBLE);
                detail.setText("Open the chart Date Range menu, select 5 years (5Y), then tap 5 years selected. The app will verify and select daily automatically.");return;
            }
            confirmRange.setVisibility(View.GONE);
            if(state.equals("waiting_date_range")||state.equals("selecting_five_years")||state.equals("settling_date_range"))detail.append("\nDate Range experiment: 5 years; daily interval checked next.");
            if(state.equals("structured_partial")){accept(x);return;}
            if(state.equals("capture_limit_reached")||state.equals("interval_changed")||state.equals("session_access_review_required")||state.equals("session_login_required")||state.equals("observer_unavailable"))fail("Capture stopped: "+state+". No data accepted.");
        }catch(Exception e){detail.setText("Waiting for a readable capture status. No data accepted yet.");}
    }
    private String date(long time){return Instant.ofEpochSecond(time).atZone(ZoneOffset.UTC).toLocalDate().toString();}
    private String price(double x){return String.format(Locale.US,"%.2f",x);}
    private void accept(JSONObject x)throws Exception{accept(x,false);}
    private void accept(JSONObject x,boolean restoring)throws Exception{
        if(!x.optBoolean("interval_change_verified")||!x.optBoolean("fresh_response_detected")||!"1D".equals(x.optString("requested_interval"))||x.optInt("freshRequests")<=0||x.optInt("invalid")!=0){fail("Daily evidence flags are incomplete.");return;}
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
        exportJson=x.toString(2);phase="complete";generation++;provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);
        status.setText("Daily data captured · EGX:"+selected);detail.setText(total+" bars across "+groups.length()+" series · structured_partial\nObserved prices only; completeness and bar closure are not verified.");report.setText(out.toString());resultScroll.setVisibility(View.VISIBLE);export.setVisibility(View.VISIBLE);chooseExport.setVisibility(View.VISIBLE);back.setText("Back to stocks");CookieManager.getInstance().flush();
        if(!restoring){try{captureExport.saveLatest(ExportBytes.encode(exportJson));}catch(Exception ex){detail.append("\nLocal recovery copy could not be saved; export before leaving this screen.");}}
        if(android.os.Build.VERSION.SDK_INT<29){export.setText("Choose save location (JSON)");chooseExport.setVisibility(View.GONE);}
        JSONObject range=x.optJSONObject("date_range_experiment");
        if(range!=null)detail.append("\nR36 five-year experiment: "+range.optString("mode")+". Actual range shown by observed series dates above; selection effect not independently verified.");
        detail.append("\nRequested history: All available daily data (automatic)\nCoverage: "+HistoryPolicy.displayCoverage(false)+"\nJSON ready: "+ExportBytes.encode(exportJson).length+" bytes.");
    }
    private void fail(String msg){confirmRange.setVisibility(View.GONE);phase="blocked";generation++;recoveringLogin=false;clock.removeCallbacks(poll);provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);status.setText("Acquisition not verified");detail.setText(msg+"\n"+detail.getText());exportJson="";export.setVisibility(View.GONE);chooseExport.setVisibility(View.GONE);back.setText("Back to stocks");}
    private void returnHome(){confirmRange.setVisibility(View.GONE);phase="idle";generation++;recoveringLogin=false;accountHelp.setVisibility(View.GONE);navEpoch++;clock.removeCallbacks(poll);provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);CookieManager.getInstance().flush();work.setVisibility(View.GONE);home.setVisibility(View.VISIBLE);}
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
    @Override protected void onResume(){super.onResume();foreground=true;schedule();}
    @Override protected void onPause(){foreground=false;clock.removeCallbacks(poll);CookieManager.getInstance().flush();super.onPause();}
    @Override public void onBackPressed(){if(exportBusy)return;if(work!=null&&work.getVisibility()==View.VISIBLE)returnHome();else super.onBackPressed();}
    @Override protected void onDestroy(){phase="idle";generation++;clock.removeCallbacksAndMessages(null);if(provider!=null)provider.destroy();if(home!=null)home.destroy();super.onDestroy();}
}
