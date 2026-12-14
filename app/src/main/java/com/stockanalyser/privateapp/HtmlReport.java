package com.stockanalyser.privateapp;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Standalone offline report, using only the validated workspace snapshot. */
public final class HtmlReport {
    private static final String MARKER="/* STA_REPORT_BOOTSTRAP */";
    private HtmlReport() {}
    public static byte[] build(String template, String json) {
        if (template==null || json==null || template.indexOf(MARKER)<0 || template.indexOf(MARKER)!=template.lastIndexOf(MARKER))
            throw new IllegalArgumentException("Invalid report template");
        String encoded=Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        return template.replace(MARKER,"window.receiveWorkspace('"+encoded+"');").getBytes(StandardCharsets.UTF_8);
    }
    public static String filename(String symbol, String captured) {
        String ticker=symbol==null?"Stock":symbol.replaceFirst("^.*:","").replaceAll("[^A-Za-z0-9._-]","_");
        if(ticker.isEmpty())ticker="Stock";
        String date=captured!=null&&captured.matches("^[0-9]{4}-[0-9]{2}-[0-9]{2}.*$")?captured.substring(0,10):"capture";
        return ticker+"_Analysis_"+date+".html";
    }
}
