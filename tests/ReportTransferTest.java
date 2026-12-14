package com.stockanalyser.privateapp;
import java.util.*;
import java.nio.charset.StandardCharsets;
public final class ReportTransferTest{
 public static void main(String[] args){String h="a".repeat(64);byte[] sample=("<html>é العربية</html>".repeat(100000)).getBytes(StandardCharsets.UTF_8);ReportTransfer t=new ReportTransfer(h,sample.length);for(int i=0;i<sample.length;){int end=Math.min(i+ReportTransfer.CHUNK,sample.length);if(t.append(i,Base64.getEncoder().encodeToString(Arrays.copyOfRange(sample,i,end)))!=end)throw new AssertionError("offset");i=end;}if(!Arrays.equals(sample,t.finish())||!h.equals(t.capture()))throw new AssertionError("payload changed");
 for(Runnable r:new Runnable[]{()->new ReportTransfer(h,0),()->new ReportTransfer(h,ReportTransfer.MAX+1),()->new ReportTransfer("wrong",12),()->new ReportTransfer(h,1).finish(),()->new ReportTransfer(h,3).append(1,"YQ=="),()->new ReportTransfer(h,1).append(0,"YWJj"),()->new ReportTransfer(h,4).append(0,"not-base64"),()->new ReportTransfer(h,ReportTransfer.CHUNK+1).append(0,Base64.getEncoder().encodeToString(new byte[ReportTransfer.CHUNK+1]))}){try{r.run();throw new AssertionError("Invalid transfer admitted");}catch(IllegalArgumentException expected){}}
 System.out.println("PASS: exact 2+MB UTF-8 report chunk transfer; 8 invalid transfer cases rejected");}
}
