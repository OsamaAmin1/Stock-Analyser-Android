package com.stockanalyser.privateapp;
import java.util.*;
/** Registry-driven scheduler. Every requested stage appears in results, including provider-stop placeholders. */
public final class FinancialRun {
 public record Stage(String category,String view,List<String> units,long budgetMs) {
  public Stage { units=Collections.unmodifiableList(new ArrayList<>(units));if(units.isEmpty()||budgetMs<10000)throw new IllegalArgumentException(); }
 }
 public record Result(Stage stage,Map<String,FinancialLifecycle.Checkpoint> observations,Map<String,String> unavailable,List<String> trace,String exitReason) {}
 public enum Command { OBSERVE, SELECT, RELOAD, NEXT_STAGE, FINISH, WAIT }
 public record Step(Command command,int stageIndex,long epoch,String unit,String token,String reason) {}
 private final List<Stage> stages; private final List<Result> results=new ArrayList<>();private int index=0;private FinancialLifecycle current; private boolean done;
 public FinancialRun(List<Stage> stages,long now){this.stages=Collections.unmodifiableList(new ArrayList<>(stages));if(stages.isEmpty())throw new IllegalArgumentException();Set<String> keys=new HashSet<>();for(Stage s:stages)if(!keys.add(s.category()+"|"+s.view()))throw new IllegalArgumentException("duplicate_stage");start(now);}
 private void start(long now){Stage s=stages.get(index);current=new FinancialLifecycle(s.units(),now,s.budgetMs());}
 public Stage stage(){return done?null:stages.get(index);} public int index(){return index;}public long epoch(){return current.epoch();}public long deadline(){return current.deadline();}public boolean finished(){return done;} public List<Result> results(){return Collections.unmodifiableList(new ArrayList<>(results));}
 private Step step(Command c,String unit,String token,String reason){return new Step(c,index,current.epoch(),unit,token,reason);}
 private Step apply(FinancialLifecycle.Decision d,long now){
  return switch(d.action()){
   case OBSERVE -> step(Command.OBSERVE,d.unit(),d.token(),d.reason());case SELECT -> step(Command.SELECT,d.unit(),d.token(),d.reason());case RELOAD -> step(Command.RELOAD,d.unit(),d.token(),d.reason());case WAIT -> step(Command.WAIT,"","",d.reason());
   case COMMIT,STOP_PROVIDER -> {
    results.add(new Result(stages.get(index),current.checkpoints(),current.unavailable(),current.trace(),d.reason()));
    if(d.action()==FinancialLifecycle.Action.STOP_PROVIDER){
     for(int i=index+1;i<stages.size();i++){Stage s=stages.get(i);Map<String,String> u=new LinkedHashMap<>();for(String id:s.units())u.put(id,"provider_stop:"+d.reason());results.add(new Result(s,Collections.emptyMap(),Collections.unmodifiableMap(u),Collections.emptyList(),"not_attempted_provider_stop"));}
     done=true;yield step(Command.FINISH,"","",d.reason());
    }
    if(index+1==stages.size()){done=true;yield step(Command.FINISH,"","",d.reason());}
    index++;start(now);yield step(Command.NEXT_STAGE,"","",d.reason());
   }
  };
 }
 public Step observe(int stageIndex,long epoch,long now,List<FinancialLifecycle.Observation> obs){if(done||stageIndex!=index)return step(Command.WAIT,"","","stale_stage_ignored");return apply(current.observe(epoch,now,obs),now);}
 public Step fault(int stageIndex,long epoch,long now,String reason){if(done||stageIndex!=index)return step(Command.WAIT,"","","stale_stage_ignored");return apply(current.fault(epoch,now,reason),now);}
 public Step tick(long now){return done?step(Command.WAIT,"","","finished"):apply(current.tick(now),now);}
}
