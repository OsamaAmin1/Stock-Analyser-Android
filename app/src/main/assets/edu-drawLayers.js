function drawLayers(p,d,i,x,y,L,R){const n=d.dates.length,w=Math.min(18,(R-L)/Math.max(1,n-1)*.68),left=j=>Math.max(L,x(j)-w/2),width=j=>Math.min(R,x(j)+w/2)-left(j);let a='';
 for(const [k,l] of p.layers.entries()){const col=l.color||colors[k%colors.length],v=l.series.map(key=>d.series.find(s=>s.key===key).values);let run=[];const flush=()=>{if(run.length>1)a+=`<polyline data-layer="line" points="${run.join(' ')}" fill="none" stroke="${col}" stroke-width="2"/>`;else if(run.length){const [cx,cy]=run[0].split(',');a+=`<circle data-layer="line" cx="${cx}" cy="${cy}" r="2" fill="${col}"/>`}run=[]};
 for(let j=0;j<n;j++){const values=v.map(q=>q[j]);if(values.some(t=>t===null)){if(l.mark==='line')flush();continue}const [a0,a1,a2,a3]=values,sel=j===i?' stroke="#192b3d" stroke-width="1.5"':'';
  if(l.mark==='line'){run.push(`${x(j)},${y(a0)}`)}
  else if(l.mark==='candle'){const c=a3>a0?'#16836a':a3<a0?'#b6424b':'#64748b';a+=`<g data-layer="candle" data-index="${j}"><path d="M${x(j)} ${y(a1)}V${y(a2)}" stroke="${c}"/><rect x="${left(j)}" y="${Math.min(y(a0),y(a3))}" width="${width(j)}" height="${Math.max(.8,Math.abs(y(a3)-y(a0)))}" fill="${c}"${sel}/></g>`}
  else if(l.mark==='point')a+=`<circle data-layer="point" data-index="${j}" cx="${x(j)}" cy="${y(a0)}" r="${j===i?5:3}" fill="${col}"${sel}/>`;
  else if(l.mark==='range')a+=`<rect data-layer="range" data-index="${j}" x="${left(j)}" y="${y(a1)}" width="${width(j)}" height="${Math.max(.8,y(a0)-y(a1))}" fill="${col}" opacity=".35"${sel}/>`;
  else if(l.mark==='bar')a+=`<rect data-layer="bar" data-index="${j}" x="${left(j)}" y="${Math.min(y(a0),y(l.baseline))}" width="${width(j)}" height="${Math.max(.8,Math.abs(y(a0)-y(l.baseline)))}" fill="${col}"${sel}/>`;
 }if(l.mark==='line'){flush();for(const j of [i-1,i])if(j>=0&&v[0][j]!==null)a+=`<circle cx="${x(j)}" cy="${y(v[0][j])}" r="${j===i?4.5:3}" fill="${j===i?col:'white'}" stroke="${col}" stroke-width="1.5"/>`}}
 return a;
}
