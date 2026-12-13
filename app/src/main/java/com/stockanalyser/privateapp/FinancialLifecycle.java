package com.stockanalyser.privateapp;
import java.util.*;
/** R43 shared stage lifecycle. No category-specific retry rules. */
public final class FinancialLifecycle {
 public enum State { VERIFIED, HEADER_ONLY, AUXILIARY, CONTROL_REQUIRED, UNAVAILABLE, ERROR, LOADING }
 public enum Action { OBSERVE, SELECT, RELOAD, COMMIT, WAIT, STOP_PROVIDER }
 public record Observation(String unit, State state, String signature, String payload, String reason, String controlToken) {}
 public record Decision(Action action, String unit, String token, String reason) {}
 public record Checkpoint(String unit, State state, String signature, String payload, long observedAt) {}
 private static final class Unit {
  String signature="", token="", reason="not_observed", unavailableSignature=""; int matches, controlReads, attempts, errors, unavailableReads; long settleUntil; Checkpoint saved;
  void resetTransient(){signature=""; token=""; matches=0; controlReads=0;unavailableSignature="";unavailableReads=0;}
 }
 private final LinkedHashMap<String,Unit> units=new LinkedHashMap<>();
 private final long deadline, started;
 private long epoch; private boolean closed, reloaded; private long lastNow; private int navigationErrors;
 private final List<String> trace=new ArrayList<>();
 public FinancialLifecycle(Collection<String> names,long now,long budgetMs){
  if(names.isEmpty()||budgetMs<10000||new HashSet<>(names).size()!=names.size())throw new IllegalArgumentException();
  for(String s:names)units.put(s,new Unit());started=now;deadline=now+budgetMs;lastNow=now;
 }
 public long epoch(){return epoch;} public long deadline(){return deadline;}
 public boolean closed(){return closed;}
 public Map<String,Checkpoint> checkpoints(){Map<String,Checkpoint> out=new LinkedHashMap<>();units.forEach((k,u)->{if(u.saved!=null)out.put(k,u.saved);});return Collections.unmodifiableMap(out);}
 public Map<String,String> unavailable(){Map<String,String> out=new LinkedHashMap<>();units.forEach((k,u)->{if(u.saved==null)out.put(k,u.reason);});return Collections.unmodifiableMap(out);}
 public List<String> trace(){return Collections.unmodifiableList(new ArrayList<>(trace));}
 private Decision decision(Action a,String unit,String token,String reason){trace.add(a+":"+unit+":"+reason);return new Decision(a,unit,token,reason);}
 private Decision done(String reason){closed=true;return decision(Action.COMMIT,"","",reason);}
 private void time(long now){if(now<lastNow)throw new IllegalArgumentException("non_monotonic_time");lastNow=now;}
 private boolean complete(long now){return units.values().stream().allMatch(u->u.saved!=null||(now-started>=6000&&u.unavailableReads>=3));}
 private boolean recoverable(Unit u){return u.saved==null&&u.matches==0&&(u.attempts>0||u.errors>0||navigationErrors>0||u.reason.equals("document_not_ready"));}
 public Decision observe(long callbackEpoch,long now,List<Observation> observations){
  time(now);if(closed)return new Decision(Action.WAIT,"","","closed");
  if(now>=deadline)return done("deadline_partial");
  if(callbackEpoch!=epoch)return new Decision(Action.OBSERVE,"","","stale_callback_ignored");
  Map<String,Observation> by=new HashMap<>();Set<String> duplicate=new HashSet<>();
  for(Observation o:observations){if(by.put(o.unit(),o)!=null)duplicate.add(o.unit());}
  for(var e:units.entrySet()){
   Unit u=e.getValue(); Observation o=by.get(e.getKey());
   if(o==null||duplicate.contains(e.getKey())){u.resetTransient();u.reason=o==null?"unit_not_observed":"ambiguous_unit";continue;}
   if(now<u.settleUntil){u.resetTransient();continue;}
   u.reason=o.reason();
   if((o.state()==State.VERIFIED||o.state()==State.HEADER_ONLY||o.state()==State.AUXILIARY)&&o.signature()!=null&&!o.signature().isEmpty()&&o.payload()!=null){
    String sig=o.state()+":"+o.signature(); u.matches=sig.equals(u.signature)?u.matches+1:1;u.signature=sig;u.controlReads=0;u.token="";u.unavailableReads=0;u.unavailableSignature="";
    if(u.matches>=3){
     if(u.saved==null||rank(o.state())>=rank(u.saved.state()))u.saved=new Checkpoint(o.unit(),o.state(),o.signature(),o.payload(),now);
    }
   }else{
    u.matches=0;u.signature="";
    if(o.state()==State.ERROR)u.errors++;
    boolean terminal=o.state()==State.UNAVAILABLE&&Arrays.asList("explicit_no_data_text_observed","auxiliary_not_observed","control_absent").contains(o.reason());
    if(terminal){u.unavailableReads=o.reason().equals(u.unavailableSignature)?u.unavailableReads+1:1;u.unavailableSignature=o.reason();}else{u.unavailableReads=0;u.unavailableSignature="";}
    if(o.state()==State.CONTROL_REQUIRED&&o.controlToken()!=null&&!o.controlToken().trim().isEmpty()){
      u.controlReads=o.controlToken().equals(u.token)?u.controlReads+1:1;u.token=o.controlToken();
    }else{u.controlReads=0;u.token="";}
   }
  }
  if(complete(now))return done("units_resolved");
  for(var e:units.entrySet()){
   Unit u=e.getValue();int cap=reloaded?3:2;
   if(u.saved==null&&u.controlReads>=2&&u.attempts<cap&&deadline-now>=5000){u.attempts++;u.settleUntil=now+2200;String token=u.token;u.resetTransient();return decision(Action.SELECT,e.getKey(),token,"attempt_"+u.attempts);}
  }
  if(!reloaded&&now-started>=10000&&deadline-now>=10000&&units.values().stream().anyMatch(u->recoverable(u)&&(u.attempts>=2||u.errors>=2||navigationErrors>0||u.reason.equals("document_not_ready"))))return reload(now,"bounded_recovery");
  return decision(Action.OBSERVE,"","","poll");
 }
 private int rank(State s){return s==State.VERIFIED?3:s==State.HEADER_ONLY?2:1;}
 private Decision reload(long now,String reason){reloaded=true;epoch++;for(Unit u:units.values()){u.resetTransient();u.settleUntil=now+1500;}return decision(Action.RELOAD,"","",reason);}
 public Decision fault(long callbackEpoch,long now,String reason){
  time(now);if(closed||callbackEpoch!=epoch)return new Decision(Action.WAIT,"","","stale_or_closed_fault");
  for(Unit u:units.values()){u.resetTransient();if(u.saved==null)u.reason=reason;}
  if(Arrays.asList("tls_error","unexpected_origin","external_navigation_blocked","login_required","access_review_required","http_401","http_403","http_429","provider_renderer_gone").contains(reason)){
   closed=true;return decision(Action.STOP_PROVIDER,"","",reason);
  }
  if(now>=deadline)return done(reason);
  if(reason.matches("http_4[0-9][0-9]"))return done(reason);
  navigationErrors++;
  if(!reloaded&&deadline-now>=10000)return reload(now,reason);
  return done(reason);
 }
 public Decision tick(long now){time(now);return closed?new Decision(Action.WAIT,"","","closed"):now>=deadline?done("deadline_partial"):new Decision(Action.OBSERVE,"","","poll");}
}
