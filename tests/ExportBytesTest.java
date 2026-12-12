package com.stockanalyser.privateapp;
import java.io.*;
import java.util.Arrays;
import java.nio.charset.StandardCharsets;
public final class ExportBytesTest{
    interface Work{void run()throws Exception;}
    static int n;
    static void check(boolean c)throws Exception{if(!c)throw new AssertionError("case "+(n+1));n++;}
    static void rejects(Work w)throws Exception{try{w.run();}catch(IOException good){n++;return;}throw new AssertionError("expected failure "+(n+1));}
    public static void main(String[] args)throws Exception{
        String json="{\"requested_symbol\":\"EGX:ABUK\",\"label\":\"Osama Amin™\",\"groups\":[{\"bars\":[{\"close\":68.79}]}]}";
        byte[] b=ExportBytes.encode(json);
        check(b.length>json.length());check(new String(b,StandardCharsets.UTF_8).equals(json));
        ExportBytes.verify(new ByteArrayInputStream(b),b);n++;
        check(Arrays.equals(ExportBytes.read(new ByteArrayInputStream(b)),b));
        rejects(()->ExportBytes.encode(""));rejects(()->ExportBytes.encode("   "));rejects(()->ExportBytes.encode(null));
        rejects(()->ExportBytes.verify(new ByteArrayInputStream(new byte[0]),b));
        rejects(()->ExportBytes.verify(new ByteArrayInputStream(Arrays.copyOf(b,b.length-1)),b));
        rejects(()->ExportBytes.verify(new ByteArrayInputStream(Arrays.copyOf(b,b.length+1)),b));
        byte[] corrupt=b.clone();corrupt[5]^=1;rejects(()->ExportBytes.verify(new ByteArrayInputStream(corrupt),b));
        rejects(()->ExportBytes.verify(null,b));rejects(()->ExportBytes.verify(new ByteArrayInputStream(b),null));
        rejects(()->ExportBytes.read(new ByteArrayInputStream(new byte[0])));
        byte[] multi=new byte[100001];for(int i=0;i<multi.length;i++)multi[i]=(byte)i;
        ExportBytes.verify(new ByteArrayInputStream(multi),multi);n++;check(Arrays.equals(ExportBytes.read(new ByteArrayInputStream(multi)),multi));
        InputStream bad=new InputStream(){public int read()throws IOException{throw new IOException("read failed");}};
        rejects(()->ExportBytes.verify(bad,b));
        System.out.println("Export byte integrity tests passed: "+n+"/"+n);
    }
}
