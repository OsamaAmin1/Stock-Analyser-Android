package com.stockanalyser.privateapp;
import android.annotation.TargetApi;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.AtomicFile;
import java.io.*;
import java.time.Instant;

/** Private atomic snapshots plus verified document/Downloads export. No capture or session logic. */
final class CaptureExport {
    private final ContentResolver resolver;
    private final AtomicFile latest,pending;
    CaptureExport(Context ctx){
        resolver=ctx.getApplicationContext().getContentResolver();
        latest=new AtomicFile(new File(ctx.getFilesDir(),"latest_capture.json"));
        pending=new AtomicFile(new File(ctx.getFilesDir(),"pending_export.json"));
    }
    static String filename(String symbol)throws IOException{
        if(symbol==null||!symbol.matches("[A-Z0-9]{1,16}"))throw new IOException("Invalid symbol");
        return symbol+"_1D_"+Instant.now().toString().replaceAll("[:.]","-")+".json";
    }
    private static void save(AtomicFile file,byte[] bytes)throws IOException{
        ExportBytes.require(bytes);FileOutputStream stream=file.startWrite();
        try{stream.write(bytes);stream.flush();file.finishWrite(stream);}
        catch(Exception ex){file.failWrite(stream);throw new IOException("Private snapshot write failed",ex);}
        try(InputStream read=file.openRead()){ExportBytes.verify(read,bytes);}
    }
    private static byte[] load(AtomicFile file)throws IOException{
        try(InputStream read=file.openRead()){return ExportBytes.read(read);}
    }
    void saveLatest(byte[] bytes)throws IOException{save(latest,bytes);}
    byte[] readLatest()throws IOException{return load(latest);}
    void savePending(byte[] bytes)throws IOException{save(pending,bytes);}
    byte[] readPending()throws IOException{return load(pending);}
    void clearPending(){pending.delete();}
    void writeAndVerify(Uri uri,byte[] bytes)throws IOException{
        ExportBytes.require(bytes);
        if(uri==null||!"content".equals(uri.getScheme()))throw new IOException("Unsupported destination");
        try(OutputStream out=resolver.openOutputStream(uri,"wt")){
            if(out==null)throw new IOException("No output stream");
            out.write(bytes);out.flush();
        }
        // Close the write stream before verifying, so deferred provider writes are included.
        try(InputStream in=resolver.openInputStream(uri)){ExportBytes.verify(in,bytes);}
    }
    @TargetApi(29)
    String saveDownloads(byte[] bytes,String name)throws IOException{return saveDownloads(bytes,name,"application/json");}
    @TargetApi(29)
    String saveHtmlDownloads(byte[] bytes,String name)throws IOException{return saveDownloads(bytes,name,"text/html");}
    @TargetApi(29)
    private String saveDownloads(byte[] bytes,String name,String mime)throws IOException{
        if(Build.VERSION.SDK_INT<29)throw new IOException("Downloads collection unavailable");
        ExportBytes.require(bytes);
        ContentValues values=new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME,name);
        values.put(MediaStore.Downloads.MIME_TYPE,mime);
        values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/StockAnalyser");
        values.put(MediaStore.Downloads.IS_PENDING,1);
        Uri uri=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
        if(uri==null)throw new IOException("Could not create download");
        boolean committed=false;
        try{
            writeAndVerify(uri,bytes);
            String actual=name;
            try(android.database.Cursor cursor=resolver.query(uri,new String[]{MediaStore.Downloads.DISPLAY_NAME},null,null,null)){
                if(cursor!=null&&cursor.moveToFirst()&&cursor.getString(0)!=null)actual=cursor.getString(0);
            }
            ContentValues publish=new ContentValues();publish.put(MediaStore.Downloads.IS_PENDING,0);
            if(resolver.update(uri,publish,null,null)!=1)throw new IOException("Could not publish verified download");
            committed=true;return actual;
        }finally{if(!committed){try{resolver.delete(uri,null,null);}catch(Exception ignored){}}}
    }
}
