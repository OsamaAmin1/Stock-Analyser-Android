package com.stockanalyser.privateapp;
public final class HistoryPolicyTest {
    public static void main(String[] args) {
        int n=0;
        if(!HistoryPolicy.RANGE.equals("all_available"))throw new AssertionError();n++;
        if(!HistoryPolicy.INTERVAL.equals("1D"))throw new AssertionError();n++;
        if(!HistoryPolicy.coverage(false).equals("partial_unverified"))throw new AssertionError();n++;
        if(!HistoryPolicy.coverage(true).equals("provider_boundary_verified"))throw new AssertionError();n++;
        if(!HistoryPolicy.displayCoverage(false).contains("not verified"))throw new AssertionError();n++;
        String p=HistoryPolicy.eodhdRequestPath("ABUK");
        if(!p.equals("/api/eod/ABUK.EGX?period=d&fmt=json&order=a"))throw new AssertionError();n++;
        if(p.contains("from=")||p.contains("to=")||p.contains("api_token="))throw new AssertionError();n++;
        for(String bad:new String[]{"",null,"ABUK/COMI","ABUK?x=1","abuk","ABUK.EGX"}) {
            try{HistoryPolicy.eodhdRequestPath(bad);throw new AssertionError("accepted invalid ticker");}
            catch(IllegalArgumentException expected){n++;}
        }
        System.out.println("All-history request policy tests passed: "+n+"/"+n);
    }
}
