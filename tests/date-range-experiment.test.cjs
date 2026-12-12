const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs');
const source=fs.readFileSync(require('node:path').join(__dirname,'../app/src/main/assets/daily-observer.js'),'utf8');
let n=0;const ck=(v,l)=>{assert.ok(v,l);n++};
function fixture({presetCount=1,rangeChangesDaily=false,initial="1D",hasRange=true}={}){
  let interval=initial,menu="",events=[],listeners={},ws;
  const el=(label,click)=>({getAttribute:k=>k==="aria-label"?label:null,innerText:label,disabled:false,getClientRects:()=>[{}],closest:()=>null,click});
  const msg=(m,p)=>JSON.stringify({m,p});
  const row=t=>({v:[t,10,12,9,11,100]});
  function daily(){interval="1D";events.push("1D");ws.send(msg("modify_series",["cs","s1","tag","sym","D"]));listeners.message({data:msg("timescale_update",["cs",{s1:{s:[row(1640995200),row(1796889600)]}}])});}
  function selectRange(){events.push("5Y");menu="";if(rangeChangesDaily)daily();}
  const button=el("",()=>{menu=menu==="interval"?"":"interval"});button.getAttribute=k=>k==="aria-label"?interval:null;
  const range=el("Date Range",()=>{menu="range";events.push("open range")});
  const intervals=[el("1W",()=>{interval="1W";menu="";events.push("1W");ws.send(msg("modify_series",["cs","s1","tag","sym","W"]));}),el("1D",()=>{menu="";daily()})];
  const presets=Array.from({length:presetCount},()=>el("5 years",selectRange));
  class WS{constructor(url){this.url=url}send(){}addEventListener(k,fn){listeners[k]=fn}}
  const ctx={URL,location:{pathname:"/chart/",href:"https://www.tradingview.com/chart/?symbol=EGX:ABUK"},getComputedStyle:()=>({visibility:"visible"}),document:{querySelectorAll:s=>s==="button,[role=button]"?(hasRange?[range,button]:[button]):s==="button,[role=button],[role=menuitem],[role=menuitemradio],[role=option]"?(menu==="range"?presets:[]):s.startsWith("button[aria-haspopup")?[button]:menu==="interval"?intervals:[]},WebSocket:WS};
  ctx.window=ctx;ctx.top=ctx;vm.createContext(ctx);vm.runInContext(source,ctx);
  ws=new ctx.WebSocket("wss://data.tradingview.com/socket.io/websocket");
  ws.send(msg("resolve_symbol",["cs","sym","EGX:ABUK"]));
  listeners.message({data:msg("symbol_resolved",["cs","sym",{full_name:"EGX_DLY:ABUK",currency_code:"EGP"}])});
  return {tick:()=>ctx.__staDailyTick(),confirm:()=>ctx.__staConfirmRange(),manual:selectRange,events,interval:()=>interval};
}
function until(f,status,max=40){let r;for(let i=0;i<max;i++){r=f.tick();if(r.status===status)return r;}throw Error("Expected "+status+", last "+JSON.stringify(r));}
let a=fixture();ck(a.confirm()===false,"early confirmation rejected");
let result=until(a,"structured_partial");
ck(a.events.join(",")==="1W,open range,5Y,1D","weekly, date range, then daily");
ck(result.groups[0].bars.length===2,"fresh observed daily rows");
ck(result.date_range_experiment.mode==="automatic_preset_attempted","automatic selection evidence");
ck(result.date_range_experiment.range_selection_verified===false,"no unsupported coverage claim");
ck(result.date_range_experiment.observed_series[0].first_date_utc==="2022-01-01","actual date evidence");
for(const opts of [{presetCount:0},{presetCount:2},{hasRange:false}]){
  const f=fixture(opts);until(f,"manual_range_required");ck(!f.events.includes("5Y"),"no guessed click");
  ck(f.tick().status==="manual_range_required","wait for user");
  f.manual();ck(f.confirm()===true,"manual confirmation accepted");ck(f.confirm()===false,"duplicate rejected");
  result=until(f,"structured_partial");ck(result.date_range_experiment.mode==="manual_confirmed","manual mode preserved");ck(f.interval()==="1D","daily after manual");
}
for(const presetCount of [0,1]){
  const f=fixture({rangeChangesDaily:true,presetCount});
  if(!presetCount){until(f,"manual_range_required");f.manual();f.confirm();}
  result=until(f,"structured_partial");
  ck(f.events.filter(x=>x==="1D").length===1,"preset already daily: no redundant switch");
  ck(result.fresh_response_detected===true,"fresh daily response from preset");
}
const w=fixture({initial:"1W"});until(w,"structured_partial");ck(w.events.join(",")==="open range,5Y,1D","already weekly works");
console.log("Date Range experiment fixtures passed: "+n+"/"+n);
