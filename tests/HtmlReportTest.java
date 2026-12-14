package com.stockanalyser.privateapp;
import java.nio.charset.StandardCharsets;
public final class HtmlReportTest {
 public static void main(String[] args) {
   String hash="a".repeat(64);
   String html="<!doctype html><html><head><meta http-equiv=\"Content-Security-Policy\" content=\"script-src 'none'\"></head><body><section id=\"provenance\">"+hash+"<p>é العربية &amp;</p><a href=\"#provenance\">Evidence</a><svg><path d=\"M0 1\"/></svg></section></body></html>";
   if(!html.equals(new String(HtmlReport.validate(html,hash),StandardCharsets.UTF_8)))throw new AssertionError("bytes");
   for(String bad:new String[]{"<script>alert(1)</script>","<svg onload=\"x()\">","<iframe src=\"https://example.com\">","<a href=\"https://example.com\">","<img src=\"data:x\">","<svg><foreignObject>","<style>@import 'x';</style>","<p style=\"background:url(x)\">","<button>"}){
     try{HtmlReport.validate(html+bad,hash);throw new AssertionError("Active element admitted: "+bad);}catch(IllegalArgumentException expected){}
   }
   try{HtmlReport.validate(html,"b".repeat(64));throw new AssertionError("mismatched hash");}catch(IllegalArgumentException expected){}
   if(!HtmlReport.filename("EGX:ABUK","2026-12-13T19:29:32Z").equals("ABUK_Analysis_2026-12-13.html"))throw new AssertionError("filename");
   System.out.println("PASS: inert report validation, UTF-8, active content rejection, capture identity and filename");
 }
}
