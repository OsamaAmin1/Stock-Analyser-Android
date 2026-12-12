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

/** R41: bounded additional financial views and auxiliary evidence; R40 trading collector unchanged. */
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
    private final android.os.Handler acquisitionClock=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable acquisitionPoll=this::acquisitionTick;
    private FrameLayout providerFrame; private LinearLayout loadingPanel; private ProgressBar progressBar; private TextView progressLabel; private boolean automatic,foreground; private long stageDeadline,probeEpoch; private int financeIndex,stable; private String financeScript="",lastSignature=""; private boolean rangeAttempted; private long rangeAttemptAt; private JSONObject tradingPending,financeBest,financeLast; private JSONArray financePages; private String financeProbeScript="",financeNavigation="not_started"; private int financePolls,financeErrors; private long tradingStart;
    private static final String[] FINANCE={"income-statement","balance-sheet","cash-flow","statistics-and-ratios","dividends","earnings","income-statement","balance-sheet","cash-flow","statistics-and-ratios","earnings"};
    private static final int PRIMARY_FINANCE=6,MAX_OBSERVATIONS=10;
    private String financeCoverageScript="",financeExtrasScript="";
    private JSONArray financeAdditional,financeObservations;
    private boolean financeStable;
    private final java.util.Set<String> financeObservedSignatures=new java.util.HashSet<>();
    private String financialPeriod(){return financeIndex<4?"Annual":financeIndex>=6&&financeIndex<=9?"Quarterly":"";}
    private String epsPeriod(){return financeIndex==10?"Annual":"Quarterly";}
    private String revenuePeriod(){return financeIndex==10?"Quarterly":"Annual";}
    private JSONArray financialDestination(){return financeIndex<PRIMARY_FINANCE?financePages:financeAdditional;}
    private JSONObject requestedView()throws Exception{
        JSONObject v=new JSONObject();v.put("category",FINANCE[financeIndex]);
        if("earnings".equals(FINANCE[financeIndex])){v.put("eps_period",epsPeriod());v.put("revenue_period",revenuePeriod());}
        else if("dividends".equals(FINANCE[financeIndex]))v.put("period","Annual");
        else v.put("period",financialPeriod());
        return v;
    }
    private boolean observerSupported;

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
        try{registry=new JSONObject(asset("registry.json"));script=asset("daily-observer.js");financeScript=asset("financial-mobile.js");financeProbeScript=asset("financial-probe-mobile.js");financeCoverageScript=asset("financial-coverage-mobile.js");financeExtrasScript=asset("financial-extras-mobile.js");}
        catch(Exception e){TextView err=new TextView(this);err.setText("Bundled acquisition assets unavailable");setContentView(err);return;}
        FrameLayout root=new FrameLayout(this);root.setFitsSystemWindows(true);setContentView(root);
        home=new WebView(this);configure(home,true);home.getSettings().setBlockNetworkLoads(true);root.addView(home,new FrameLayout.LayoutParams(-1,-1));
        home.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();if(r.isForMainFrame()&&"sta-action".equals(u.getScheme())&&"start".equals(u.getHost())){String s=u.getQueryParameter("symbol");if(s!=null&&registry.has(s))begin(s);}return true;}});
        work=new LinearLayout(this);work.setOrientation(LinearLayout.VERTICAL);work.setBackgroundColor(Color.rgb(244,247,250));root.addView(work,new FrameLayout.LayoutParams(-1,-1));
        TextView heading=text("Stock Analyser  ·  Osama Amin™",20);heading.setTextColor(Color.WHITE);heading.setBackgroundColor(Color.rgb(18,43,71));work.addView(heading);
        status=text("",19);work.addView(status);detail=text("",14);work.addView(detail);
        providerFrame=new FrameLayout(this);work.addView(providerFrame,new LinearLayout.LayoutParams(-1,0,1));
        provider=new WebView(this);configure(provider,false);providerFrame.addView(provider,new FrameLayout.LayoutParams(-1,-1));
        loadingPanel=new LinearLayout(this);loadingPanel.setOrientation(LinearLayout.VERTICAL);loadingPanel.setGravity(android.view.Gravity.CENTER);loadingPanel.setPadding(32,24,32,24);loadingPanel.setBackgroundColor(Color.rgb(244,247,250));providerFrame.addView(loadingPanel,new FrameLayout.LayoutParams(-1,-1));
        progressLabel=text("Acquiring company data",18);loadingPanel.addView(progressLabel,new LinearLayout.LayoutParams(-1,-2));
        progressBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progressBar.setMax(FINANCE.length+1);loadingPanel.addView(progressBar,new LinearLayout.LayoutParams(-1,-2));
        loadingPanel.setVisibility(View.GONE);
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
            @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){if(r.isForMainFrame()&&active()){if(phase.equals("financial"))stopFinancial("connection_error");else manualFallback("Provider connection failed. Tap Chart to retry.");}}
            @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse e){if(active()&&r.isForMainFrame()){if(phase.equals("financial"))stopFinancial("http_"+e.getStatusCode());else manualFallback("Provider returned HTTP "+e.getStatusCode()+". Follow its instructions.");}}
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
        progressBar.setIndeterminate(true);progressBar.setProgress(step);progressLabel.setText(message+"  ("+step+"/"+(FINANCE.length+1)+")");manualControls.setVisibility(View.GONE);
    }
    private void scheduleAcquisition(){acquisitionClock.removeCallbacks(acquisitionPoll);if(foreground&&active()&&(automatic||phase.equals("financial")))acquisitionClock.postDelayed(acquisitionPoll,1500);}
    private void manualFallback(String message){
        if(!phase.equals("manual"))return;
        automatic=false;captureBusy=false;acquisitionClock.removeCallbacks(acquisitionPoll);loadingPanel.setVisibility(View.GONE);manualControls.setVisibility(View.VISIBLE);manualCapture.setEnabled(true);
        detail.setText(message+" Select 1 year in 1 day intervals, then Capture. Login only if requested by the provider.");
    }
    private String financialUrl(){
        if(financeIndex<0||financeIndex>=FINANCE.length)return "";
        String cat=FINANCE[financeIndex];return "https://www.tradingview.com/symbols/EGX-"+selected+"/financials-"+cat+"/"+("earnings".equals(cat)?(financeIndex==10?"?earnings-period=FY&revenues-period=FQ":"?earnings-period=FQ&revenues-period=FY"):"");
    }
    private void startFinancial(JSONObject trading){
        tradingPending=trading;automatic=false;captureBusy=false;phase="financial";financeIndex=0;financePages=new JSONArray();financeAdditional=new JSONArray();detail.setText("");nextFinancial();
    }
    private void nextFinancial(){
        if(!phase.equals("financial"))return;
        if(financeIndex>=FINANCE.length){finishAcquisition();return;}
        financeBest=null;financeLast=null;financeStable=false;financeObservations=new JSONArray();financeObservedSignatures.clear();financeNavigation="navigation_requested";financePolls=0;financeErrors=0;stable=0;lastSignature="";captureBusy=false;
        stageDeadline=android.os.SystemClock.elapsedRealtime()+70000;showProgress(financeIndex+1,"Loading "+FINANCE[financeIndex]+" "+financialPeriod());
        provider.loadUrl(financialUrl());scheduleAcquisition();
    }
    private void recordFinancial(String reason){
        if(!phase.equals("financial"))return;
        try{
            JSONObject page=new JSONObject();page.put("category",FINANCE[financeIndex]);page.put("requested_view",requestedView());page.put("source_url",financialUrl());page.put("captured_at",Instant.now().toString());
            JSONObject diagnostic=new JSONObject();diagnostic.put("navigation",financeNavigation);diagnostic.put("actual_path",FinancialPagePolicy.path(provider.getUrl()));diagnostic.put("polls",financePolls);diagnostic.put("evaluation_errors",financeErrors);diagnostic.put("stable_matches",stable);diagnostic.put("exit_reason",reason);
            if(financeLast!=null){diagnostic.put("last_probe_status",financeLast.optString("parser_status"));diagnostic.put("document_ready_state",financeLast.optString("document_ready_state"));diagnostic.put("counters",financeLast.optJSONObject("counters"));}
            page.put("diagnostics",diagnostic);
            JSONObject evidence=financeBest!=null?financeBest:financeLast;
            if(evidence!=null)page.put("probe",evidence);
            boolean numerical=financeBest!=null&&financeBest.optBoolean("numerical_values_observed");
            page.put("numerical_values_observed",numerical);
            boolean noData=evidence!=null&&evidence.optJSONObject("provider_no_data")!=null&&financeStable;
            page.put("period_verified",evidence!=null&&evidence.optBoolean("period_verified"));
            page.put("status",noData?"explicit_provider_no_data":numerical?(financeStable?"direct_css_statement_observed":"unstable_displayed_cells"):reason);
            page.put("observations",financeObservations);page.put("coverage","partial_unverified");financialDestination().put(page);
        }catch(Exception ignored){}
    }
    private void stopFinancial(String reason){
        if(!phase.equals("financial"))return;recordFinancial(reason);skipRemainingFinancial("not_attempted_after_"+reason);finishAcquisition();
    }
    private void skipRemainingFinancial(String reason){
        for(int i=financeIndex+1;i<FINANCE.length;i++){
            try{JSONObject page=new JSONObject();page.put("category",FINANCE[i]);page.put("status",reason);page.put("numerical_values_observed",false);(i<PRIMARY_FINANCE?financePages:financeAdditional).put(page);}catch(Exception ignored){}
        }
        financeIndex=FINANCE.length;
    }
    private void completeFinancialPage(String reason){
        recordFinancial(reason);
        // Qualify the first mobile statement before using the same adapter for the remaining pages.
        if(financeIndex==0&&(financeBest==null||!financeStable||!financeBest.optBoolean("numerical_values_observed"))){skipRemainingFinancial("not_attempted_income_statement_gate");finishAcquisition();return;}
        financeIndex++;nextFinancial();
    }
    private void finishAcquisition(){
        acquisitionClock.removeCallbacks(acquisitionPoll);automatic=false;
        try{
            JSONObject f=new JSONObject();int numeric=0;for(int i=0;i<financePages.length();i++)if(financePages.getJSONObject(i).optBoolean("numerical_values_observed"))numeric++;
            f.put("schema","AT-STA-FINANCIAL-CAPTURE-1.4-draft");f.put("symbol",selected);f.put("market","EGX");f.put("captured_at",Instant.now().toString());f.put("status",numeric>0?"structured_partial":"no_financial_structures");f.put("authorization","NONE");f.put("pages",financePages);f.put("expected_pages",PRIMARY_FINANCE);f.put("additional_period_views",financeAdditional);f.put("expected_additional_views",FINANCE.length-PRIMARY_FINANCE);f.put("release","R41");f.put("pages_with_any_numerical_values",numeric);f.put("limitations",new JSONArray().put("R41 bounded financial coverage candidate. Separate observed period views and traversal snapshots, no merge or completeness claim. Auxiliary evidence and explicit no-data states require device qualification. First income statement must yield stable displayed cells. Missing and locked values remain unavailable."));
            tradingPending.put("acquisition_release","R41");tradingPending.put("financial_capture",f);tradingPending.put("financial_capture_qualification","mobile_candidate_partial_unverified");progressBar.setIndeterminate(false);progressBar.setProgress(FINANCE.length+1);accept(tradingPending);
        }catch(Exception ex){fail("Combined acquisition could not be saved. No verified output.");}
    }
    private void acquisitionTick(){
        if(!foreground||!active()||(!automatic&&!phase.equals("financial")))return;
        long now=android.os.SystemClock.elapsedRealtime();
        if(now>=stageDeadline){
            captureBusy=false;probeEpoch++;
            if(phase.equals("manual")){manualFallback("One-year daily acquisition needs your attention.");return;}
            String reason=financeLast==null?(financePolls==0?"destination_or_document_unverified":"evaluation_unverified"):financeLast.optString("parser_status","page_timeout_unverified");
            completeFinancialPage(reason);return;
        }
        if(captureBusy){scheduleAcquisition();return;}
        final String url=provider.getUrl();final long g=generation,e=navEpoch,p=++probeEpoch;
        if(phase.equals("manual")&&!chart(url)){scheduleAcquisition();return;}
        if(phase.equals("financial")&&!FinancialPagePolicy.matches(url,financialUrl())){financeNavigation="waiting_matching_destination";scheduleAcquisition();return;}
        final boolean finance=phase.equals("financial");final int index=financeIndex;
        final String expression;
        if(finance){
            financePolls++;
            expression="(function(){try{return ("+financeCoverageScript+")({category:"+JSONObject.quote(FINANCE[index])+",expected_path:"+JSONObject.quote(FinancialPagePolicy.path(financialUrl()))+",symbol:"+JSONObject.quote(selected)+",period:"+JSONObject.quote(financialPeriod())+",eps_period:"+JSONObject.quote(epsPeriod())+",revenue_period:"+JSONObject.quote(revenuePeriod())+",token:"+JSONObject.quote(g+":"+index)+",allow_actions:"+(stable>=2)+",traverse:"+(stable>=2)+"},("+financeProbeScript+"),("+financeScript+"),("+financeExtrasScript+"));}catch(e){return {parser_status:'probe_error',parser_error:String(e.name||'Error'),numerical_values_observed:false};}})()";
        }else{
            final boolean allowRange=now-tradingStart>=8000;
            expression="(function(){if(typeof window.__staManualSnapshot!=='function')return null;const s=window.__staManualSnapshot(),adequate=window.__staObservedYear(s);return {range:adequate?'observed_year':("+allowRange+"?window.__staOneYearRange():'waiting_initial_daily'),capture:s,adequate:adequate};})()";
        }
        captureBusy=true;
        provider.evaluateJavascript(expression,value->{
            if(g!=generation||p!=probeEpoch||!active())return;
            captureBusy=false;
            if(e!=navEpoch||(finance?!FinancialPagePolicy.matches(provider.getUrl(),financialUrl()):!url.equals(provider.getUrl()))){scheduleAcquisition();return;}
            try{
                JSONObject packet=new JSONObject(value);
                if(finance&&phase.equals("financial")&&financeIndex==index){
                    financeLast=packet;
                    if("probe_error".equals(packet.optString("parser_status"))||"parser_error".equals(packet.optString("parser_status")))financeErrors++;
                    boolean displayed=packet.optBoolean("numerical_values_observed")&&packet.optJSONArray("direct_tables")!=null;
                    boolean noData=packet.optJSONObject("provider_no_data")!=null;
                    boolean observable=displayed||noData||("no_displayed_cells".equals(packet.optString("parser_status"))&&packet.optJSONObject("period_evidence")!=null&&packet.optJSONArray("direct_tables")!=null&&packet.optJSONArray("direct_tables").length()>0);
                    if(observable){
                        String sig=packet.optJSONArray("direct_tables")+"|"+packet.optJSONObject("period_evidence")+"|"+packet.optJSONObject("provider_no_data");
                        String observationSig=sig+"|"+packet.optJSONObject("financial_extras");
                        stable=sig.equals(lastSignature)?stable+1:0;lastSignature=sig;
                        if((displayed||noData)&&(financeBest==null||(!financeStable&&packet.optBoolean("period_verified")&&!financeBest.optBoolean("period_verified")))){financeBest=packet;financeStable=false;}
                        if(stable>=2){
                            if((displayed||noData)&&(financeBest==null||!financeStable||packet.optBoolean("period_verified")&&!financeBest.optBoolean("period_verified"))){financeBest=packet;financeStable=true;}
                            if(financeObservations.length()<MAX_OBSERVATIONS&&financeObservedSignatures.add(observationSig)){
                                JSONObject o=new JSONObject();o.put("observed_at",Instant.now().toString());o.put("direct_tables",packet.optJSONArray("direct_tables"));o.put("period_evidence",packet.optJSONObject("period_evidence"));o.put("financial_extras",packet.optJSONObject("financial_extras"));o.put("provider_no_data",packet.optJSONObject("provider_no_data"));o.put("traversal",packet.optJSONObject("traversal"));financeObservations.put(o);
                            }
                        }
                        JSONObject traversal=packet.optJSONObject("traversal");String action=traversal==null?"observe":traversal.optString("status");
                        if(action.endsWith("_requested")){stable=0;lastSignature="";}
                        else if(stable>=2&&(noData||!"observe".equals(action))){completeFinancialPage(noData?"explicit_provider_no_data":"stable_observed_"+action);return;}
                    }else{stable=0;lastSignature="";}
                }else if(automatic&&phase.equals("manual")){
                    String range=packet.optString("range");JSONObject x=packet.optJSONObject("capture");
                    if("ambiguous".equals(range)&&!packet.optBoolean("adequate")){manualFallback("One-year daily history not observed; date range control is ambiguous.");return;}
                    if("preset_attempted".equals(range)&&!rangeAttempted){rangeAttempted=true;rangeAttemptAt=android.os.SystemClock.elapsedRealtime();stable=0;lastSignature="";}
                    if(packet.optBoolean("adequate")&&x!=null&&"structured_partial".equals(x.optString("status"))){
                        String sig=x.getJSONArray("groups").toString();stable=sig.equals(lastSignature)?stable+1:0;lastSignature=sig;
                        if(stable>=3&&(!rangeAttempted||android.os.SystemClock.elapsedRealtime()-rangeAttemptAt>=8000)){x.put("range_control",rangeAttempted?"automatic_visible_preset_attempted":"observed_one_year_without_range_change");x.put("one_year_span_observed",true);startFinancial(x);return;}
                    }
                }
            }catch(Exception ignored){if(finance)financeErrors++;}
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
        exportJson=x.toString(2);phase="complete";generation++;acquisitionClock.removeCallbacks(acquisitionPoll);loadingPanel.setVisibility(View.GONE);providerFrame.setVisibility(View.GONE);manualControls.setVisibility(View.GONE);provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);
        status.setText("Daily data captured · EGX:"+selected);detail.setText(total+" bars across "+groups.length()+" series · structured_partial\nObserved prices only; completeness and bar closure are not verified.");report.setText(out.toString());resultScroll.setVisibility(View.VISIBLE);export.setVisibility(View.VISIBLE);chooseExport.setVisibility(View.VISIBLE);back.setText("Back to stocks");CookieManager.getInstance().flush();
        if(!restoring){try{captureExport.saveLatest(ExportBytes.encode(exportJson));}catch(Exception ex){detail.append("\nLocal recovery copy could not be saved; export before leaving this screen.");}}
        if(android.os.Build.VERSION.SDK_INT<29){export.setText("Choose save location (JSON)");chooseExport.setVisibility(View.GONE);}
        JSONObject financial=x.optJSONObject("financial_capture");
        if(financial!=null){status.setText((financial.optInt("pages_with_any_numerical_values")<6?"Partial acquisition · EGX:":"Acquisition finished · EGX:")+selected);detail.append("\nFinancial pages with displayed values: "+financial.optInt("pages_with_any_numerical_values")+"/6 · "+financial.optString("status"));JSONArray additional=financial.optJSONArray("additional_period_views");if(additional!=null)detail.append("\nAdditional period observations: "+additional.length()+"/5 · coverage unverified");JSONArray fp=financial.optJSONArray("pages");if(fp!=null)for(int i=0;i<fp.length();i++){JSONObject p=fp.optJSONObject(i);if(p!=null)out.append(p.optString("category")).append(": ").append(p.optString("status")).append("\n");}report.setText(out.toString());}
        detail.append("\nTarget: 1 year daily · actual coverage shown below.\nCoverage: "+HistoryPolicy.displayCoverage(false)+"\nJSON ready: "+ExportBytes.encode(exportJson).length+" bytes.");
    }
    private void fail(String msg){acquisitionClock.removeCallbacks(acquisitionPoll);loadingPanel.setVisibility(View.GONE);providerFrame.setVisibility(View.GONE);manualControls.setVisibility(View.GONE);phase="blocked";generation++;captureBusy=false;provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);status.setText("Acquisition not verified");detail.setText(msg+"\n"+detail.getText());exportJson="";export.setVisibility(View.GONE);chooseExport.setVisibility(View.GONE);back.setText("Back to stocks");}
    private void returnHome(){acquisitionClock.removeCallbacks(acquisitionPoll);automatic=false;loadingPanel.setVisibility(View.GONE);providerFrame.setVisibility(View.GONE);manualControls.setVisibility(View.GONE);phase="idle";generation++;navEpoch++;captureBusy=false;provider.stopLoading();provider.loadUrl("about:blank");provider.setVisibility(View.GONE);CookieManager.getInstance().flush();work.setVisibility(View.GONE);home.setVisibility(View.VISIBLE);}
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
    @Override protected void onResume(){super.onResume();foreground=true;scheduleAcquisition();}
    @Override protected void onPause(){foreground=false;acquisitionClock.removeCallbacks(acquisitionPoll);CookieManager.getInstance().flush();super.onPause();}
    @Override public void onBackPressed(){if(exportBusy)return;if(work!=null&&work.getVisibility()==View.VISIBLE)returnHome();else super.onBackPressed();}
    @Override protected void onDestroy(){phase="idle";generation++;acquisitionClock.removeCallbacksAndMessages(null);if(provider!=null)provider.destroy();if(home!=null)home.destroy();super.onDestroy();}
}
