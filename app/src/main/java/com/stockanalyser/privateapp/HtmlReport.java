package com.stockanalyser.privateapp;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Final gate for a rendered, inert stock report. Never embeds application source or raw state. */
public final class HtmlReport {
    private HtmlReport() {}
    private static final Pattern ACTIVE=Pattern.compile("(?is)<\\s*(?:script|iframe|object|embed|form|input|button|select|textarea|link|base|img|audio|video|foreignObject|use|animate|set)\\b|\\son[a-z]+\\s*=|\\s(?:src|srcdoc|xlink:href)\\s*=|\\shref\\s*=\\s*['\"](?!#)|@import\\b|url\\s*\\(");
    public static byte[] validate(String html, String captureHash) {
        if(html==null || captureHash==null || !captureHash.matches("[a-fA-F0-9]{64}") || html.length()>12*1024*1024
           || !html.startsWith("<!doctype html>") || !html.contains("script-src 'none'") || !html.contains("id=\"provenance\"")
           || !html.contains(captureHash) || ACTIVE.matcher(html).find())
            throw new IllegalArgumentException("Invalid static report");
        return html.getBytes(StandardCharsets.UTF_8);
    }
    public static String filename(String symbol, String captured) {
        String ticker=symbol==null?"Stock":symbol.replaceFirst("^.*:","").replaceAll("[^A-Za-z0-9._-]","_");
        if(ticker.isEmpty())ticker="Stock";
        String date=captured!=null&&captured.matches("^[0-9]{4}-[0-9]{2}-[0-9]{2}.*$")?captured.substring(0,10):"capture";
        return ticker+"_Analysis_"+date+".html";
    }
}
