const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs');
const source=fs.readFileSync(require('node:path').join(__dirname,'../app/src/main/assets/daily-observer.js'),'utf8');
let n=0;const ck=(condition,label)=>{assert.ok(condition,label);n++};
function fixture(count,initial="1D"){
  let interval=initial,menu=false,clicks=0;const events=[];
  const el=(label,click)=>({getAttribute:k=>k==="aria-label"?label:null,innerText:label,disabled:false,getClientRects:()=>[{}],closest:()=>null,click});
  const button=el("",()=>{menu=!menu});button.getAttribute=k=>k==="aria-label"?interval:null;
  const opts=["1W","1D"].map(code=>el(code,()=>{interval=code;menu=false;events.push(code)}));
  const zoom=Array.from({length:count},()=>el("Zoom out",()=>{clicks++;events.push("zoom")}));
  class WS{send(){} addEventListener(){}}
  const ctx={URL,location:{pathname:"/chart/",href:"https://www.tradingview.com/chart/?symbol=EGX:ABUK"},getComputedStyle:()=>({visibility:"visible"}),document:{querySelectorAll:s=>s==="button,[role=button]"?zoom:s.startsWith("button[aria-haspopup")?[button]:menu?opts:[]},WebSocket:WS};
  ctx.window=ctx;ctx.top=ctx;vm.createContext(ctx);vm.runInContext(source,ctx);
  return {tick:()=>ctx.__staDailyTick(),confirm:()=>ctx.__staConfirmZoom(),events,clicks:()=>clicks,interval:()=>interval};
}
let a=fixture(1);
ck(a.confirm()===false,"early confirmation rejected");
for(let i=0;i<20;i++)a.tick();
ck(a.events.join(",")==="1W,zoom,zoom,zoom,zoom,zoom,1D","weekly then five zoom attempts then daily");
ck(a.clicks()===5,"bounded attempts");
ck(a.tick().zoom_experiment.mode==="automatic_control_attempted","auto metadata");
ck(a.tick().zoom_experiment.zoom_effect_verified===false,"no false zoom verification");
for(const count of [0,2]){
  let f=fixture(count);let r;
  for(let i=0;i<20;i++){r=f.tick();if(r.status==="manual_zoom_required")break;}
  ck(r.status==="manual_zoom_required","missing or ambiguous control requires manual");
  ck(f.interval()==="1W"&&f.clicks()===0,"no ambiguous clicks");
  for(let i=0;i<4;i++)ck(f.tick().status==="manual_zoom_required","wait for user");
  ck(f.confirm()===true,"manual confirmation accepted");
  ck(f.confirm()===false,"duplicate confirmation rejected");
  for(let i=0;i<5;i++)f.tick();
  ck(f.interval()==="1D"&&f.events.join(",")==="1W,1D","daily only after confirmation");
  ck(f.tick().zoom_experiment.mode==="manual_confirmed","manual metadata");
}
let w=fixture(1,"1W");for(let i=0;i<20;i++)w.tick();
ck(w.events.join(",")==="zoom,zoom,zoom,zoom,zoom,1D","already weekly works");
console.log("Zoom experiment fixtures passed: "+n+"/"+n);
