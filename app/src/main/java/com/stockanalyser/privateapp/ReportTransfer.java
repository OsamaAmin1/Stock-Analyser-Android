package com.stockanalyser.privateapp;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
/** Bounded, ordered chunks avoid returning a multi-megabyte Javascript result through Binder. */
final class ReportTransfer {
    static final int MAX=12*1024*1024, CHUNK=32768;
    private final String capture;
    private final ByteArrayOutputStream out;
    private final int length;
    private int offset;
    ReportTransfer(String capture,int length){if(capture==null||!capture.matches("[a-f0-9]{64}")||length<=0||length>MAX)throw new IllegalArgumentException("Invalid report transfer");this.capture=capture;this.length=length;out=new ByteArrayOutputStream(Math.min(length,65536));}
    synchronized int append(int start,String base64){if(start!=offset||base64==null||base64.length()>((CHUNK+2)/3)*4)throw new IllegalArgumentException("Invalid report chunk");byte[] b=Base64.getDecoder().decode(base64);if(b.length==0||b.length>CHUNK||offset+b.length>length)throw new IllegalArgumentException("Invalid report length");out.write(b,0,b.length);offset+=b.length;return offset;}
    synchronized byte[] finish(){if(offset!=length)throw new IllegalArgumentException("Incomplete report transfer");return out.toByteArray();}
    String capture(){return capture;}
}
