package com.stockanalyser.privateapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.net.http.SslError;
import android.webkit.*;
import android.widget.*;
import android.view.ViewGroup;
import android.text.InputType;

/** Native shell for the private, TLS-protected Stock Analyser host. No brokerage access,
 * no JavaScript bridge, no untrusted cross-origin navigation, no certificate bypass. */
public final class MainActivity extends Activity {
    private WebView web;
    private String origin = "";
    private LinearLayout layout;
    private TextView status;
    private final String STORE = "host_settings";
    private static String normalizeOrigin(String value) { return OriginPolicy.normalize(value); }
    private boolean allowed(String value) { return OriginPolicy.allows(origin, value); }
    private boolean pageFailed;
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        layout=new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); layout.setBackgroundColor(Color.WHITE);
        layout.setFitsSystemWindows(true);setContentView(layout);
        LinearLayout bar=new LinearLayout(this);bar.setOrientation(LinearLayout.HORIZONTAL);bar.setPadding(8,6,8,6);bar.setBackgroundColor(Color.rgb(23,63,100));
        Button home=new Button(this);home.setText("Home");Button host=new Button(this);host.setText("Host");Button refresh=new Button(this);refresh.setText("Reload");bar.addView(home);bar.addView(refresh);bar.addView(host);layout.addView(bar);
        status=new TextView(this);status.setPadding(12,8,12,8);status.setText("Connect to your private host");layout.addView(status);
        web=new WebView(this);layout.addView(web,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));
        WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setJavaScriptCanOpenWindowsAutomatically(false);settings.setSupportMultipleWindows(false);settings.setCacheMode(WebSettings.LOAD_NO_CACHE);settings.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){return !allowed(req.getUrl().toString());}
            @Override public void onPageStarted(WebView view,String url,android.graphics.Bitmap icon){pageFailed=false;status.setText("Loading private host…");}
            @Override public void onPageFinished(WebView view,String url){if(!pageFailed && allowed(url))status.setText("Private research · "+origin);}
            @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();pageFailed=true;status.setText("TLS certificate not trusted. Configure the host certificate; do not bypass the error.");}
            @Override public void onReceivedError(WebView view,WebResourceRequest req,WebResourceError e){if(req.isForMainFrame()){pageFailed=true;status.setText("Host unavailable. Check the private connection and retry.");}}
        });
        web.setDownloadListener((url,userAgent,contentDisposition,mimetype,length)->{
            if(!allowed(url))return;
            new AlertDialog.Builder(this).setTitle("Analysis archive").setMessage("For a downloadable research archive, open the same HTTPS host in your mobile browser, connect and use its export link. Reports remain available in this app.").setPositiveButton("OK",null).show();
        });
        home.setOnClickListener(v->{if(!origin.isEmpty())web.loadUrl(origin+"/");else chooseHost();});refresh.setOnClickListener(v->{if(!origin.isEmpty())web.reload();else chooseHost();});host.setOnClickListener(v->chooseHost());
        String savedOrigin=normalizeOrigin(getSharedPreferences(STORE,MODE_PRIVATE).getString("origin",""));if(savedOrigin!=null){origin=savedOrigin;web.loadUrl(origin+"/");}else chooseHost();
    }
    private void chooseHost(){
        EditText input=new EditText(this);input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);input.setSingleLine(true);input.setHint("https://your-host:9443");input.setText(origin);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Private analysis host").setMessage("Use a trusted HTTPS origin. The host must run the Windows acquisition and analysis services.").setView(input).setPositiveButton("Connect",null).setNegativeButton("Cancel",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String parsed=normalizeOrigin(input.getText().toString());if(parsed==null){input.setError("Enter a valid HTTPS origin only");return;}boolean changed=!origin.equals(parsed);origin=parsed;getSharedPreferences(STORE,MODE_PRIVATE).edit().putString("origin",origin).apply();if(changed){web.stopLoading();web.clearHistory();web.clearCache(true);final String requested=origin;CookieManager.getInstance().removeAllCookies(ok->{CookieManager.getInstance().flush();if(web!=null && !isDestroyed() && requested.equals(origin))web.loadUrl(requested+"/");});}else web.loadUrl(origin+"/");dialog.dismiss();}));dialog.show();
    }
    @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override public void onDestroy(){if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();}
}
