package com.stockanalyser.privateapp;
import java.net.URI;
final class FinancialPagePolicy {
    private FinancialPagePolicy(){}
    static String path(String url){
        try{URI u=URI.create(url);String h=u.getHost();if(!"https".equals(u.getScheme())||!("www.tradingview.com".equals(h)||"tradingview.com".equals(h))||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))return "";
            String p=u.getPath();return p==null?"":p.replaceFirst("/$","");
        }catch(Exception e){return "";}
    }
    static boolean matches(String url,String expected){String p=path(url);return !p.isEmpty()&&p.equals(path(expected));}
    static boolean isLogin(String url){return path(url).startsWith("/accounts/signin");}
}
