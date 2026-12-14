package com.stockanalyser.privateapp;
import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
/** Local cache keyed by capture hash and exact engine digest, never a different company's result. */
final class AssessmentCache {
    private final AtomicFile file;
    AssessmentCache(Context context,String capture,String engine)throws IOException{
        if(!capture.matches("[a-f0-9]{64}")||!engine.matches("[a-f0-9]{64}"))throw new IOException("Invalid analysis identity");
        File dir=new File(context.getFilesDir(),"assessment-r51");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Assessment directory unavailable");
        file=new AtomicFile(new File(dir,capture+"-"+engine+".json"));
    }
    byte[] load()throws IOException{try(InputStream in=file.openRead()){return ExportBytes.read(in);}}
    void save(byte[] b)throws IOException{ExportBytes.require(b);FileOutputStream out=file.startWrite();try{out.write(b);out.flush();file.finishWrite(out);}catch(Exception ex){file.failWrite(out);throw new IOException("Assessment store unavailable",ex);}if(!MessageDigest.isEqual(load(),b))throw new IOException("Assessment verification failed");}
    void clear(){file.delete();}
}
