package com.stockanalyser.privateapp;
import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.security.MessageDigest;
/** Old-Android SAF fallback uses persisted exact validated bytes, not Activity memory. */
final class PendingHtml {
    private final AtomicFile file;
    PendingHtml(Context context,String hash)throws IOException{if(!hash.matches("[a-f0-9]{64}"))throw new IOException("Invalid capture key");file=new AtomicFile(new File(context.getFilesDir(),"report-pending-"+hash+".html"));}
    byte[] read()throws IOException{try(InputStream in=file.openRead()){return ExportBytes.read(in);}}
    void save(byte[] b)throws IOException{ExportBytes.require(b);FileOutputStream out=file.startWrite();try{out.write(b);out.flush();file.finishWrite(out);}catch(Exception e){file.failWrite(out);throw new IOException("Could not store report",e);}if(!MessageDigest.isEqual(b,read()))throw new IOException("Pending report mismatch");}
    void clear(){file.delete();}
}
