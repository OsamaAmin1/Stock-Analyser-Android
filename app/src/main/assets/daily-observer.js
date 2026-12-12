/* R40: accept observed one-year span before attempting ordinary chart range; passive collector unchanged. */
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
  // Arm before the first chart request. No automated page interaction or login probe.
  collector.arm();
  function snapshot(){
    const s=collector.snapshot(),base={framesSeen:s.framesSeen,freshRequests:s.freshRequests,invalid:s.invalid,requested_interval:"1D",acquisition_experiment:{release:"R40",target_range:"1Y",target_interval:"1D",range_selection_verified:false,session_verified:false},interval_change_verified:false};
    if(s.overflow)return {...base,status:"capture_limit_reached"};
    if(s.invalid!==0)return {...base,status:"invalid_daily_rows"};
    if(!s.freshRequests||!s.groups.length)return {...base,status:"no_observed_daily_data"};
    return {...base,status:"structured_partial",fresh_response_detected:true,groups:s.groups};
  }
  // Only visible, unambiguous, user-facing controls; no private chart APIs or direct requests.
  let opened=false,clicked=false;
  const visible=e=>!!e&&e.getClientRects().length>0&&getComputedStyle(e).visibility==="visible"&&!e.closest("[hidden],[aria-hidden=true],[inert]");
  const enabled=e=>visible(e)&&!e.disabled&&e.getAttribute("aria-disabled")!=="true";
  const labels=e=>[e.getAttribute("aria-label"),e.getAttribute("title"),e.getAttribute("data-tooltip"),e.innerText].filter(Boolean).map(s=>String(s).trim().replace(/\s+/g," "));
  const exact=(sel,re)=>[...document.querySelectorAll(sel)].filter(e=>enabled(e)&&labels(e).some(s=>re.test(s)));
  function range(){
    if(clicked)return "preset_attempted";
    const opts=exact('button,[role=button],[role=menuitem],[role=menuitemradio],[role=option]',/^1 year in 1 day intervals$/i);
    if(opts.length===1){clicked=true;opts[0].click();return "preset_attempted";}
    if(opts.length>1)return "ambiguous";
    if(!opened){const b=exact('button,[role=button]',/^date range$/i);if(b.length===1){opened=true;b[0].click();return "menu_opened";}if(b.length>1)return "ambiguous";}
    return "waiting";
  }
  // A date span is evidence of coverage, not proof of every exchange session.
  function observedYear(s){
    return s.status==="structured_partial"&&s.groups.some(g=>g.resolution==="1D"&&g.bars.length>=200&&Math.floor(g.bars[g.bars.length-1].time/86400)-Math.floor(g.bars[0].time/86400)>=365);
  }
  Object.defineProperty(window,"__staObservedYear",{value:observedYear,writable:false,configurable:false});
  Object.defineProperty(window,"__staOneYearRange",{value:range,writable:false,configurable:false});
  Object.defineProperty(window,"__staManualSnapshot",{value:snapshot,writable:false,configurable:false});
})(makeCollector);
