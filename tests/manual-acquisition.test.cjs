const assert=require("node:assert/strict"),vm=require("node:vm"),fs=require("node:fs"),path=require("node:path");
const src=fs.readFileSync(path.join(__dirname,"../app/src/main/assets/daily-observer.js"),"utf8");
const java=fs.readFileSync(path.join(__dirname,"../app/src/main/java/com/stockanalyser/privateapp/MainActivity.java"),"utf8");
let n=0;const ck=(v,l)=>{assert.ok(v,l);n++};
function fixture(symbol="EGX:ABUK",pathname="/chart/"){
 let sent=0;const listeners={};
 class WS{constructor(url){this.url=url}send(){sent++}addEventListener(k,fn){listeners[k]=fn}}
 const ctx={URL,location:{pathname,href:"https://www.tradingview.com"+pathname+"?symbol="+symbol},WebSocket:WS,document:{querySelectorAll(){throw Error("No DOM probing permitted")}}};
 ctx.window=ctx;ctx.top=ctx;vm.createContext(ctx);vm.runInContext(src,ctx);
 const ws=new ctx.WebSocket("wss://data.tradingview.com/socket.io/websocket"),m=(m,p)=>JSON.stringify({m,p});
 return {ctx,sent:()=>sent,send:(t,p)=>ws.send(m(t,p)),recv:(t,p)=>listeners.message({data:m(t,p)}),snap:()=>ctx.__staManualSnapshot()};
}
const a=fixture();ck(a.sent()===0,"no automatic messages");ck(a.snap().status==="no_observed_daily_data","empty rejected");
a.send("resolve_symbol",["cs","sym","EGX:ABUK"]);a.recv("symbol_resolved",["cs","sym",{full_name:"EGX_DLY:ABUK",currency_code:"EGP"}]);
const row=t=>({v:[t,10,12,9,11,100]});
const update=(...rows)=>["cs",{s1:{s:rows}}];
a.send("create_series",["cs","s1","tag","sym","W"]);a.recv("timescale_update",update(row(1700000000)));
ck(a.snap().status==="no_observed_daily_data","weekly rejected");
a.send("modify_series",["cs","s1","tag","sym","D"]);a.recv("timescale_update",update(row(1756105200),row(1796889600)));
let r=a.snap();ck(r.status==="structured_partial"&&r.groups[0].bars.length===2,"manual snapshot accepted");
a.recv("timescale_update",update(row(1640995200),row(1756105200)));r=a.snap();
ck(r.groups[0].bars.length===3,"manual range extensions deduped");
ck(r.manual_workflow.range_selection_verified===false&&r.interval_change_verified===false,"no fabricated verification");
ck(a.sent()===3,"only manual chart messages");
ck(typeof fixture("EGX:ABUK","/accounts/signin/").ctx.__staManualSnapshot==="undefined","no login observer");
ck(typeof fixture("NYSE:ABC").ctx.__staManualSnapshot==="undefined","unregistered market excluded");
ck(!/auth-probe\.js|__staDailyTick|recoverExternalLogin|postDelayed|sessionVerified/.test(java),"native automatic checks removed");
ck(java.includes('manualLogin.setOnClickListener')&&java.includes('manualChart.setOnClickListener')&&java.includes('manualCapture.setOnClickListener'),"three explicit actions");
ck(java.includes('h.cancel()')&&java.includes('!chart(provider.getUrl())'),"security and selected chart identity retained");
console.log("Manual acquisition fixtures passed: "+n+"/"+n);
