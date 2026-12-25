/* R51 CaptureCatalog boundary: do not synthesize prices, volume, or timeframes. */
(function(root){'use strict';
function validate(p){
 if(!p||!/^EGX:[A-Z0-9._-]+$/.test(p.symbol)||! /^[a-f0-9]{64}$/.test(p.sha256)||p.interval!=='1D'||!Array.isArray(p.groups)||p.groups.length<1||p.groups.length>20)throw Error('Invalid saved capture identity');
 const series=p.groups.map((g,index)=>{
  if(!g||![p.symbol,p.symbol.replace('EGX:','EGX_DLY:')].includes(g.symbol)||g.resolution!=='1D'||g.transport!=='websocket'||!Array.isArray(g.bars)||g.bars.length<1||g.bars.length>15000)throw Error('Invalid series identity');
  let prev=0;const bars=g.bars.map(b=>{const {time,open,high,low,close,volume}=b;if(!Number.isSafeInteger(time)||time<=prev||time>4102444800||![open,high,low,close].every(x=>typeof x==='number'&&Number.isFinite(x)&&x>0)||high<Math.max(open,low,close)||low>Math.min(open,high,close)||!(volume==null||(typeof volume==='number'&&Number.isFinite(volume)&&volume>=0)))throw Error('Invalid observed bar');prev=time;return {time:time*1000,open,high,low,close,volume:volume??null};});
  return {index,adjustment:g.adjustment||'unspecified',session:g.session||'unspecified',first:new Date(bars[0].time).toISOString().slice(0,10),last:new Date(bars.at(-1).time).toISOString().slice(0,10),bars};
 });return {symbol:p.symbol,sha256:p.sha256,series};
}const api=Object.freeze({validate});if(typeof module!=='undefined')module.exports=api;else root.TCEAdapter=api;
})(globalThis);
