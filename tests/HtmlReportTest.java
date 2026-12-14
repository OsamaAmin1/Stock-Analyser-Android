package com.stockanalyser.privateapp;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
public final class HtmlReportTest {
 public static void main(String[] args) {
   String json="{\"note\":\"</script> é العربية & < >\"}";
   String html=new String(HtmlReport.build("<script>/* STA_REPORT_BOOTSTRAP */</script>",json),StandardCharsets.UTF_8);
   String expected=Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
   if(!html.equals("<script>window.receiveWorkspace('"+expected+"');</script>"))throw new AssertionError("HTML bytes mismatch");
   if(!HtmlReport.filename("EGX:ABUK","2026-12-13T19:29:32Z").equals("ABUK_Analysis_2026-12-13.html"))throw new AssertionError("filename");
   if(!HtmlReport.filename("../unsafe/ABC",null).equals(".._unsafe_ABC_Analysis_capture.html"))throw new AssertionError("safe filename");
   for(String invalid:new String[]{"", "/* STA_REPORT_BOOTSTRAP *//* STA_REPORT_BOOTSTRAP */"}){try{HtmlReport.build(invalid,json);throw new AssertionError("bad template admitted");}catch(IllegalArgumentException expectedError){}}
   System.out.println("PASS: HTML export encoding, UTF-8, script safety, filename, and template guard");
 }
}
