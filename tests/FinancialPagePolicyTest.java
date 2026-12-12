package com.stockanalyser.privateapp;
public class FinancialPagePolicyTest {
 public static void main(String[] args){
  String p="https://www.tradingview.com/symbols/EGX-ABUK/financials-income-statement/";
  String[] yes={p,p.substring(0,p.length()-1),p+"?foo=bar",p.replace("www.","")};
  for(String x:yes)if(!FinancialPagePolicy.matches(x,p))throw new AssertionError(x);
  String[] no={p.replace("ABUK","COMI"),p.replace("income-statement","cash-flow"),p.replace("https:","http:"),p.replace("www.tradingview.com","evil.example"),"https://www.tradingview.com:444/symbols/EGX-ABUK/financials-income-statement/","https://x@www.tradingview.com/symbols/EGX-ABUK/financials-income-statement/","about:blank",null};
  for(String x:no)if(FinancialPagePolicy.matches(x,p))throw new AssertionError(x);
  if(!FinancialPagePolicy.isLogin("https://www.tradingview.com/accounts/signin/"))throw new AssertionError("login route");
  System.out.println("Financial destination policy: 13/13");
 }
}
