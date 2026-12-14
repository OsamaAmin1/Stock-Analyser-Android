package com.stockanalyser.privateapp;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class WorkspaceSessionTest {
    private static int count;
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);count++;}
    interface Checked {void run()throws Exception;}
    static void rejects(Checked a,String message)throws Exception{try{a.run();}catch(IOException|IllegalArgumentException e){count++;return;}throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("sta-session-test");
        try{
            String h="a".repeat(64),other="b".repeat(64);
            byte[] assessment="validated result fixture".getBytes(StandardCharsets.UTF_8);
            byte[] html=HtmlReport.validate("<!doctype html><html><meta content=\"script-src 'none'\"><main id=\"provenance\">"+h+"<svg><path d=\"M0 0L1 1\"/></svg>"+"x".repeat(2*1024*1024)+"</main></html>",h);
            WorkspaceSession first=new WorkspaceSession(root.toFile(),h,null);
            first.saveAssessment(assessment);first.savePending(html);
            String token=first.token();
            WorkspaceSession recreated=new WorkspaceSession(root.toFile(),h,token);
            check(Arrays.equals(assessment,recreated.readAssessment()),"assessment survived recreation");
            check(Arrays.equals(html,recreated.readPending()),"exact pending report survived recreation");
            check(Arrays.equals(html,HtmlReport.validate(new String(recreated.readPending(),StandardCharsets.UTF_8),h)),"script-free gate preserved");
            WorkspaceSession different=new WorkspaceSession(root.toFile(),other,token);
            rejects(different::readAssessment,"cross-capture assessment accepted");
            rejects(different::readPending,"cross-capture pending accepted");
            WorkspaceSession newWindow=new WorkspaceSession(root.toFile(),h,null);
            rejects(newWindow::readPending,"cross-window pending accepted");
            check(Arrays.equals(assessment,newWindow.readAssessment()),"same-capture cache can reopen without rerun");
            byte[] alternate=html.clone();alternate[alternate.length-15]='Y';recreated.savePending(alternate);
            check(Arrays.equals(alternate,first.readPending()),"atomic replacement");
            Path file=root.resolve("workspace-session/export-"+h+"-"+token+".bin");
            byte[] bytes=Files.readAllBytes(file);bytes[bytes.length-1]^=1;Files.write(file,bytes);
            rejects(recreated::readPending,"corrupt pending accepted");
            recreated.savePending(html);recreated.clearPending();rejects(first::readPending,"cancelled/saved report still pending");
            check(Arrays.equals(assessment,first.readAssessment()),"pending cleanup must not delete analysis");
            rejects(()->first.savePending(new byte[0]),"empty snapshot accepted");
            rejects(()->new WorkspaceSession(root.toFile(),h,"../bad"),"unsafe token accepted");
            System.out.println("PASS "+count+" workspace session assertions");
        }finally{try(var paths=Files.walk(root)){for(Path path:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}}
    }
}
