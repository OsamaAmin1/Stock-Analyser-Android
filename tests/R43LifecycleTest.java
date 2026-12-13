package com.stockanalyser.privateapp;
import java.util.*;
public class R43LifecycleTest {
 static int n;static void ck(boolean b,String s){if(!b)throw new AssertionError(s);n++;}
 static FinancialLifecycle.Observation o(String id,FinancialLifecycle.State s,String v){return new FinancialLifecycle.Observation(id,s,v,v,s.name(),s==FinancialLifecycle.State.CONTROL_REQUIRED?"scope:"+id:null);}
 static FinancialLifecycle.Observation ready(String id){return o(id,FinancialLifecycle.State.VERIFIED,"snapshot");}
 static FinancialLifecycle.Decision obs(FinancialLifecycle x,long t,FinancialLifecycle.Observation... v){return x.observe(x.epoch(),t,Arrays.asList(v));}
 static FinancialRun.Stage stage(String c,String p,String... ids){return new FinancialRun.Stage(c,p,Arrays.asList(ids),35000);}
 public static void main(String[] args){
  for(String id:Arrays.asList("income","balance","cash","ratios","eps","revenue")){
   var x=new FinancialLifecycle(Arrays.asList(id),0,35000);var need=o(id,FinancialLifecycle.State.CONTROL_REQUIRED,"");
   ck(obs(x,0,need).action()==FinancialLifecycle.Action.OBSERVE,"read before action");ck(obs(x,1500,need).action()==FinancialLifecycle.Action.SELECT,"first click "+id);
   ck(obs(x,3000,need).action()==FinancialLifecycle.Action.OBSERVE,"settle");ck(obs(x,4500,need).action()==FinancialLifecycle.Action.OBSERVE,"re-observe");ck(obs(x,6000,need).action()==FinancialLifecycle.Action.SELECT,"same retry for "+id);
   obs(x,9000,ready(id));obs(x,10500,ready(id));ck(obs(x,12000,ready(id)).action()==FinancialLifecycle.Action.COMMIT,"stable after retry");ck(x.checkpoints().size()==1,"retained");
  }
  var x=new FinancialLifecycle(Arrays.asList("eps","revenue"),0,35000);var r=ready("revenue");var u=o("eps",FinancialLifecycle.State.UNAVAILABLE,"");
  obs(x,0,r,u);obs(x,1500,r,u);obs(x,3000,r,u);ck(x.checkpoints().containsKey("revenue"),"independent checkpoint");
  obs(x,4500,o("revenue",FinancialLifecycle.State.ERROR,""),u);ck(x.checkpoints().containsKey("revenue"),"later error cannot erase stable");
  ck(x.tick(35000).action()==FinancialLifecycle.Action.COMMIT&&x.unavailable().containsKey("eps"),"partial terminal");
  x=new FinancialLifecycle(Arrays.asList("statement"),0,35000);ck(x.fault(0,1000,"connection_error").action()==FinancialLifecycle.Action.RELOAD,"transient reload");ck(x.epoch()==1,"generation advances");
  ck(x.observe(0,2000,Arrays.asList(ready("statement"))).reason().equals("stale_callback_ignored"),"ignore old navigation response");
  ck(x.fault(1,3000,"connection_error").action()==FinancialLifecycle.Action.COMMIT,"retry cap");
  for(String error:Arrays.asList("tls_error","unexpected_origin","external_navigation_blocked","login_required","http_401","http_403","http_429","provider_renderer_gone")){
   x=new FinancialLifecycle(Arrays.asList("statement"),0,35000);ck(x.fault(0,1000,error).action()==FinancialLifecycle.Action.STOP_PROVIDER,"security halt "+error);ck(x.unavailable().get("statement").equals(error),"reason retained");
  }
  x=new FinancialLifecycle(Arrays.asList("statement"),0,35000);obs(x,0,ready("statement"));obs(x,1500,ready("statement"));obs(x,3000,o("statement",FinancialLifecycle.State.VERIFIED,"different"));ck(x.checkpoints().isEmpty(),"unstable payload rejected");ck(x.tick(35000).action()==FinancialLifecycle.Action.COMMIT&&x.checkpoints().isEmpty(),"unstable fallback never promoted");
  x=new FinancialLifecycle(Arrays.asList("statement"),0,35000);obs(x,0,ready("statement"),ready("statement"));obs(x,1500,ready("statement"));obs(x,3000,ready("statement"));ck(x.checkpoints().isEmpty(),"duplicate evidence resets streak");
  var run=new FinancialRun(Arrays.asList(stage("income","annual","statement"),stage("balance","annual","statement"),stage("earnings","quarterly","eps","revenue"),stage("cash","quarterly","statement")),0);
  ck(run.fault(0,0,1000,"connection_error").command()==FinancialRun.Command.RELOAD,"one local reload");
  ck(run.fault(0,1,2000,"connection_error").command()==FinancialRun.Command.NEXT_STAGE,"income failure does not gate others");
  ck(run.results().size()==1&&run.results().get(0).unavailable().containsKey("statement"),"unavailable recorded");
  ck(run.observe(0,1,3000,Arrays.asList(ready("statement"))).reason().equals("stale_stage_ignored"),"old callback cannot enter new stage");
  run.observe(1,0,3000,Arrays.asList(ready("statement")));run.observe(1,0,4500,Arrays.asList(ready("statement")));ck(run.observe(1,0,6000,Arrays.asList(ready("statement"))).command()==FinancialRun.Command.NEXT_STAGE,"balance survives income failure");
  for(int i=0;i<5;i++)run.observe(2,0,7500+i*1500,Arrays.asList(ready("revenue"),new FinancialLifecycle.Observation("eps",FinancialLifecycle.State.UNAVAILABLE,"","","control_absent",null)));
  ck(run.index()==3&&run.results().get(2).observations().containsKey("revenue")&&run.results().get(2).unavailable().containsKey("eps"),"partial early completion");
  ck(run.fault(3,0,14000,"http_404").command()==FinancialRun.Command.FINISH,"local final failure still exports");ck(run.results().size()==4,"all requested stages represented");
  run=new FinancialRun(Arrays.asList(stage("income","annual","statement"),stage("balance","annual","statement"),stage("earnings","quarterly","eps","revenue")),0);
  run.observe(0,0,0,Arrays.asList(ready("statement")));run.observe(0,0,1500,Arrays.asList(ready("statement")));run.observe(0,0,3000,Arrays.asList(ready("statement")));
  ck(run.fault(1,0,4000,"http_429").command()==FinancialRun.Command.FINISH,"provider rate limit ends requests");
  ck(run.results().size()==3&&run.results().get(0).observations().containsKey("statement")&&run.results().get(2).unavailable().size()==2,"all prior and not attempted preserved");
  System.out.println("R43 lifecycle/scheduler checks: "+n+" passed");
 }
}
