package com.stockanalyser.privateapp;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Pure byte integrity helper: the saved file must exactly match the immutable captured snapshot. */
final class ExportBytes {
    static final int MAX_BYTES=64*1024*1024;
    private ExportBytes(){}
    static byte[] encode(String value)throws IOException{
        if(value==null||value.trim().isEmpty())throw new IOException("Empty export");
        byte[] b=value.getBytes(StandardCharsets.UTF_8);require(b);return b;
    }
    static void require(byte[] b)throws IOException{
        if(b==null||b.length==0||b.length>MAX_BYTES)throw new IOException("Invalid export length");
    }
    static byte[] read(InputStream in)throws IOException{
        if(in==null)throw new IOException("No input stream");
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))!=-1){if(n==0)throw new IOException("Non-progressing stream");if(out.size()>MAX_BYTES-n)throw new IOException("Export too large");out.write(buf,0,n);}
        byte[] b=out.toByteArray();require(b);return b;
    }
    static void verify(InputStream in,byte[] expected)throws IOException{
        require(expected);if(in==null)throw new IOException("No read-back stream");
        byte[] buf=new byte[8192];int offset=0,n;
        while((n=in.read(buf))!=-1){
            if(n==0||n>expected.length-offset)throw new IOException("Read-back length mismatch");
            for(int i=0;i<n;i++)if(buf[i]!=expected[offset+i])throw new IOException("Read-back content mismatch");
            offset+=n;
        }
        if(offset!=expected.length)throw new IOException("Read-back truncated");
    }
}
