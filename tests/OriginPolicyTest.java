package com.stockanalyser.privateapp;
public final class OriginPolicyTest {
    private static int checks;
    private static void eq(Object a,Object b) { checks++; if(!java.util.Objects.equals(a,b))throw new AssertionError("case "+checks+": "+a+" != "+b); }
    public static void main(String[] args) {
        eq(OriginPolicy.normalize("HTTPS://STA.Example:443/"),"https://sta.example");
        eq(OriginPolicy.normalize(" https://192.168.1.10:9443 "),"https://192.168.1.10:9443");
        eq(OriginPolicy.normalize("https://[::1]:9443"),"https://[::1]:9443");
        eq(OriginPolicy.normalize("https://sta.example"),"https://sta.example");
        for(String bad:new String[]{null,"","http://sta.example","file:///tmp/a","javascript:alert(1)","https://user@sta.example","https://sta.example/path","https://sta.example/%2f","https://sta.example/?","https://sta.example/#","https://sta.example:0","https://sta.example:65536","https://sta.example:","https:///","//sta.example","https://sta.example:abc","https://sta.example?key=secret","https://sta.example#x","https://sta.example\\evil.example"})eq(OriginPolicy.normalize(bad),null);
        String host="https://sta.example:9443";
        for(String ok:new String[]{host,host+"/",host+"/api/status",host+"/report?q=1#section","HTTPS://STA.EXAMPLE:9443/"})eq(OriginPolicy.allows(host,ok),true);
        for(String bad:new String[]{null,"http://sta.example:9443","https://sta.example","https://sta.example:9444","https://sta.example.evil:9443","https://sta.example:9443@evil.example","https://user@sta.example:9443","file:///a","data:text/plain,hi","about:blank","https://evil.example:9443","https://sta.example:9443\\evil"})eq(OriginPolicy.allows(host,bad),false);
        eq(OriginPolicy.allows("",host),false);
        eq(OriginPolicy.allows("https://sta.example","https://sta.example:443/a"),true);
        System.out.println("Origin policy checks passed: "+checks+"/"+checks);
    }
}
