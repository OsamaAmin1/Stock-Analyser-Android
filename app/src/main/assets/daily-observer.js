/* R37: daily first, then ordinary five-year chart range. Passive collector unchanged. */
function makeCollector(expected){
  let seq=0,boundary=Infinity,overflow=false,fresh=0,framesSeen=0,invalid=0;
  const symbols=new Map(),series=new Map(),groups=new Map();
  const key=(socket,session,id)=>JSON.stringify([socket,session,id]);
  const daily=r=>r==="D"||r==="1D";
  const validSym=s=>typeof s==="string"&&/^(EGX|EGX_DLY):[A-Z0-9]{1,16}$/.test(s)&&s.split(":")[1]===expected;
  const clean=x=>typeof x==="string"&&x.length<=160&&/^[\w: .!+\-/&^=@]+$/.test(x)?x:"unspecified";
  function spec(raw){if(typeof raw!=="string")return null;let j;try{j=raw.startsWith("=")?JSON.parse(raw.slice(1)):{symbol:raw}}catch{return null}if(!j||typeof j.symbol!=="string")return null;return {symbol:clean(j.symbol),adjustment:clean(j.adjustment),session:clean(j.session),currency:clean(j["currency-id"]||j.currency),chart_type:clean(j.type)}}
  function decode(raw){
    if(typeof raw!=="string")return [];
    if(raw.length>8000000){overflow=true;return []}
    if(raw[0]==="{"){try{return [JSON.parse(raw)]}catch{return []}}
    let i=0,out=[];
    while(i<raw.length){if(raw.slice(i,i+3)!=="~m~")break;const j=raw.indexOf("~m~",i+3);if(j<0)break;const n=Number(raw.slice(i+3,j));if(!Number.isSafeInteger(n)||n<0||j+3+n>raw.length)break;const b=raw.slice(j+3,j+3+n);i=j+3+n;if(b[0]==="{")try{out.push(JSON.parse(b))}catch{}}
    return out;
  }
  function observe(socket,dir,raw){
    if(overflow)return;
    for(const m of decode(raw)){
      if(!m||!Array.isArray(m.p)||!["resolve_symbol","symbol_resolved","create_series","modify_series","remove_series","chart_delete_session","timescale_update"].includes(m.m))continue;
      ++seq;++framesSeen;if(framesSeen>20000){overflow=true;return}
      const [s,id,a,b,res]=m.p;
      if(typeof s!=="string")continue;
      const k=key(socket,s,id);
      if(dir==="out"){
        if(m.m==="resolve_symbol"){const p=spec(a);symbols.delete(k);if(p)symbols.set(k,{...p,resolved:false})}
        if(m.m==="create_series"||m.m==="modify_series"){series.set(k,{ref:b,res,armed:seq>=boundary&&daily(res)});if(seq>=boundary&&daily(res))fresh++;}
        if(m.m==="remove_series")series.delete(k);
        if(m.m==="chart_delete_session"){for(const x of [...symbols.keys(),...series.keys()]){const [ws,cs]=JSON.parse(x);if(ws===socket&&cs===s){symbols.delete(x);series.delete(x)}}}
      }else if(m.m==="symbol_resolved"){
        const old=symbols.get(k);if(!old||!a||typeof a!=="object")continue;
        const resolved=a.full_name||a.pro_name||(a.exchange&&a.name?a.exchange+":"+a.name:null);
        symbols.set(k,{...old,symbol:clean(resolved),resolved:validSym(old.symbol)&&validSym(resolved),currency:clean(a.currency_code||a.currency_id||a.currency||old.currency)});
      }else if(m.m==="timescale_update"&&seq>=boundary&&id&&typeof id==="object"){
        for(const [sid,update] of Object.entries(id)){
          const meta=series.get(key(socket,s,sid));const p=meta&&symbols.get(key(socket,s,meta.ref));
          if(!meta?.armed||!daily(meta.res)||!p?.resolved||!validSym(p.symbol)||!Array.isArray(update?.s))continue;
          const g={symbol:p.symbol,resolution:"1D",adjustment:p.adjustment,session:p.session,currency:p.currency,chart_type:p.chart_type,transport:"websocket"};
          const gk=JSON.stringify(g);if(!groups.has(gk))groups.set(gk,{...g,bars:new Map()});
          const dest=groups.get(gk).bars;
          for(const x of update.s){
            const v=x?.v;if(!Array.isArray(v)||v.length<5){invalid++;continue}
            const [time,open,high,low,close,vol]=v;
            if(![time,open,high,low,close].every(Number.isFinite)||!Number.isInteger(time)||time<=0||time>4102444800||Math.min(open,high,low,close)<=0||high<Math.max(open,close,low)||low>Math.min(open,close,high)){invalid++;continue}
            dest.set(time,{time,open,high,low,close,volume:typeof vol==="number"&&Number.isFinite(vol)&&vol>=0?vol:null});
            if(dest.size>15000){overflow=true;return}
          }
        }
      }
    }
  }
  return {observe,arm(){boundary=seq+1;groups.clear();fresh=0;invalid=0;for(const v of series.values())v.armed=false},snapshot(){return {freshRequests:fresh,framesSeen,overflow,invalid,groups:[...groups.values()].filter(g=>g.bars.size).map(g=>({...g,bars:[...g.bars.values()].sort((a,b)=>a.time-b.time)}))}}};
}
if(typeof module!=='undefined'&&module.exports)module.exports=makeCollector;
else (function installObserver(makeCollector){
  if(window.top!==window||!location.pathname.startsWith("/chart/"))return;
  const expected=new URL(location.href).searchParams.get("symbol");
  if(!/^EGX:[A-Z0-9]{1,16}$/.test(expected||""))return;
  const collector=makeCollector(expected.split(":")[1]),Native=window.WebSocket;
  if(!Native)return;
  let serial=0;
  const ids=new WeakMap();
  function eligible(ws){try{const u=new URL(ws.url);return u.protocol==="wss:"&&(u.hostname==="tradingview.com"||u.hostname.endsWith(".tradingview.com"))}catch{return false}}
  const send=Native.prototype.send;
  Native.prototype.send=function(raw){const result=send.apply(this,arguments);const id=ids.get(this);if(id&&typeof raw==="string")collector.observe(id,"out",raw);return result};
  window.WebSocket=new Proxy(Native,{construct(target,args){const ws=new target(...args);if(eligible(ws)){const id=++serial;ids.set(ws,id);ws.addEventListener("message",e=>{if(typeof e.data==="string")collector.observe(id,"in",e.data)})}return ws}});
  let phase="initial",last="",stable=0,sequence=[],rangeMode="not_attempted",rangePolls=0,settle=0,before=[];
  const visible=e=>!!e&&e.getClientRects().length>0&&getComputedStyle(e).visibility==="visible"&&!e.closest("[hidden],[aria-hidden=true]");
  const enabled=e=>visible(e)&&!e.disabled&&e.getAttribute("aria-disabled")!=="true";
  const labels=e=>[e.getAttribute("aria-label"),e.getAttribute("data-tooltip"),e.getAttribute("title"),e.innerText,e.getAttribute("data-value")].filter(Boolean);
  const code=s=>{s=String(s).trim().toLowerCase();if(["d","1d","1 day"].includes(s))return "1D";if(["w","1w","1 week"].includes(s))return "1W";return /^\d+\s+(seconds?|minutes?|hours?|days?|weeks?|months?)$/.test(s)?s:""};
  const label=e=>labels(e).find(s=>code(s))||"";
  const controls=(selector,match)=>[...document.querySelectorAll(selector)].filter(e=>enabled(e)&&labels(e).some(s=>match.test(String(s).trim())));
  const rangeButtons=()=>controls("button,[role=button]",/^date\s+range$/i);
  const fiveYearOptions=()=>controls("button,[role=button],[role=menuitem],[role=menuitemradio],[role=option]",/^5\s*(?:y|yr|yrs|year|years)$/i);
  const intervalButtons=()=>[...document.querySelectorAll("button[aria-haspopup=menu],button[data-name=header-toolbar-intervals], [data-name=header-toolbar-intervals] button, button[data-name=interval-dialog-button]")].filter(e=>enabled(e)&&code(label(e)));
  function chooseInterval(button,target){
    const opts=[...document.querySelectorAll("[data-qa-id=interval-menu-item][data-role=menuitem], [role=menuitem], [role=menuitemradio], [role=option]")].filter(e=>enabled(e)&&(e.getAttribute("data-value")===target||code(label(e))===target));
    if(opts.length===1){if(target==="1D")collector.arm();phase=target==="1W"?"wait_week":"wait_day";opts[0].click()}
    else if(![...document.querySelectorAll("[data-qa-id=interval-menu-item]")].some(visible))button.click();
  }
  function evidence(groups){return groups.map(g=>({symbol:g.symbol,adjustment:g.adjustment,session:g.session,currency:g.currency,chart_type:g.chart_type,resolution:g.resolution,bars:g.bars.length,first_time:g.bars[0]?.time,last_time:g.bars[g.bars.length-1]?.time}));}
  const identity=g=>JSON.stringify([g.symbol,g.adjustment,g.session,g.currency,g.chart_type,g.resolution]);
  function tick(){
    const snap=collector.snapshot(),bars=snap.groups.reduce((n,g)=>n+g.bars.length,0),base={phase,framesSeen:snap.framesSeen,freshRequests:snap.freshRequests,intervalSequence:sequence,bars,date_range_experiment:{release:"R37",target:"5Y",order:"daily_then_range",mode:rangeMode,range_selection_verified:false,before}};
    if(snap.overflow)return {...base,status:"capture_limit_reached"};
    // Do not clear the armed daily series when changing the displayed range.
    // The provider may extend the existing series instead of creating a new one.
    if(phase==="manual_range")return {...base,status:"manual_range_required"};
    if(phase==="open_range"){
      const opts=fiveYearOptions(),buttons=rangeButtons();
      if(opts.length===1){rangeMode="automatic_preset_attempted";phase="range_settle";settle=0;last="";stable=0;opts[0].click();return {...base,status:"selecting_five_years"};}
      if(opts.length===0&&buttons.length===1&&rangePolls===0)buttons[0].click();
      if(++rangePolls>=5){rangeMode="manual_pending";phase="manual_range";return {...base,status:"manual_range_required"};}
      return {...base,status:"waiting_date_range"};
    }
    const buttons=intervalButtons();
    if(buttons.length!==1)return {...base,status:"interval_control_missing_or_ambiguous",controlCount:buttons.length};
    const button=buttons[0],current=code(label(button));
    if(phase==="initial"){sequence=[current];phase=current==="1D"?"choose_week":"choose_day";}
    if(phase==="choose_week"){chooseInterval(button,"1W");return {...base,status:"switching_interval",target:"1W"};}
    if(phase==="wait_week"){if(current==="1W"){sequence.push(current);phase="choose_day"}return {...base,status:"verifying_week"};}
    if(phase==="choose_day"){chooseInterval(button,"1D");return {...base,status:"switching_interval",target:"1D"};}
    if(phase==="wait_day"){if(current==="1D"){sequence.push(current);phase="initial_daily"}return {...base,status:"verifying_daily"};}
    if(phase==="initial_daily"){
      if(current!=="1D")return {...base,status:"interval_changed"};
      if(bars>0&&snap.freshRequests>0&&snap.invalid===0){before=evidence(snap.groups);phase="open_range";return {...base,status:"daily_ready_for_range"};}
      return {...base,status:"awaiting_fresh_daily_data"};
    }
    if(phase==="range_settle"){
      // Never silently switch back after the preset: that would be the failed R36 order.
      if(current!=="1D"){
        rangeMode="manual_pending";phase="manual_range";return {...base,status:"manual_range_required"};
      }
      const after=evidence(snap.groups),signature=JSON.stringify(after);
      stable=bars>0&&signature===last?stable+1:0;last=signature;
      settle++;
      const extended=after.some(g=>before.some(b=>identity(g)===identity(b)&&g.first_time<b.first_time&&g.bars>b.bars));
      // Allow delayed range responses and mark unchanged coverage explicitly.
      if(settle>=12&&stable>=3&&snap.freshRequests>0&&snap.invalid===0&&bars>0)
        return {...base,status:"structured_partial",requested_interval:"1D",interval_change_verified:true,fresh_response_detected:true,groups:snap.groups,invalid:snap.invalid,date_range_experiment:{...base.date_range_experiment,observed_series:after,earlier_history_observed:extended,post_range_polls:settle}};
      return {...base,status:"awaiting_range_daily_data",earlier_history_observed:extended};
    }
    return {...base,status:"unverified"};
  }
  Object.defineProperty(window,"__staConfirmRange",{value:()=>{if(phase!=="manual_range")return false;rangeMode="manual_confirmed";settle=0;last="";stable=0;phase="range_settle";return true;},writable:false,configurable:false});
  Object.defineProperty(window,"__staDailyTick",{value:tick,writable:false,configurable:false});
})(makeCollector);
