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

/** R40: coverage-first trading; PC-style destination/readiness/structure separation on Android. */
public final class MainActivity extends Activity {
    private static final String LOCAL="file:///android_asset/home.html", SIGNIN="https://www.tradingview.com/accounts/signin/";
    private static final int EXPORT=307, HOME_IMPORT=308;
    private CaptureCatalog library; private String activeHash="", homeStatus="idle", homeMessage="Select a registered company."; private boolean homeLoaded,workspaceOpen;
    private WebView home,provider;
    private LinearLayout work;
    private TextView status,detail,report;
    private ScrollView resultScroll;
    private Button back,export,chooseExport,manualLogin,manualChart,manualCapture; private Button openWorkspace; private LinearLayout manualControls; private CaptureExport captureExport; private boolean exportBusy,captureBusy;
    private String selected="",chartUrl="",phase="idle",exportJson="";
    private JSONObject registry;
    private long navEpoch,generation;
    private final android.os.Handler acquisitionClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable acquisitionPoll=this::acquisitionTick;
    private FrameLayout providerFrame; private LinearLayout loadingPanel; private ProgressBar progressBar; private TextView progressLabel; private boolean automatic,foreground; private long stageDeadline,probeEpoch; private int financeIndex,stable; private String financeScript="",lastSignature=""; private boolean rangeAttempted; private long rangeAttemptAt; private JSONObject tradingPending,financeBest,financeLast; private JSONArray financePages; private String financeProbeScript="",financeNavigation="not_started"; private int financePolls,financeErrors; private long tradingStart;
    private static final String[] FINANCE={"income-statement","balance-sheet","cash-flow","statistics-and-ratios","dividends","earnings"};
    private boolean observerSupported;
    private FinancialRun financialRun;
    private java.util.List<FinancialRun.Stage> financialPlan;
    private String unifiedScript="",qualificationScript="";
    private JSONObject[] financialDiagnostics;
    private int[] stagePolls,stageErrors;
    private Instant financialWallStart;
    private long financialMonoStart;
    private boolean providerDead;

    // R42 supplementary stages follow all six primary captures; dividends are never revisited.
    private static final String[] EXTRA_CATEGORIES={"income-statement","balance-sheet","cash-flow","statistics-and-ratios","earnings"};
    private String supplementScript=""; private JSONArray supplementPages,supplementAttempts;
    private boolean supplemental(){return financeIndex>=FINANCE.length&&financeIndex<FINANCE.length+EXTRA_CATEGORIES.length;}
    private String supplementalCategory(){return EXTRA_CATEGORIES[financeIndex-FINANCE.length];}
    private String supplementalView(){return "quarterly";}


