package com.stockanalyser.privateapp;

import android.content.Context;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

/** App-private content-addressed snapshots. Original bytes retained, no credentials or provider state. */
final class CaptureCatalog {
    private final File dir;
    private final JSONObject registry;
    CaptureCatalog(Context context, JSONObject registry) throws IOException {
        dir=new File(context.getFilesDir(),"capture-library-v1");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Capture library unavailable");
        this.registry=registry;
    }
    static String sha(byte[] bytes)throws Exception{StringBuilder s=new StringBuilder();for(byte b:MessageDigest.getInstance("SHA-256").digest(bytes))s.append(String.format(Locale.US,"%02x",b&255));return s.toString();}
    private AtomicFile file(String hash)throws IOException{if(hash==null||!hash.matches("[a-f0-9]{64}"))throw new IOException("Invalid capture key");return new AtomicFile(new File(dir,hash+".json"));}
    private JSONObject parsed(byte[] bytes)throws Exception{
        ExportBytes.require(bytes);JSONObject x=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
        String s=x.optString("requested_symbol");if(!s.startsWith("EGX:")||!registry.has(s.substring(4))||!"structured_partial".equals(x.optString("status"))||!"1D".equals(x.optString("requested_interval")))throw new IOException("Invalid capture identity");
        Instant.parse(x.getString("captured_at_utc"));
        JSONArray groups=x.getJSONArray("groups");if(groups.length()==0||groups.length()>20)throw new IOException("Invalid groups");
        // Structural check supplements the original native accept() checks for imports.
        if(!x.optBoolean("fresh_response_detected")||x.optInt("freshRequests")<=0||x.optInt("invalid")!=0)throw new IOException("Missing observed capture flags");
        for(int i=0;i<groups.length();i++){JSONObject g=groups.getJSONObject(i);String sym=g.getString("symbol");if(!(sym.equals(s)||sym.equals("EGX_DLY:"+s.substring(4)))||!"1D".equals(g.getString("resolution"))||!"websocket".equals(g.getString("transport")))throw new IOException("Series identity mismatch");JSONArray bars=g.getJSONArray("bars");if(bars.length()==0||bars.length()>15000)throw new IOException("Invalid series size");long prev=0;for(int j=0;j<bars.length();j++){JSONObject b=bars.getJSONObject(j);long t=b.getLong("time");double o=b.getDouble("open"),h=b.getDouble("high"),l=b.getDouble("low"),c=b.getDouble("close");if(t<=prev||t>4102444800L||!Double.isFinite(o)||!Double.isFinite(h)||!Double.isFinite(l)||!Double.isFinite(c)||Math.min(Math.min(o,h),Math.min(l,c))<=0||h<Math.max(Math.max(o,c),l)||l>Math.min(Math.min(o,c),h))throw new IOException("Invalid bar");prev=t;if(!b.isNull("volume")){double v=b.getDouble("volume");if(!Double.isFinite(v)||v<0)throw new IOException("Invalid volume");}}}
        JSONObject f=x.optJSONObject("financial_capture");if(f!=null&&(!s.substring(4).equals(f.optString("symbol"))||!"EGX".equals(f.optString("market"))))throw new IOException("Financial symbol mismatch");return x;
    }
    synchronized String save(byte[] bytes)throws Exception{parsed(bytes);String h=sha(bytes);AtomicFile f=file(h);if(f.getBaseFile().exists()){if(!MessageDigest.isEqual(bytes,read(h)))throw new IOException("Capture identity collision");return h;}FileOutputStream out=f.startWrite();try{out.write(bytes);out.flush();f.finishWrite(out);}catch(Exception e){f.failWrite(out);throw e;}if(!MessageDigest.isEqual(bytes,read(h)))throw new IOException("Capture verification failed");return h;}
    synchronized byte[] read(String h)throws Exception{byte[] b;try(InputStream in=file(h).openRead()){b=ExportBytes.read(in);}if(!sha(b).equals(h))throw new IOException("Capture hash mismatch");return b;}
    synchronized void delete(String h)throws Exception{read(h);file(h).delete();}
    static JSONArray array(JSONObject p,String k){JSONArray a=p==null?null:p.optJSONArray(k);return a==null?new JSONArray():a;}
    static String day(long t){return Instant.ofEpochSecond(t).toString().substring(0,10);}
    private static JSONObject page(JSONObject p,boolean supplemental)throws JSONException{JSONObject e=p.optJSONObject(supplemental?"evidence":"probe");JSONArray tables=array(e,supplemental?"tables":"direct_tables");int displayed=0,locked=0,missing=0;for(int i=0;i<tables.length();i++){JSONObject table=tables.optJSONObject(i);if(table==null)continue;JSONArray rows=array(table,"rows");for(int j=0;j<rows.length();j++){JSONArray cells=array(rows.optJSONObject(j),"cells");for(int k=0;k<cells.length();k++){JSONObject c=cells.optJSONObject(k);if(c==null)continue;switch(c.optString("status")){case "DISPLAYED":displayed++;break;case "LOCKED":locked++;break;case "MISSING":missing++;break;default:break;}}}}return new JSONObject().put("category",p.optString("category")).put("view",p.optString("requested_view",supplemental?"quarterly":"unspecified")).put("status",p.optString("status")).put("displayed",displayed).put("locked",locked).put("missing",missing);}
    JSONObject summary(String h,boolean detailed)throws Exception{JSONObject x=parsed(read(h));JSONArray groups=x.getJSONArray("groups"),out=new JSONArray(),pages=new JSONArray();int total=0;for(int i=0;i<groups.length();i++){JSONObject g=groups.getJSONObject(i);JSONArray b=g.getJSONArray("bars");total+=b.length();if(detailed)out.put(new JSONObject().put("symbol",g.getString("symbol")).put("resolution",g.getString("resolution")).put("bars",b.length()).put("first",day(b.getJSONObject(0).getLong("time"))).put("last",day(b.getJSONObject(b.length()-1).getLong("time"))).put("adjustment",g.optString("adjustment","unspecified")).put("session",g.optString("session","unspecified")));}JSONObject f=x.optJSONObject("financial_capture");if(detailed&&f!=null){for(String key:new String[]{"pages","supplemental_financial"}){JSONArray p=array(f,key);for(int i=0;i<p.length();i++){JSONObject v=p.optJSONObject(i);if(v!=null)pages.put(page(v,!key.equals("pages")));}}}return new JSONObject().put("hash",h).put("symbol",x.getString("requested_symbol").substring(4)).put("date",x.getString("captured_at_utc")).put("status",x.getString("status")).put("bars",total).put("finance",f==null?0:f.optInt("pages_with_any_numerical_values")).put("groups",out).put("pages",pages);}
    JSONArray list(String symbol){List<JSONObject> rows=new ArrayList<>();File[] fs=dir.listFiles((d,n)->n.matches("[a-f0-9]{64}\\.json"));if(fs!=null)for(File f:fs){try{JSONObject s=summary(f.getName().substring(0,64),false);if(symbol.equals(s.optString("symbol")))rows.add(s);}catch(Exception ignored){}}rows.sort((a,b)->b.optString("date").compareTo(a.optString("date")));return new JSONArray(rows);}
}
