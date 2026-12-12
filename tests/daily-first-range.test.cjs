const assert=require("node:assert/strict"),vm=require("node:vm"),fs=require("node:fs");
const src=fs.readFileSync(require("node:path").join(__dirname,"../app/src/main/assets/daily-observer.js"),"utf8");
let n=0;const ck=(x,l)=>{assert.ok(x,l);n++};
function fixture({count=1,change=false,extend=true}={}){
 let interval="1D",menu="",events=[],listeners={},ws, ticks=0, pending=0;
 const el=(label,click)=>({getAttribute:k=>k==="aria-label"?label:null,innerText:label,disabled:false,getClientRects:()=>[{}],closest:()=>null,click});
 const msg=(m,p)=>JSON.stringify({m,p}),row=t=>({v:[t,10,12,9,11,100]});
 const emit=(...times)=>listeners.message({data:msg("timescale_update",["cs",{s1:{s:times.map(row)}}])});
 function daily(){interval="1D";events.push("1D");ws.send(msg("modify_series",["cs","s1","tag","sym","D"]));emit(1756105200,1796889600);}
 function five(){events.push("5Y");menu="";if(change)interval="1W";else if(extend)pending=ticks+6;}
 const button=el("",()=>{menu="interval"});button.getAttribute=k=>k==="aria-label"?interval:null;
 const range=el("Date Range",()=>{menu="range";events.push("range")});
 const opts=[el("1W",()=>{interval="1W";menu="";events.push("1W");ws.send(msg("modify_series",["cs","s1","tag","sym","W"]));}),el("1D",()=>{menu="";daily()})];
 const presets=Array.from({length:count},()=>el("5 years",five));
 class WS{constructor(url){this.url=url}send(){}addEventListener(k,f){listeners[k]=f}}
 const ctx={URL,location:{pathname:"/chart/",href:"https://www.tradingview.com/chart/?symbol=EGX:ABUK"},getComputedStyle:()=>({visibility:"visible"}),document:{querySelectorAll:s=>s==="button,[role=button]"?[button,range]:s==="button,[role=button],[role=menuitem],[role=menuitemradio],[role=option]"?menu==="range"?presets:[]:s.startsWith("button[aria-haspopup")?[button]:menu==="interval"?opts:[]},WebSocket:WS};
 ctx.window=ctx;ctx.top=ctx;vm.createContext(ctx);vm.runInContext(src,ctx);
 ws=new ctx.WebSocket("wss://data.tradingview.com/socket.io/websocket");ws.send(msg("resolve_symbol",["cs","sym","EGX:ABUK"]));listeners.message({data:msg("symbol_resolved",["cs","sym",{full_name:"EGX_DLY:ABUK",currency_code:"EGP"}])});
 return {events,manual:()=>{interval="1D";events.push("manual 5Y");pending=ticks+6;},confirm:()=>ctx.__staConfirmRange(),tick:()=>{ticks++;if(pending===ticks)emit(1640995200,1756105200);return ctx.__staDailyTick();}};
}
function until(f,status){let r;for(let i=0;i<60;i++){r=f.tick();if(r.status===status)return r;}throw Error("Missing "+status+": "+JSON.stringify(r));}
let a=fixture();ck(a.confirm()===false,"early confirmation rejected");let r=until(a,"structured_partial");
ck(a.events.join(",")==="1W,1D,range,5Y","daily before range");
ck(r.groups[0].bars.length===3,"late same-series older bars retained and deduped");
ck(r.date_range_experiment.earlier_history_observed===true,"coverage improvement recorded");
ck(r.date_range_experiment.before[0].bars===2,"baseline recorded");
ck(r.date_range_experiment.post_range_polls>=12,"no early completion");
ck(r.date_range_experiment.range_selection_verified===false,"no false coverage");
for(const opts of [{count:0},{count:2},{change:true}]){
 let f=fixture(opts);until(f,"manual_range_required");ck(f.tick().status==="manual_range_required","manual waits");
 f.manual();ck(f.confirm()===true,"confirmed");ck(f.confirm()===false,"duplicate rejected");
 r=until(f,"structured_partial");ck(r.date_range_experiment.mode==="manual_confirmed","manual path");
 ck(f.events.filter(x=>x==="1D").length===1,"no automated daily switch after range");
}
let u=fixture({extend:false});r=until(u,"structured_partial");ck(r.groups[0].bars.length===2&&!r.date_range_experiment.earlier_history_observed,"unchanged history explicit");
console.log("Daily-first range fixtures passed: "+n+"/"+n);