    private String asset(String file)throws Exception{
        try(InputStream in=getAssets().open(file)){
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    private boolean allowed(String url){try{Uri u=Uri.parse(url);return "https".equals(u.getScheme())&&("www.tradingview.com".equals(u.getHost())||"tradingview.com".equals(u.getHost()))&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443);}catch(Exception e){return false;}}
    private boolean active(){return phase.equals("manual")||phase.equals("financial");}
    private boolean chart(String url){if(!allowed(url))return false;Uri u=Uri.parse(url);return u.getPath()!=null&&u.getPath().startsWith("/chart/")&&("EGX:"+selected).equals(u.getQueryParameter("symbol"));}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        captureExport=new CaptureExport(this);
        String script;
        try{registry=new JSONObject(asset("registry.json"));script=asset("daily-observer.js");financeScript=asset("financial-mobile.js");financeProbeScript=asset("financial-probe-mobile.js");supplementScript=asset("financial-supplement.js");unifiedScript=asset("financial-unified.js");qualificationScript=asset("financial-qualification.js");financialPlan=readFinancialPlan();library=new CaptureCatalog(this,registry);}
        catch(Exception e){TextView err=new TextView(this);err.setText("Bundled acquisition assets unavailable");setContentView(err);return;}
        FrameLayout root=new FrameLayout(this);root.setFitsSystemWindows(true);setContentView(root);
        home=new WebView(this);configure(home,true);home.getSettings().setBlockNetworkLoads(true);root.addView(home,new FrameLayout.LayoutParams(-1,-1));
        home.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();if(r.isForMainFrame()&&"sta-action".equals(u.getScheme()))handleHome(u);return true;} @Override public void onPageFinished(WebView v,String url){if(LOCAL.equals(url)){homeLoaded=true;sendHome();}}});
        work=new LinearLayout(this);work.setOrientation(LinearLayout.VERTICAL);work.setBackgroundColor(Color.rgb(244,247,250));root.addView(work,new FrameLayout.LayoutParams(-1,-1));
        TextView heading=text("Stock Analyser  ·  Osama Amin™",20);heading.setTextColor(Color.WHITE);heading.setBackgroundColor(Color.rgb(18,43,71));work.addView(heading);
        status=text("",19);work.addView(status);detail=text("",14);work.addView(detail);
        providerFrame=new FrameLayout(this);work.addView(providerFrame,new LinearLayout.LayoutParams(-1,0,1));
        provider=new WebView(this);configure(provider,false);providerFrame.addView(provider,new FrameLayout.LayoutParams(-1,-1));
        loadingPanel=new LinearLayout(this);loadingPanel.setOrientation(LinearLayout.VERTICAL);loadingPanel.setGravity(android.view.Gravity.CENTER);loadingPanel.setPadding(32,24,32,24);loadingPanel.setBackgroundColor(Color.rgb(244,247,250));providerFrame.addView(loadingPanel,new FrameLayout.LayoutParams(-1,-1));
        progressLabel=text("Acquiring company data",18);loadingPanel.addView(progressLabel,new LinearLayout.LayoutParams(-1,-2));
        progressBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progressBar.setMax(1+financialPlan.size());loadingPanel.addView(progressBar,new LinearLayout.LayoutParams(-1,-2));
        loadingPanel.setVisibility(View.GONE);
        resultScroll=new ScrollView(this);report=text("",14);report.setTextIsSelectable(true);resultScroll.addView(report);work.addView(resultScroll,new LinearLayout.LayoutParams(-1,0,1));resultScroll.setVisibility(View.GONE);
        export=new Button(this);export.setText("Save JSON to Downloads");export.setVisibility(View.GONE);work.addView(export);
        export.setOnClickListener(v->{if(android.os.Build.VERSION.SDK_INT>=29)saveDownloads();else chooseDestination();});
        chooseExport=new Button(this);chooseExport.setText("Choose another save location");chooseExport.setVisibility(View.GONE);work.addView(chooseExport);
        chooseExport.setOnClickListener(v->chooseDestination());
        openWorkspace=new Button(this);openWorkspace.setText("Open analysis workspace");openWorkspace.setVisibility(View.GONE);work.addView(openWorkspace);
        openWorkspace.setOnClickListener(v->{try{byte[] bytes=currentExport();captureExport.saveLatest(bytes);startActivity(new Intent(this,WorkspaceActivity.class).putExtra("symbol",selected).putExtra("offer_analysis",true));}catch(Exception e){Toast.makeText(this,"No completed capture available",Toast.LENGTH_LONG).show();}});
        manualControls=new LinearLayout(this);manualControls.setOrientation(LinearLayout.HORIZONTAL);work.addView(manualControls);
        manualLogin=new Button(this);manualLogin.setText("1. Login");manualControls.addView(manualLogin,new LinearLayout.LayoutParams(0,-2,1));
        manualChart=new Button(this);manualChart.setText("2. Chart");manualControls.addView(manualChart,new LinearLayout.LayoutParams(0,-2,1));
        manualCapture=new Button(this);manualCapture.setText("3. Capture");manualControls.addView(manualCapture,new LinearLayout.LayoutParams(0,-2,1));
        manualControls.setVisibility(View.GONE);
        manualLogin.setOnClickListener(v->{
            if(!phase.equals("manual"))return;
            automatic=false;acquisitionClock.removeCallbacks(acquisitionPoll);captureBusy=false;manualCapture.setEnabled(true);navEpoch++;
            detail.setText("Sign in on the official page if required, then tap Chart. Use Email if external sign-in is unsupported.");
            provider.loadUrl(SIGNIN);
        });
        manualChart.setOnClickListener(v->{
            if(!phase.equals("manual"))return;
            automatic=false;acquisitionClock.removeCallbacks(acquisitionPoll);captureBusy=false;manualCapture.setEnabled(true);navEpoch++;CookieManager.getInstance().flush();
            detail.setText("Select Date Range: 1 year in 1 day intervals. Wait until loaded, then tap Capture.");
            provider.loadUrl(chartUrl);
        });
        manualCapture.setOnClickListener(v->{
            if(!phase.equals("manual")||captureBusy)return;
            if(!chart(provider.getUrl())){detail.setText("Open the selected stock using Chart, then choose the one-year daily preset.");return;}
            new android.app.AlertDialog.Builder(this).setTitle("Capture daily data?")
                .setMessage("Confirm you selected the one-year daily preset and waited for the chart to load. Only observed daily bars will be saved.")
                .setNegativeButton("Not yet",null).setPositiveButton("Capture",(dialog,which)->captureManual()).show();
        });
        back=new Button(this);back.setText("Cancel / back to stocks");work.addView(back);back.setOnClickListener(v->{if(!exportBusy)returnHome();});
        observerSupported=WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);
        if(observerSupported){try{WebViewCompat.addDocumentStartJavaScript(provider,script,new java.util.HashSet<>(java.util.Arrays.asList("https://www.tradingview.com","https://tradingview.com")));}catch(Exception e){observerSupported=false;}}
        provider.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                if(!r.isForMainFrame()||allowed(r.getUrl().toString()))return false;
                if(phase.equals("manual"))manualFallback("External sign-in is unsupported. Use the official Email login if required.");
                else if(phase.equals("financial"))stopFinancial("external_navigation_blocked");
                return true;
            }
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){
                navEpoch++;captureBusy=false;manualCapture.setEnabled(true);
                if(active()&&!allowed(url)&&!"about:blank".equals(url)){v.stopLoading();if(phase.equals("financial"))stopFinancial("unexpected_origin");else manualFallback("External navigation blocked. Use Login or Chart.");}
                if(phase.equals("financial")&&allowed(url))financeNavigation=FinancialPagePolicy.matches(url,financialUrl())?"navigation_started":"redirect_pending_review";
            }
            @Override public void onPageFinished(WebView v,String url){
                if(!phase.equals("financial"))return;
                if(FinancialPagePolicy.matches(url,financialUrl()))financeNavigation="page_finished";
                else if(FinancialPagePolicy.isLogin(url))stopFinancial("login_required");
                else if(allowed(url))financeNavigation="destination_mismatch";

            }
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();if(phase.equals("financial"))stopFinancial("tls_error");else if(active())manualFallback("TLS validation failed. Retry only on the official provider page.");}
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()&&active()){if(phase.equals("financial")){if(FinancialPagePolicy.matches(r.getUrl().toString(),financialUrl()))stopFinancial("connection_error");}else manualFallback("Provider connection failed. Tap Chart to retry.");}}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(active()&&r.isForMainFrame()){if(phase.equals("financial")){if(FinancialPagePolicy.matches(r.getUrl().toString(),financialUrl())||FinancialPagePolicy.isLogin(r.getUrl().toString()))stopFinancial("http_"+e.getStatusCode());}else manualFallback("Provider returned HTTP "+e.getStatusCode()+". Follow its instructions.");}}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){providerDead=true;navEpoch++;probeEpoch++;captureBusy=false;providerFrame.removeView(v);v.destroy();if(phase.equals("financial"))stopFinancial("provider_renderer_gone");else if(active())fail("Provider renderer stopped. Restart Stock Analyser to acquire again.");return true;}
        });
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(provider,false);
        work.setVisibility(View.GONE);restoreHome();home.loadUrl(LOCAL);
    }
    private android.content.SharedPreferences homePrefs(){return getSharedPreferences("home-r51",MODE_PRIVATE);}
    private void rememberHome(){homePrefs().edit().putString("selected",selected).putString("active",activeHash).apply();}
    private void restoreHome(){selected=homePrefs().getString("selected","");if(!registry.has(selected))selected="";activeHash=homePrefs().getString("active","");try{if(!activeHash.isEmpty()&&!selected.equals(library.summary(activeHash,false).optString("symbol")))activeHash="";}catch(Exception e){activeHash="";}if(!activeHash.isEmpty()){homeStatus="finished";homeMessage="Saved capture loaded; acquisition date unchanged.";}else if(!selected.isEmpty())homeMessage="Ready for a new acquisition.";}
    private void recent(String ticker){try{JSONArray old=new JSONArray(homePrefs().getString("recent","[]")),next=new JSONArray().put(ticker);for(int i=0;i<old.length()&&next.length()<6;i++){String v=old.optString(i);if(registry.has(v)&&!v.equals(ticker))next.put(v);}homePrefs().edit().putString("recent",next.toString()).apply();}catch(Exception ignored){}}
    private void sendHome(){if(!homeLoaded||home==null||library==null||isFinishing()||isDestroyed())return;try{JSONObject state=new JSONObject().put("selected",selected).put("status",homeStatus).put("message",homeMessage).put("recent",new JSONArray(homePrefs().getString("recent","[]"))).put("captures",library.list(selected));JSONObject a=null;if(!activeHash.isEmpty())try{a=library.summary(activeHash,true);}catch(Exception ignored){}state.put("active",a==null?JSONObject.NULL:a);JSONObject ready=new JSONObject();if(a!=null){try{String digest=asset("private-engine.sha256").trim();JSONObject result=new JSONObject(new String(new AssessmentCache(this,activeHash,digest).load(),StandardCharsets.UTF_8));if(activeHash.equals(result.optString("source_sha256"))&&("EGX:"+selected).equals(result.optString("symbol"))){JSONObject independent=result.optJSONObject("independent");String technical=independent==null?"Unavailable":independent.optString("technical","Unavailable"),fund=independent==null?"Unavailable":independent.optString("fundamental","Unavailable");ready.put("2","Assessment available").put("3",technical).put("4",fund);for(int i=5;i<=9;i++)ready.put(String.valueOf(i),result.optString("integrated_status","Unavailable"));a.put("analysis",result.optString("integrated_status","Unavailable"));}}catch(Exception ignored){}}state.put("readiness",ready);String b=android.util.Base64.encodeToString(state.toString().getBytes(StandardCharsets.UTF_8),android.util.Base64.NO_WRAP);home.evaluateJavascript("window.receiveHome('"+b+"')",null);}catch(Exception ignored){}}
    private void showHome(){work.setVisibility(View.GONE);home.setVisibility(View.VISIBLE);home.bringToFront();sendHome();}
    private void selectHome(String ticker){if(!registry.has(ticker))return;if(!ticker.equals(selected)){selected=ticker;activeHash="";homeStatus="idle";homeMessage="Ready for a new acquisition.";}recent(ticker);rememberHome();sendHome();}
    private void loadHome(String hash)throws Exception{JSONObject info=library.summary(hash,false);if(!selected.equals(info.getString("symbol")))throw new java.io.IOException("Capture belongs to another company");activeHash=hash;homeStatus="finished";homeMessage="Saved capture loaded; no new acquisition.";rememberHome();sendHome();}
    private void openRoute(int screen){if(workspaceOpen||screen<2||screen>13)return;if(activeHash.isEmpty()){Toast.makeText(this,"Acquire or load a capture first",Toast.LENGTH_LONG).show();return;}try{byte[] b=library.read(activeHash);if(screen>=11){workspaceOpen=true;startActivity(new Intent(this,TradingChartActivity.class).putExtra("symbol",selected).putExtra("capture_hash",activeHash).putExtra("entry_page",screen==12?"editor":screen==13?"library":"chart"));return;}captureExport.saveLatest(b);workspaceOpen=true;startActivity(new Intent(this,WorkspaceActivity.class).putExtra("symbol",selected).putExtra("capture_hash",activeHash).putExtra("screen",screen).putExtra("offer_analysis",true));}catch(Exception e){workspaceOpen=false;Toast.makeText(this,"Saved capture unavailable",Toast.LENGTH_LONG).show();}}
    private void importCapture(Uri uri){try(InputStream in=getContentResolver().openInputStream(uri)){byte[] bytes=ExportBytes.read(in);String hash=library.save(bytes);JSONObject info=library.summary(hash,false);selectHome(info.getString("symbol"));loadHome(hash);Toast.makeText(this,"Saved original capture; analysis not yet run",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Capture rejected: identity or data invalid",Toast.LENGTH_LONG).show();}}
    private void exportCapture(String hash)throws Exception{JSONObject info=library.summary(hash,false);if(!selected.equals(info.getString("symbol")))return;byte[] b=library.read(hash);captureExport.savePending(b);setExportBusy(true);Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,selected+"_"+info.getString("date").substring(0,10)+"_"+hash.substring(0,8)+".json");startActivityForResult(i,EXPORT);}
    private void handleHome(Uri uri){String action=uri.getHost();if(action==null||exportBusy||workspaceOpen)return;if("cancel".equals(action)){if(active())returnHome();return;}if(active())return;try{String ticker=uri.getQueryParameter("symbol"),hash=uri.getQueryParameter("hash");switch(action){case "select":selectHome(ticker==null?"":ticker);break;case "start":if(ticker!=null&&registry.has(ticker)&&ticker.equals(selected)){recent(ticker);begin(ticker);}break;case "load":loadHome(hash);break;case "route":openRoute(Integer.parseInt(uri.getQueryParameter("screen")));break;case "import":{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,HOME_IMPORT);break;}case "export":exportCapture(hash);break;case "delete":{JSONObject info=library.summary(hash,false);if(!selected.equals(info.getString("symbol")))return;new android.app.AlertDialog.Builder(this).setTitle("Delete saved capture?").setMessage(info.optString("date")+". This deletes the local capture only.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{try{library.delete(hash);if(hash.equals(activeHash)){activeHash="";homeStatus="idle";homeMessage="Capture deleted.";rememberHome();}sendHome();}catch(Exception e){Toast.makeText(this,"Could not delete capture",Toast.LENGTH_LONG).show();}}).show();break;}default:break;}}catch(Exception e){Toast.makeText(this,"Home action unavailable",Toast.LENGTH_LONG).show();}}
    private TextView text(String val,int sp){TextView t=new TextView(this);t.setText(val);t.setTextSize(sp);t.setTextColor(Color.rgb(23,37,54));t.setPadding(18,12,18,12);return t;}
    private void configure(WebView w,boolean local){WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(!local);s.setAllowContentAccess(false);s.setAllowFileAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);s.setSafeBrowsingEnabled(true);}
    private void begin(String sym){
        openWorkspace.setVisibility(View.GONE);
        if(providerDead){Toast.makeText(this,"Provider renderer stopped. Restart Stock Analyser before a new acquisition.",Toast.LENGTH_LONG).show();return;}
        activeHash="";rememberHome();
        chartUrl=registry.optString(sym,"");if(!allowed(chartUrl)||!("EGX:"+sym).equals(Uri.parse(chartUrl).getQueryParameter("symbol")))return;
        selected=sym;generation++;navEpoch++;phase="manual";exportJson="";captureBusy=false;tradingPending=null;financePages=new JSONArray();rangeAttempted=false;rangeAttemptAt=0;stable=0;lastSignature="";
        home.setVisibility(View.GONE);work.setVisibility(View.VISIBLE);providerFrame.setVisibility(View.VISIBLE);provider.setVisibility(View.VISIBLE);resultScroll.setVisibility(View.GONE);export.setVisibility(View.GONE);chooseExport.setVisibility(View.GONE);
        manualControls.setVisibility(View.GONE);manualCapture.setEnabled(true);
        back.setText("Cancel");status.setText("Acquiring data · EGX:"+sym);
        detail.setText("");showProgress(0,"Loading trading history");
        if(!observerSupported){fail("This Android System WebView does not support document-start observation. Update it and retry.");return;}
        automatic=true;tradingStart=android.os.SystemClock.elapsedRealtime();stageDeadline=tradingStart+40000;provider.loadUrl(chartUrl);scheduleAcquisition();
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
                if("structured_partial".equals(state)){x.put("range_control","manual_user_confirmation");startFinancial(x);return;}
                detail.setText("No capture saved: "+state+". Chart messages: "+x.optInt("framesSeen")+" · Daily requests: "+x.optInt("freshRequests")+". Keep the selected chart on D, wait, then tap Capture again.");
            }catch(Exception ex){detail.setText("No readable chart snapshot. Keep the selected chart open, wait, then tap Capture again.");}
        });
    }
    private void showProgress(int step,String message){
        providerFrame.setVisibility(View.VISIBLE);provider.setVisibility(View.VISIBLE);loadingPanel.setVisibility(View.VISIBLE);
        progressBar.setIndeterminate(true);progressBar.setProgress(step);progressLabel.setText(message+"  ("+step+"/"+progressBar.getMax()+" completed)");manualControls.setVisibility(View.GONE);
        // Keep provider attached and visible behind Home during automatic acquisition.
        homeStatus="acquiring";homeMessage=message;home.setVisibility(View.VISIBLE);home.bringToFront();sendHome();
    }
    private void scheduleAcquisition(){acquisitionClock.removeCallbacks(acquisitionPoll);if(foreground&&active()&&(automatic||phase.equals("financial")))acquisitionClock.postDelayed(acquisitionPoll,1500);}
    private void manualFallback(String message){
        if(!phase.equals("manual"))return;
        automatic=false;captureBusy=false;acquisitionClock.removeCallbacks(acquisitionPoll);loadingPanel.setVisibility(View.GONE);manualControls.setVisibility(View.VISIBLE);manualCapture.setEnabled(true);
        detail.setText(message+" Select 1 year in 1 day intervals, then Capture. Login only if requested by the provider.");
        homeStatus="attention";homeMessage=message;work.bringToFront();sendHome();
    }
    private java.util.List<FinancialRun.Stage> readFinancialPlan() throws Exception {
        JSONObject config=new JSONObject(asset("financial-stages.json"));JSONArray rows=config.getJSONArray("stages");
        java.util.List<FinancialRun.Stage> plan=new java.util.ArrayList<>();
        for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);JSONArray names=row.getJSONArray("units");java.util.List<String> units=new java.util.ArrayList<>();
            for(int j=0;j<names.length();j++)units.add(names.getString(j));
            String category=row.getString("category"),view=row.getString("view");
            if(!java.util.Arrays.asList(FINANCE).contains(category)||!java.util.Arrays.asList("annual","quarterly","fiscal").contains(view))throw new IllegalArgumentException("Invalid financial registry");
            plan.add(new FinancialRun.Stage(category,view,units,config.getLong("default_budget_ms")));
        }
        if(plan.size()!=FINANCE.length+EXTRA_CATEGORIES.length)throw new IllegalArgumentException("Financial registry coverage");
        for(int i=0;i<plan.size();i++){String category=i<FINANCE.length?FINANCE[i]:EXTRA_CATEGORIES[i-FINANCE.length];String view=i>=FINANCE.length?"quarterly":"dividends".equals(category)?"fiscal":"annual";if(!category.equals(plan.get(i).category())||!view.equals(plan.get(i).view()))throw new IllegalArgumentException("Financial registry order");}
        return plan;
    }
    private long mono(){return android.os.SystemClock.elapsedRealtime();}
    private String stageUrl(FinancialRun.Stage stage){
        String cat=stage.category();return "https://www.tradingview.com/symbols/EGX-"+selected+"/financials-"+cat+"/"+("earnings".equals(cat)?"?earnings-period=FQ&revenues-period=FY":"");
    }
    private String financialUrl(){return financialRun==null||financialRun.finished()?"":stageUrl(financialRun.stage());}
    private boolean financialActive(){return phase.equals("financial")&&financialRun!=null&&!financialRun.finished();}
    private void startFinancial(JSONObject trading){
        // R44: record the verified chart address before financial navigation.
        final String observedUrl=provider.getUrl();
        try{
            if(!chart(observedUrl))throw new IllegalStateException("chart_identity_unavailable");
            Uri actual=Uri.parse(observedUrl);
            JSONObject observation=new JSONObject();
            observation.put("source_url",actual.buildUpon().clearQuery().appendQueryParameter("symbol",actual.getQueryParameter("symbol")).fragment(null).build().toString());
            observation.put("captured_at",Instant.now().toString());
            observation.put("source_url_basis","observed_chart_address_symbol_only");
            trading.put("trading_observation",observation);
        }catch(Exception ex){/* Missing provenance remains unavailable; acquisition still proceeds. */}
        tradingPending=trading;automatic=false;captureBusy=false;phase="financial";financePages=new JSONArray();supplementPages=new JSONArray();detail.setText("");
        financialMonoStart=mono();financialWallStart=Instant.now();financialRun=new FinancialRun(financialPlan,financialMonoStart);
        financialDiagnostics=new JSONObject[financialPlan.size()];stagePolls=new int[financialPlan.size()];stageErrors=new int[financialPlan.size()];
        nextFinancial();
    }
    private void nextFinancial(){
        if(!financialActive())return;
        financeIndex=financialRun.index();navEpoch++;probeEpoch++;captureBusy=false;financeNavigation="navigation_requested";
        showProgress(financeIndex+1,"Loading "+financialRun.stage().category()+" · "+financialRun.stage().view());
        try{provider.stopLoading();provider.loadUrl(financialUrl());}catch(Exception e){stopFinancial("connection_error");return;}
        scheduleAcquisition();
    }
    private void stopFinancial(String reason){
        if(!financialActive())return;
        probeEpoch++;captureBusy=false;
        stageErrors[financialRun.index()]++;
        applyFinancial(financialRun.fault(financialRun.index(),financialRun.epoch(),mono(),reason));
    }
    private void applyFinancial(FinancialRun.Step step){
        if(!phase.equals("financial"))return;
        switch(step.command()){
            case FINISH: probeEpoch++;captureBusy=false;finishAcquisition();return;
            case NEXT_STAGE: nextFinancial();return;
            case RELOAD:
                navEpoch++;probeEpoch++;captureBusy=false;financeNavigation="bounded_reload";
                try{provider.stopLoading();provider.loadUrl(financialUrl());}catch(Exception e){stopFinancial("connection_error");return;}
                break;
            case SELECT: financialEvaluate(step.unit(),step.token());return;
            case OBSERVE: case WAIT: break;
        }
        scheduleAcquisition();
    }
    private void financialEvaluate(String actionUnit,String actionToken){
        if(!financialActive()||captureBusy)return;
        if(mono()>=financialRun.deadline()){applyFinancial(financialRun.tick(mono()));return;}
        String url=provider.getUrl();
        if(FinancialPagePolicy.isLogin(url)){stopFinancial("login_required");return;}
        if(url!=null&&!allowed(url)&&!"about:blank".equals(url)){stopFinancial("unexpected_origin");return;}
        final int index=financialRun.index();final long epoch=financialRun.epoch(),g=generation,e=navEpoch,p=++probeEpoch;
        if(!FinancialPagePolicy.matches(url,financialUrl())){
            financeNavigation="waiting_matching_destination";
            // Destination is not evidence. A bounded reload may recover an ordinary failed navigation.
            java.util.List<FinancialLifecycle.Observation> obs=new java.util.ArrayList<>();
            for(String id:financialRun.stage().units())obs.add(new FinancialLifecycle.Observation(id,FinancialLifecycle.State.LOADING,"",null,"document_not_ready",null));
            applyFinancial(financialRun.observe(index,epoch,mono(),obs));return;
        }
        final boolean action=actionUnit!=null;final FinancialRun.Stage stage=financialRun.stage();stagePolls[index]++;
        final String expression;
        try{
            JSONObject cfg=new JSONObject();cfg.put("category",stage.category());cfg.put("view",stage.view());cfg.put("expected_path",FinancialPagePolicy.path(financialUrl()));cfg.put("include_auxiliary",stage.units().contains("auxiliary"));
            if(action){cfg.put("action_unit",actionUnit);cfg.put("action_token",actionToken);}
            expression="(function(){try{return ("+unifiedScript+")("+cfg.toString()+",("+financeScript+"),("+financeProbeScript+"),("+qualificationScript+"),("+supplementScript+"));}catch(e){return {host_error:String(e.name||'Error')};}})()";
        }catch(Exception ex){stopFinancial("evaluation_error");return;}
        captureBusy=true;
        try{provider.evaluateJavascript(expression,value->{
            if(g!=generation||p!=probeEpoch||!financialActive()||index!=financialRun.index()||epoch!=financialRun.epoch())return;
            captureBusy=false;
            if(e!=navEpoch||!FinancialPagePolicy.matches(provider.getUrl(),financialUrl())){scheduleAcquisition();return;}
            if(mono()>=financialRun.deadline()){applyFinancial(financialRun.tick(mono()));return;}
            try{
                JSONObject packet=new JSONObject(value);
                if(packet.has("host_error"))throw new IllegalStateException("browser_adapter_error");
                JSONObject diag=packet.optJSONObject("raw_probe");if(diag==null)diag=new JSONObject();
                diag.put("navigation",financeNavigation);diag.put("unified_diagnostics",packet.optJSONObject("diagnostics"));
                if(action){
                    // A control dispatch is never accepted as a data observation.
                    JSONObject a=packet.optJSONObject("action");
                    if(a==null||!"dispatched".equals(a.optString("status")))stageErrors[index]++;
                    scheduleAcquisition();return;
                }
                financialDiagnostics[index]=diag;
                JSONArray raw=packet.getJSONArray("units");java.util.List<FinancialLifecycle.Observation> obs=new java.util.ArrayList<>();
                for(int i=0;i<raw.length();i++){
                    JSONObject u=raw.getJSONObject(i);FinancialLifecycle.State state=FinancialLifecycle.State.valueOf(u.getString("state"));if(state==FinancialLifecycle.State.ERROR)stageErrors[index]++;
                    obs.add(new FinancialLifecycle.Observation(u.getString("unit"),state,u.optString("signature",""),u.isNull("payload")?null:u.optString("payload",null),u.optString("reason","not_observed"),u.optString("controlToken",null)));
                }
                applyFinancial(financialRun.observe(index,epoch,mono(),obs));
            }catch(Exception ex){stopFinancial("evaluation_error");}
        });}catch(Exception ex){captureBusy=false;stopFinancial("evaluation_error");return;}
        scheduleAcquisition();
    }
    private JSONObject unitAvailability(FinancialRun.Result result)throws Exception{
        JSONObject availability=new JSONObject();
        for(String id:result.stage().units()){
            FinancialLifecycle.Checkpoint cp=result.observations().get(id);JSONObject item=new JSONObject();
            item.put("status",cp==null?"UNAVAILABLE":"OBSERVED");if(cp==null)item.put("reason",result.unavailable().get(id));else{item.put("qualification",cp.state().name());item.put("observed_at",financialWallStart.plusMillis(cp.observedAt()-financialMonoStart).toString());}
            availability.put(id,item);
        }
        return availability;
    }
    private boolean tableHasNumbers(JSONObject table)throws Exception{
        JSONArray rows=table.getJSONArray("rows");for(int i=0;i<rows.length();i++){JSONArray cells=rows.getJSONObject(i).getJSONArray("cells");for(int j=0;j<cells.length();j++)if("DISPLAYED".equals(cells.getJSONObject(j).optString("status"))&&cells.getJSONObject(j).optJSONObject("display_number")!=null)return true;}return false;
    }
    private void serializeFinancial()throws Exception{
        int index=0;
        for(FinancialRun.Result r:financialRun.results()){
            FinancialRun.Stage stage=r.stage();JSONObject row=new JSONObject();row.put("category",stage.category());row.put("requested_view",stage.view());row.put("source_url",stageUrl(stage));row.put("captured_at",Instant.now().toString());row.put("coverage","partial_unverified");row.put("exit_reason",r.exitReason());row.put("unit_availability",unitAvailability(r));row.put("recovery_trace",new JSONArray(r.trace()));
            JSONObject evidence=financialDiagnostics[index]==null?new JSONObject():new JSONObject(financialDiagnostics[index].toString());
            JSONArray tables=new JSONArray();JSONObject aux=null;boolean numeric=false,allVerified=true;int tableCount=0;
            for(String id:stage.units()){
                FinancialLifecycle.Checkpoint cp=r.observations().get(id);
                if("auxiliary".equals(id)){if(cp!=null)aux=new JSONObject(cp.payload());continue;}
                tableCount++;if(cp==null){allVerified=false;continue;}JSONObject table=new JSONObject(cp.payload());tables.put(table);numeric|=tableHasNumbers(table);allVerified&=cp.state()==FinancialLifecycle.State.VERIFIED;
            }
            row.put("polls",stagePolls[index]);row.put("evaluation_errors",stageErrors[index]);row.put("stable_matches",tables.length()>0?2:0);
            evidence.put("numerical_values_observed",numeric);evidence.put("direct_tables",tables);evidence.put("parser_status",numeric?"displayed_cells_observed":tables.length()>0?"no_displayed_cells":"unavailable");
            if(aux!=null)evidence.put("financial_extras",aux);
            if("quarterly".equals(stage.view())){
                evidence.put("revision","R43");evidence.put("category",stage.category());evidence.put("requested_view",stage.view());evidence.put("tables",tables);evidence.put("view_verified",allVerified&&tables.length()==tableCount);evidence.put("partial_sections_observed",tables.length()>0&&tables.length()<tableCount);evidence.put("coverage","partial_unverified");evidence.put("authorization","NONE");
                row.put("status",tables.length()==0?"unavailable":tables.length()<tableCount?"partial_sections_observed":allVerified?"view_observed":"header_only_observed");row.put("evidence",evidence);supplementPages.put(row);
            }else{
                JSONObject diag=new JSONObject();diag.put("navigation",evidence.optString("navigation","not_attempted"));diag.put("actual_path",evidence.optString("document_path"));diag.put("polls",stagePolls[index]);diag.put("evaluation_errors",stageErrors[index]);diag.put("stable_matches",tables.length()>0?2:0);diag.put("exit_reason",r.exitReason());diag.put("last_probe_status",evidence.optString("parser_status"));diag.put("document_ready_state",evidence.optString("document_ready_state"));diag.put("counters",evidence.optJSONObject("counters"));
                row.put("diagnostics",diag);row.put("probe",evidence);row.put("numerical_values_observed",numeric);row.put("status",numeric?"direct_css_statement_observed":tables.length()>0?"no_displayed_cells":"unavailable");financePages.put(row);
            }
            index++;
        }
    }
    private void finishAcquisition(){
        acquisitionClock.removeCallbacks(acquisitionPoll);automatic=false;
        try{
            serializeFinancial();
            JSONObject f=new JSONObject();int numeric=0;for(int i=0;i<financePages.length();i++)if(financePages.getJSONObject(i).optBoolean("numerical_values_observed"))numeric++;
            f.put("schema","AT-STA-FINANCIAL-CAPTURE-1.3-draft");f.put("engine_revision","R43");f.put("symbol",selected);f.put("market","EGX");f.put("captured_at",Instant.now().toString());f.put("status",numeric>0?"structured_partial":"no_financial_structures");f.put("authorization","NONE");f.put("pages",financePages);f.put("expected_pages",FINANCE.length);f.put("pages_with_any_numerical_values",numeric);f.put("limitations",new JSONArray().put("R43 registry-driven financial acquisition. Independent qualified checkpoints, bounded recovery, partial coverage; no unavailable input converted to zero or substituted across periods."));
            f.put("supplemental_financial",supplementPages);f.put("supplemental_expected_views",EXTRA_CATEGORIES.length);f.put("supplemental_scope","R43 unified quarterly acquisition; no contract admission");
            tradingPending.put("financial_capture",f);tradingPending.put("financial_capture_qualification","mobile_candidate_partial_unverified");progressBar.setIndeterminate(false);progressBar.setProgress(progressBar.getMax());accept(tradingPending);
        }catch(Exception ex){fail("Combined acquisition could not be saved. No verified output.");}
    }
    private void acquisitionTick(){
        if(!foreground||!active()||(!automatic&&!phase.equals("financial")))return;
        long now=mono();
        if(phase.equals("financial")){
            if(!financialActive())return;
            if(now>=financialRun.deadline()){probeEpoch++;captureBusy=false;applyFinancial(financialRun.tick(now));return;}
            if(captureBusy){scheduleAcquisition();return;}
            financialEvaluate(null,null);return;
        }
        if(now>=stageDeadline){captureBusy=false;probeEpoch++;manualFallback("One-year daily acquisition needs your attention.");return;}
        if(captureBusy){scheduleAcquisition();return;}
        final String url=provider.getUrl();final long g=generation,e=navEpoch,p=++probeEpoch;
        if(!chart(url)){scheduleAcquisition();return;}
        final boolean allowRange=now-tradingStart>=8000;
        final String expression="(function(){if(typeof window.__staManualSnapshot!=='function')return null;const s=window.__staManualSnapshot(),adequate=window.__staObservedYear(s);return {range:adequate?'observed_year':("+allowRange+"?window.__staOneYearRange():'waiting_initial_daily'),capture:s,adequate:adequate};})()";
        captureBusy=true;
        provider.evaluateJavascript(expression,value->{
            if(g!=generation||p!=probeEpoch||!active())return;
            captureBusy=false;
            if(e!=navEpoch||!url.equals(provider.getUrl())){scheduleAcquisition();return;}
            try{
                JSONObject packet=new JSONObject(value);
                if(automatic&&phase.equals("manual")){
                    String range=packet.optString("range");JSONObject x=packet.optJSONObject("capture");
                    if("ambiguous".equals(range)&&!packet.optBoolean("adequate")){manualFallback("One-year daily history not observed; date range control is ambiguous.");return;}
                    if("preset_attempted".equals(range)&&!rangeAttempted){rangeAttempted=true;rangeAttemptAt=android.os.SystemClock.elapsedRealtime();stable=0;lastSignature="";}
                    if(packet.optBoolean("adequate")&&x!=null&&"structured_partial".equals(x.optString("status"))){
                        String sig=x.getJSONArray("groups").toString();stable=sig.equals(lastSignature)?stable+1:0;lastSignature=sig;
                        if(stable>=3&&(!rangeAttempted||android.os.SystemClock.elapsedRealtime()-rangeAttemptAt>=8000)){x.put("range_control",rangeAttempted?"automatic_visible_preset_attempted":"observed_one_year_without_range_change");x.put("one_year_span_observed",true);startFinancial(x);return;}
                    }
                }
            }catch(Exception ignored){}
            scheduleAcquisition();
        });scheduleAcquisition();
    }
    private String date(long time){return Instant.ofEpochSecond(time).atZone(ZoneOffset.UTC).toLocalDate().toString();}
    private String price(double x){return String.format(Locale.US,"%.2f",x);}
    private void accept(JSONObject x)throws Exception{accept(x,false);}
    private void accept(JSONObject x,boolean restoring)throws Exception{
        JSONObject experiment=x.optJSONObject("acquisition_experiment");
        boolean r40=experiment!=null&&("R40".equals(experiment.optString("release"))||restoring&&"R39".equals(experiment.optString("release")))&&"1Y".equals(experiment.optString("target_range"));
        JSONObject manual=x.optJSONObject("manual_workflow");
        boolean prior=restoring&&(x.optBoolean("interval_change_verified")||manual!=null&&"R38".equals(manual.optString("release")));
        if((!r40&&!prior)||!x.optBoolean("fresh_response_detected")||!"1D".equals(x.optString("requested_interval"))||x.optInt("freshRequests")<=0||x.optInt("invalid")!=0){fail("Daily evidence flags are incomplete.");return;}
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
            x.put("requested_symbol","EGX:"+selected);x.put("requested_history_range","1Y");x.put("long_term_history_goal",HistoryPolicy.RANGE);x.put("history_coverage",HistoryPolicy.coverage(false));x.put("captured_at_utc",Instant.now().toString());x.put("source","TradingView provider WebView observed chart response");x.put("limitations","Structured partial: trading completeness, final-bar closure, execution qualification and financial completeness are not verified. Groups are not merged.");
        }else if(!("EGX:"+selected).equals(x.optString("requested_symbol"))){throw new java.io.IOException("Stored symbol mismatch");}
        exportJson=x.toString(2);phase="complete";generation++;acquisitionClock.removeCallbacks(acquisitionPoll);loadingPanel.setVisibility(View.GONE);providerFrame.setVisibility(View.GONE);manualControls.setVisibility(View.GONE);if(!providerDead){provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);}
        status.setText("Daily data captured · EGX:"+selected);detail.setText(total+" bars across "+groups.length()+" series · structured_partial\nObserved prices only; completeness and bar closure are not verified.");report.setText(out.toString());resultScroll.setVisibility(View.VISIBLE);export.setVisibility(View.VISIBLE);chooseExport.setVisibility(View.VISIBLE);back.setText("Back to stocks");CookieManager.getInstance().flush();
        openWorkspace.setVisibility(View.VISIBLE);
        if(!restoring){try{captureExport.saveLatest(ExportBytes.encode(exportJson));}catch(Exception ex){detail.append("\nLocal recovery copy could not be saved; export before leaving this screen.");}}
        if(android.os.Build.VERSION.SDK_INT<29){export.setText("Choose save location (JSON)");chooseExport.setVisibility(View.GONE);}
        JSONObject financial=x.optJSONObject("financial_capture");
        if(financial!=null){status.setText((financial.optInt("pages_with_any_numerical_values")<6?"Partial acquisition · EGX:":"Acquisition finished · EGX:")+selected);detail.append("\nFinancial pages with displayed values: "+financial.optInt("pages_with_any_numerical_values")+"/6 · "+financial.optString("status"));JSONArray fp=financial.optJSONArray("pages");if(fp!=null)for(int i=0;i<fp.length();i++){JSONObject p=fp.optJSONObject(i);if(p!=null)out.append(p.optString("category")).append(": ").append(p.optString("status")).append("\n");}report.setText(out.toString());}
        detail.append("\nTarget: 1 year daily · actual coverage shown below.\nCoverage: "+HistoryPolicy.displayCoverage(false)+"\nJSON ready: "+ExportBytes.encode(exportJson).length+" bytes.");
        if(!restoring){
            try{byte[] bytes=ExportBytes.encode(exportJson);activeHash=library.save(bytes);captureExport.saveLatest(bytes);rememberHome();homeStatus="finished";homeMessage="Capture saved with observed coverage limitations";showHome();openRoute(2);}catch(Exception e){homeStatus="attention";homeMessage="Capture saved only in memory; use verified JSON export before leaving.";work.bringToFront();detail.append("\nCapture catalog write failed: "+e.getClass().getSimpleName());}
        }
    }
    private void fail(String msg){openWorkspace.setVisibility(View.GONE);acquisitionClock.removeCallbacks(acquisitionPoll);loadingPanel.setVisibility(View.GONE);providerFrame.setVisibility(View.GONE);manualControls.setVisibility(View.GONE);phase="blocked";generation++;captureBusy=false;if(!providerDead){provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);}status.setText("Acquisition not verified");detail.setText(msg+"\n"+detail.getText());exportJson="";export.setVisibility(View.GONE);chooseExport.setVisibility(View.GONE);back.setText("Back to stocks");homeStatus="failed";homeMessage=msg;showHome();}
    private void returnHome(){acquisitionClock.removeCallbacks(acquisitionPoll);automatic=false;loadingPanel.setVisibility(View.GONE);providerFrame.setVisibility(View.GONE);manualControls.setVisibility(View.GONE);phase="idle";generation++;navEpoch++;captureBusy=false;if(!providerDead){provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);}CookieManager.getInstance().flush();homeStatus="cancelled";homeMessage="Acquisition cancelled; saved captures retained.";showHome();}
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
        super.onActivityResult(request,result,data);if(request==HOME_IMPORT){if(result==RESULT_OK&&data!=null&&data.getData()!=null)importCapture(data.getData());return;}if(request!=EXPORT)return;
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
    @Override protected void onResume(){super.onResume();foreground=true;workspaceOpen=false;scheduleAcquisition();if(!active())sendHome();}
    @Override protected void onPause(){foreground=false;acquisitionClock.removeCallbacks(acquisitionPoll);CookieManager.getInstance().flush();super.onPause();}
    @Override public void onBackPressed(){if(exportBusy)return;if(active()||work!=null&&work.getVisibility()==View.VISIBLE)returnHome();else super.onBackPressed();}
    @Override protected void onDestroy(){phase="idle";generation++;acquisitionClock.removeCallbacksAndMessages(null);if(provider!=null&&!providerDead)provider.destroy();if(home!=null)home.destroy();super.onDestroy();}
}
