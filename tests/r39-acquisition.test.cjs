const assert=require("node:assert/strict"),vm=require("node:vm"),fs=require("node:fs"),path=require("node:path");
const read=p=>fs.readFileSync(path.join(__dirname,"../",p),"utf8");
const src=read("app/src/main/assets/daily-observer.js"),fin=read("app/src/main/assets/financial-mobile.js"),java=read("app/src/main/java/com/stockanalyser/privateapp/MainActivity.java");
let n=0;const ck=(v,l)=>{assert.ok(v,l);n++};
function fixture(count=1){
 let menu=false,events=[],sent=0,listeners={};
 const el=(label,click)=>({getAttribute:k=>k==="aria-label"?label:null,innerText:label,disabled:false,getClientRects:()=>[{}],closest:()=>null,click});
 const button=el("Date Range",()=>{menu=true;events.push("open")});
 const opts=Array.from({length:count},()=>el("1 year in 1 day intervals",()=>{events.push("1Y");menu=false}));
 class WS{constructor(url){this.url=url}send(){sent++}addEventListener(k,f){listeners[k]=f}}
 const ctx={URL,location:{pathname:"/chart/",href:"https://www.tradingview.com/chart/?symbol=EGX:ABUK"},getComputedStyle:()=>({visibility:"visible"}),document:{querySelectorAll:s=>s==="button,[role=button]"?[button]:menu?opts:[]},WebSocket:WS};
 ctx.window=ctx;ctx.top=ctx;vm.createContext(ctx);vm.runInContext(src,ctx);
 const ws=new ctx.WebSocket("wss://data.tradingview.com/socket.io/websocket"),m=(m,p)=>JSON.stringify({m,p});
 return {events,sent:()=>sent,range:()=>ctx.__staOneYearRange(),snap:()=>ctx.__staManualSnapshot(),send:(t,p)=>ws.send(m(t,p)),recv:(t,p)=>listeners.message({data:m(t,p)})}
}
let a=fixture();ck(a.range()==="menu_opened"&&a.range()==="preset_attempted","exact visible one-year preset");a.range();ck(a.events.join(",")==="open,1Y","no repeated clicks");ck(a.sent()===0,"no direct network requests");
a.send("resolve_symbol",["cs","sym","EGX:ABUK"]);a.recv("symbol_resolved",["cs","sym",{full_name:"EGX_DLY:ABUK",currency_code:"EGP"}]);a.send("create_series",["cs","s1","tag","sym","D"]);a.recv("timescale_update",["cs",{s1:{s:[{v:[1726124400,10,12,9,11,100]},{v:[1796889600,11,12,10,11,200]}]}}]);
let s=a.snap();ck(s.status==="structured_partial"&&s.groups[0].bars.length===2,"daily extra history preserved");ck(s.acquisition_experiment.target_range==="1Y"&&!s.acquisition_experiment.range_selection_verified&&!s.acquisition_experiment.session_verified,"truthful metadata");
let b=fixture(2);b.range();ck(b.range()==="ambiguous"&&b.events.length===1,"ambiguous control not clicked");
const parser=vm.runInNewContext(fin,{document:{querySelectorAll:()=>[]}});const empty=parser("income-statement");ck(!empty.numerical_values_observed&&empty.direct_tables.length===0,"empty financial page not numerical");
ck(java.includes('financial_capture')&&java.includes('pages_with_any_numerical_values'),"combined export");ck(java.includes('manualFallback')&&java.includes('loadingPanel')&&java.includes('ProgressBar'),"progress and recovery");ck(!/auth-probe\.js|__staDailyTick|recoverExternalLogin/.test(java),"no automatic login probes");
for(const c of ["income-statement","balance-sheet","cash-flow","statistics-and-ratios","dividends","earnings"])ck(java.includes('"'+c+'"'),"registered financial category "+c);
console.log("R39 acquisition fixtures passed: "+n+"/"+n);
