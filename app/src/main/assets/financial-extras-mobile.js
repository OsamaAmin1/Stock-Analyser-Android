// Targeted visible dividend and earnings auxiliary datasets. No requests or hidden data.
(function financialExtras(root,category){
 const empty={summary:{},dividend_events:[],diagnostics:{}};
 if(!['dividends','earnings'].includes(category))return empty;
 const clean=s=>String(s??'').replace(/[\u200e\u200f\u202a-\u202e\u2066-\u2069]/g,'').replace(/\s+/g,' ').trim();
 const hidden='[hidden],[aria-hidden=true],[inert],script,style,template,noscript,form,[role=dialog],nav,footer';
 const vis=e=>{if(!e||e.closest(hidden)||getComputedStyle(e).visibility!=='visible')return false;for(let a=e;a;a=a.parentElement){const c=getComputedStyle(a);if(c.display==='none'||c.opacity==='0'||c.contentVisibility==='hidden')return false;}return true;};
 const pref=(e,p)=>!!e&&[...e.classList].some(c=>c.startsWith(p+'-'));
 const box=e=>{try{const r=root.createRange();r.selectNodeContents(e);return r.getBoundingClientRect()}catch{return e.getBoundingClientRect()}};
 const text=e=>clean(e?.innerText);const ok=e=>vis(e)&&!e.closest('[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]')&&!e.querySelector('[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]')&&box(e).width>0&&box(e).height>0;
 const scope=root.querySelector('.js-financials-block-init-ssr')?.parentElement||root.querySelector('main,[role=main]')||root.body;
 // The provider may render financial content in a sibling of main; search visible leaves only.
 const all=[...root.body.querySelectorAll('div,span,p,h1,h2,h3,h4,th,td,time,a,[role=columnheader]')].slice(0,40000);
 const labels=category==='dividends'?{'Last ex-dividend date':'last_ex_dividend_date','Last payment date':'last_payment_date','Dividend amount':'dividend_amount','Dividend yield TTM':'dividend_yield_ttm'}:{'Next report date':'next_report_date','Report period':'report_period','EPS estimate':'eps_estimate','Revenue estimate':'revenue_estimate'};
 const summary={},diag={summary_conflicts:[],event_rejections:0,event_candidates:0,history_heading_count:0,date_attribute_observations:[],summary_unresolved:[]};
 const date=/^(?:≈\s*)?(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{1,2},?\s+\d{4}$/i;
 const number=/^[+−-]?(?:\d+(?:\.\d+)?|\.\d+)\s*(?:[KMBT%])?(?:\s+[A-Z]{3})?$/;
 const missing=/^(?:—|–|-|N\/A)$/i;
 const valid=(k,v)=>missing.test(v)||(/date$/.test(k)?date.test(v):k==='report_period'?/^(?:Q[1-4]|H[12])\s+\d{4}$|^\d{4}$/.test(v):number.test(v));
 const leaves=all.filter(e=>e.children.length===0&&ok(e));
 for(const [label,key] of Object.entries(labels)){
  const hits=leaves.filter(e=>text(e)===label);const vals=[];const dateEvidence=[];
  for(const e of hits){let p=e.parentElement;for(let i=0;p&&i<4;i++,p=p.parentElement){if(!vis(p)||p.querySelector('[class*="lockButton-"]'))break;
    const titles=[...p.querySelectorAll('span,div,p')].filter(x=>x.children.length===0&&ok(x)&&Object.hasOwn(labels,text(x)));
    if(titles.length!==1||titles[0]!==e)break;
    // A provider-rendered time element can have empty innerText (CSS generated content).
    // Bind its explicit datetime only inside the uniquely labelled tile, never globally.
    if(/date$/.test(key)){
     const times=[...p.querySelectorAll('time[datetime]')].filter(x=>vis(x)&&x.getClientRects().length>0&&!x.closest('[class*="lockButton-"],[title*="Upgrade to get full access"]'));
     if(times.length===1){const t=times[0],raw=t.getAttribute('datetime'),m=raw.match(/^(\d{4}-\d{2}-\d{2})(?:T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2}))?$/);const day=m?.[1];const dt=day?new Date(day+'T00:00:00Z'):null;
      if(dt&&Number.isFinite(dt.getTime())&&dt.toISOString().slice(0,10)===day&&Number.isFinite(Date.parse(raw))){const shown=text(t);const approx=/[≈~]/.test(text(t.parentElement));const match=date.test(shown)?shown:'';dateEvidence.push({raw_value:match||day,raw_datetime:raw,calendar_date_from_attribute:day,approximate:approx,source_method:match?'visible_time_text_and_attribute':'time_datetime_attribute',precision:match?'DISPLAY_ONLY':'ATTRIBUTE_ONLY',status:match?'DISPLAYED':'ATTRIBUTE_OBSERVED',label});break;}
     }
     if(times.length>1){diag.summary_conflicts.push(key);break;}
    }
    // Prefer observed item/title/data CSS relation, then exact two-part tile.
    const data=[...p.querySelectorAll('[class*="data-"]')].filter(x=>pref(x,'data')&&ok(x));
    let v='';if(data.length===1){v=text(data[0]);const wrapper=data[0].parentElement;if(wrapper&&wrapper!==p&&vis(wrapper)){const w=text(wrapper);if(valid(key,w))v=w;else {const units=[...wrapper.querySelectorAll('[class*="currency-"]')].filter(x=>pref(x,'currency')&&ok(x));if(units.length===1&&/^[A-Z]{3}$/.test(text(units[0]))&&valid(key,v+' '+text(units[0])))v=v+' '+text(units[0]);}}}
    if(!v){const own=[...p.children].filter(x=>ok(x)&&!x.contains(e));if(own.length===1)v=text(own[0]);}
    if(valid(key,v)){vals.push(v);break;}
  }}
  const unique=[...new Set(vals)];const ds=[...new Map(dateEvidence.map(x=>[JSON.stringify(x),x])).values()];
  if(ds.length===1&&unique.length===0&&!diag.summary_conflicts.includes(key)){summary[key]=ds[0];diag.date_attribute_observations.push(key);}
  else if(ds.length===0&&unique.length===1&&!diag.summary_conflicts.includes(key))summary[key]={label,raw_value:unique[0],status:missing.test(unique[0])?'MISSING':'DISPLAYED',precision:'DISPLAY_ONLY'};
  else if(ds.length+unique.length>1)diag.summary_conflicts.push(key);
  if(!summary[key])diag.summary_unresolved.push(key);
 }
 if(category!=='dividends')return {summary,dividend_events:[],diagnostics:diag};
 const fields=['Ex-dividend date','Record date','Payment date','Amount','Frequency'];
 const heading=leaves.filter(e=>/^Dividend payout history$/i.test(text(e)));diag.history_heading_count=heading.length;
 const events=[];const seen=new Set();
 const accept=vs=>{if(vs.length!==5||!date.test(vs[0])||!vs.slice(1,3).every(v=>date.test(v)||missing.test(v))||!(number.test(vs[3])||missing.test(vs[3]))||!((/^(Annual|Quarterly|Monthly|Semiannual|Semi-annual|Special|Other|Irregular|One-time|Biannual|Interim|Final)$/i.test(vs[4])||/^[A-Za-z][A-Za-z -]{0,39}$/.test(vs[4]))||missing.test(vs[4]))){diag.event_rejections++;return;}const k=JSON.stringify(vs);if(seen.has(k))return;seen.add(k);events.push({ex_dividend_date:vs[0],record_date:vs[1],payment_date:vs[2],amount_display:vs[3],frequency:vs[4],precision:'DISPLAY_ONLY',authorization:'NONE'});};
 if(heading.length===1){const h=heading[0],hy=box(h).bottom;
  // Native / ARIA table only if exactly the five observed headers exist.
  for(const t of root.querySelectorAll('table,[role=table],[role=grid]')){if(!vis(t)||box(t).top<hy-5)continue;const rows=[...t.querySelectorAll('tr,[role=row]')].filter(vis);let active=false;for(const r of rows){if(r.closest('table,[role=table],[role=grid]')!==t)continue;const cc=[...r.querySelectorAll('td,th,[role=cell],[role=columnheader],[role=gridcell]')].filter(c=>ok(c)&&c.closest('tr,[role=row]')===r);const v=cc.map(text);if(v.join('|').toLowerCase()===fields.join('|').toLowerCase()){active=true;continue;}if(active){diag.event_candidates++;accept(v);}}}
  // Live COMI history uses a five-cell header and repeated five-cell sibling rows.
  // Find exact header content, accept only aligned siblings under the same parent.
  const structuralHeaders=all.filter(e=>vis(e)&&e.children.length===5&&[...e.children].map(text).join('|').toLowerCase()===fields.join('|').toLowerCase()&&box(e).top>=hy-5);
  if(structuralHeaders.length===1){const hd=structuralHeaders[0];for(let r=hd.nextElementSibling;r;r=r.nextElementSibling){if(!vis(r)||r.children.length!==5||r.querySelector('[class*="lockButton-"],[title*="Upgrade to get full access"]'))continue;const cc=[...r.children];if(!cc.every(ok))continue;const vs=cc.map(text);if(!date.test(vs[0]))continue;diag.event_candidates++;accept(vs);} }
  diag.structural_history_headers=structuralHeaders.length;
  // CSS layout: locate a unique rendered header band, then align leaf text in its bounded enclosing history region.
  const headerSets=fields.map(f=>leaves.filter(e=>text(e).toLowerCase()===f.toLowerCase()&&box(e).top>=hy-5));
  const bands=headerSets[0].map(e=>{const y=box(e).top;return headerSets.map(a=>a.filter(x=>Math.abs(box(x).top-y)<=10))}).filter(a=>a.every(x=>x.length===1)).map(a=>a.map(x=>x[0]));
  if(bands.length===1){const hs=bands[0],rs=hs.map(box);let area=hs[0].parentElement;while(area&&!hs.every(e=>area.contains(e)))area=area.parentElement;
   // Climb only until there are dated records; stop before leaving the history section.
   for(let i=0;area&&i<6;i++,area=area.parentElement){const nodes=leaves.filter(e=>area.contains(e)&&box(e).top>Math.max(...rs.map(r=>r.bottom))+1);if(!nodes.some(e=>date.test(text(e))))continue;
    const groups=[];for(const e of nodes){const r=box(e),v=text(e);if(!(date.test(v)||number.test(v)||missing.test(v)||/^(Annual|Quarterly|Monthly|Semiannual|Semi-annual|Special|Other|Irregular|One-time|Biannual|Interim|Final)$/i.test(v)))continue;let g=groups.find(g=>Math.abs(g.y-r.top)<=8);if(!g){g={y:r.top,cells:[]};groups.push(g)}g.cells.push({v,r});}
    for(const g of groups){if(!g.cells.some(c=>date.test(c.v)))continue;const slots=fields.map(()=>[]);for(const c of g.cells){const distances=rs.map(r=>Math.min(Math.abs(r.left-c.r.left),Math.abs(r.right-c.r.right)));const i=distances.indexOf(Math.min(...distances));const spacing=Math.min(i?rs[i].left-rs[i-1].left:Infinity,i<4?rs[i+1].left-rs[i].left:Infinity);if(distances[i]<=Math.min(100,spacing*.42))slots[i].push(c.v);}
     diag.event_candidates++;if(slots.every(a=>a.length===1))accept(slots.map(a=>a[0]));else diag.event_rejections++;}
    break;
   }
  }
  diag.geometry_header_bands=bands.length;
 }
 return {summary,dividend_events:events,diagnostics:diag};
})
