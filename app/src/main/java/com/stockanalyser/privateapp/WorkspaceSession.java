package com.stockanalyser.privateapp;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.UUID;

/** Private, atomic, integrity-checked snapshots; no analytics or provider access. */
final class WorkspaceSession {
    private final File directory;
    private final String captureHash, token;
    WorkspaceSession(File files, String hash, String savedToken) {
        if(hash==null||!hash.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid capture identity");
        captureHash=hash;
        token=savedToken==null?UUID.randomUUID().toString():UUID.fromString(savedToken).toString();
        directory=new File(files,"workspace-session");
    }
    String token(){return token;}
    private File assessment(){return new File(directory,"assessment.bin");}
    private File pending(){return new File(directory,"export-"+captureHash+"-"+token+".bin");}
    private static byte[] digest(byte[] bytes)throws IOException{
        try{return MessageDigest.getInstance("SHA-256").digest(bytes);}catch(Exception e){throw new IOException(e);}
    }
    private static byte[] identity(String hash)throws IOException{return hash.getBytes(java.nio.charset.StandardCharsets.US_ASCII);}
    private void save(File target,byte[] bytes)throws IOException{
        ExportBytes.require(bytes);
        if(!directory.isDirectory()&&!directory.mkdirs()&&!directory.isDirectory())throw new IOException("Session storage unavailable");
        File temp=File.createTempFile("snapshot-",".tmp",directory);
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(identity(captureHash));out.write(digest(bytes));out.write(bytes);out.getFD().sync();}
            Files.move(temp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            if(!MessageDigest.isEqual(bytes,load(target)))throw new IOException("Session read-back mismatch");
        }finally{Files.deleteIfExists(temp.toPath());}
    }
    private byte[] load(File target)throws IOException{
        try(DataInputStream in=new DataInputStream(new FileInputStream(target))){
            byte[] key=new byte[64],expected=new byte[32];in.readFully(key);in.readFully(expected);
            if(!MessageDigest.isEqual(key,identity(captureHash)))throw new IOException("Capture identity mismatch");
            byte[] bytes=ExportBytes.read(in);
            if(!MessageDigest.isEqual(expected,digest(bytes)))throw new IOException("Session content mismatch");
            return bytes;
        }
    }
    void saveAssessment(byte[] bytes)throws IOException{save(assessment(),bytes);}
    byte[] readAssessment()throws IOException{return load(assessment());}
    void savePending(byte[] bytes)throws IOException{save(pending(),bytes);}
    byte[] readPending()throws IOException{return load(pending());}
    void clearPending()throws IOException{Files.deleteIfExists(pending().toPath());}
}
