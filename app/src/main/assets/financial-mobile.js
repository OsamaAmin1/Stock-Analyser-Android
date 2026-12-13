// R40 mobile adaptation of recovered R24 acquisition_r4/adapters/financial_structure.js.
// Visible, structurally aligned statement cells only; no hidden values, no accounting admission.
// Separate candidate: not a replacement or re-lock of the desktop parser.
(function(category,supplemental=false){
 const clean=s=>String(s??"").replace(/[\u200e\u200f\u202a-\u202e\u2066-\u2069]/g,"").replace(/\s+/g," ").trim();
 const pref=(e,p)=>!!e&&[...e.classList].some(c=>c.startsWith(p+"-"));
 const own=(e,p)=>e?[...e.children].filter(x=>pref(x,p)):[];
 const desc=(e,p)=>[...e.querySelectorAll('[class*="'+p+'-"]')].filter(x=>pref(x,p));
 const absent=e=>!e||!!e.closest('[hidden],[aria-hidden=true],[inert],script,style,template,noscript,form,[role=dialog],[contenteditable=true]');
 const vis=e=>{if(absent(e)||getComputedStyle(e).visibility!=="visible")return false;for(let a=e;a;a=a.parentElement){const c=getComputedStyle(a);if(c.display==="none"||c.opacity==="0"||c.contentVisibility==="hidden")return false;}return true;};
 const rendered=e=>vis(e)&&e.getClientRects().length>0;
 const shown=e=>{if(!vis(e))return false;try{const r=document.createRange();r.selectNodeContents(e);return [...r.getClientRects()].some(b=>b.width>0&&b.height>0)}catch{return false}};
 const text=e=>clean(e?.innerText), meta=e=>clean(e?.textContent), unique=a=>a.length===1?a[0]:null;
 const locked=e=>pref(e,"lockButton")||desc(e,"lockButton").length>0||!!e.querySelector('[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]');
 const bounds=e=>pref(e,"tableWrap")||pref(e,"table");
 const inside=(e,t)=>{let a=e.parentElement;while(a&&a!==t){if(bounds(a))return false;a=a.parentElement}return a===t};
 const period=p=>supplemental&&/^(?:Q[1-4]|H[12])\s+\d{2}$/i.test(p.label)||/^(?:\d{4}|(?:Q[1-4]|H[12])(?:\s*(?:['’]\d{2}|\d{4}))?|\d{4}\s*(?:Q[1-4]|H[12])|TTM|Current)$/i.test(p.label);
 const num=s=>{const m=clean(s).replace(/−/g,"-").match(/^([+-]?(?:\d+(?:\.\d+)?|\.\d+))\s*([KMBT%×]?)$/);if(!m)return null;const exponent={K:3,M:6,B:9,T:12}[m[2]]||0;let [whole,frac=""]=m[1].replace(/^[+-]/,"").split(".");let digits=(whole||"0")+frac,pos=(whole||"0").length+exponent;let scaled=pos>=digits.length?digits+"0".repeat(pos-digits.length):pos>0?digits.slice(0,pos)+"."+digits.slice(pos):"0."+"0".repeat(-pos)+digits;scaled=scaled.replace(/^0+(?=\d)/,"");return {decimal_text:(m[1].startsWith("-")?"-":"")+scaled,display_suffix:m[2]||null,display_decimal_places:frac.length,scale_exponent:exponent,precision:"DISPLAY_ONLY"}};
 const selected=e=>["aria-selected","aria-checked","aria-pressed"].some(a=>e.getAttribute(a)==="true")||e.getAttribute("data-state")==="active";
 function earningsHeading(t){let a=t;for(let i=0;i<9&&a;i++,a=a.parentElement){for(let p=a.previousElementSibling;p;p=p.previousElementSibling){if(!pref(p,"heading"))continue;const label=meta(unique(own(p,"title")));if(!/^(EPS|Revenue)$/i.test(label))return null;const cs=[...p.querySelectorAll('[role=radio],[role=tab],button')].filter(e=>vis(e)&&selected(e)&&/^(Annual|Quarterly)$/i.test(meta(e)));return {section:"earnings-"+label.toLowerCase(),selected_period:cs.length===1?meta(cs[0]):null}}}return null}
 function header(t){const hh=[];for(const v of desc(t,"values")){if(!inside(v,t)||v.closest("[data-name]")||!vis(v))continue;const cells=own(v,"container");if(cells.length<2||cells.length>150)continue;if(![...v.parentElement.querySelectorAll("span,div")].some(x=>meta(x)==="Metrics"&&vis(x)))continue;const pp=cells.map(c=>{const w=unique(own(c,"wrap"));return {label:meta(unique(own(w,"value"))||unique(w?[...w.children].filter(x=>x.tagName==="BUTTON"):[])),reporting_period:meta(unique(own(w,"subvalue")))}});if(pp.some(p=>!period(p))||new Set(pp.map(p=>JSON.stringify(p))).size!==pp.length)continue;hh.push({v,pp})}return hh}
 const candidates=[...document.querySelectorAll('[class*="tableWrap-"],[class*="table-"]')].filter(t=>bounds(t)&&!absent(t)&&t.querySelector("[data-name]")&&t.closest('main,[role=main],.js-financials-block-init-ssr'));
 const tables=[],diagnostics={candidate_tables:candidates.length,rejected_tables:[],rejected_rows:[],limit_reached:candidates.length>20};
 for(const [ti,t] of candidates.slice(0,20).entries()){
  if(!rendered(t)&&!desc(t,"value").some(shown)){diagnostics.rejected_tables.push({index:ti,reason:"TABLE_NOT_RENDERED"});continue;}
  const hh=header(t);if(hh.length!==1){diagnostics.rejected_tables.push({index:ti,reason:"HEADER_MISSING_OR_AMBIGUOUS",header_candidates:hh.length});continue}
  const {v:h,pp:periods}=hh[0],shared=[...h.classList].filter(c=>c.startsWith("values-"));
  const currency=[...new Set(desc(h.parentElement,"description").filter(vis).map(meta).filter(x=>/^Currency: [A-Z]{3}$/.test(x)))];
  const dividend=category==="dividends"&&[...t.querySelectorAll("[data-name]")].some(r=>/^(Dividends per share \(FY\)|Dividend yield \(FY\) %|Payout ratio \(FY\) %)$/i.test(clean(r.getAttribute("data-name"))));
  const eh=pref(t,"tableWrap")||dividend?null:earningsHeading(t);
  if(!pref(t,"tableWrap")&&!eh&&!dividend){diagnostics.rejected_tables.push({index:ti,reason:"EARNINGS_SECTION_UNRESOLVED"});continue}
  const rr=[...t.querySelectorAll("[data-name]")].filter(r=>inside(r,t)&&(rendered(r)||!absent(r)&&(desc(r,"value").some(shown)||desc(r,"titleText").some(shown)||desc(r,"lockButton").some(rendered))));if(rr.length>500)diagnostics.limit_reached=true;
  let rejected=0;const rows=[];
  for(const row of rr.slice(0,500)){
   const metric=clean(row.getAttribute("data-name")),vv=own(row,"values").filter(v=>vis(v)&&shared.some(c=>v.classList.contains(c))),cs=vv.length===1?own(vv[0],"container"):[];
   if(!metric||cs.length!==periods.length){rejected++;diagnostics.rejected_rows.push({table_index:ti,reason:"ROW_HEADER_ALIGNMENT",expected:periods.length,actual:cs.length});continue}
   const cells=cs.map((c,i)=>{const base={column_index:i,period:periods[i].label,reporting_period:periods[i].reporting_period,raw_value:null,raw_change:null,status:"UNAVAILABLE",display_number:null};if(locked(c))return {...base,status:"LOCKED"};if(!vis(c))return base;const w=unique(own(c,"wrap"));if(!vis(w))return base;const v=text(unique(own(w,"value").filter(shown)));if(!unique(own(w,"value").filter(shown)))return base;if(!v||/^(?:—|–|-|N\/A)$/i.test(v))return {...base,raw_value:v,status:"MISSING"};const number=num(v);if(!number)return {...base,raw_value:v,status:"UNRECOGNIZED_FORMAT"};const change=text(unique(own(w,"change").filter(shown)));return {...base,raw_value:v,raw_change:/^[+−-]?(?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d+)?%$/.test(change)?change:null,status:"DISPLAYED",display_number:number}});
   rows.push({metric,metric_role:eh?({Reported:"REPORTED",Estimate:"ESTIMATE",Surprise:"SURPRISE"}[metric]||"UNCLASSIFIED"):"STATEMENT_METRIC",cells});
  }
  if(rows.length)tables.push({kind:eh?"direct_css_earnings":"direct_css_statement",section:eh?eh.section:dividend?"dividend-metrics":"statement",selected_period:eh?.selected_period??null,currency_label:currency.length===1?currency[0]:null,periods,rows,rejected_row_count:rejected,coverage_claim:"none",authorization:"NONE"});
 }
 const direct_tables=tables;
 const numerical_values_observed=tables.some(t=>t.rows.some(r=>r.cells.some(c=>c.status==="DISPLAYED")));
 const controls=[...document.querySelectorAll('main [role=tab],main [role=radio],main button,.js-financials-block-init-ssr button')].filter(e=>rendered(e)&&/^(Annual|Yearly|FY)$/i.test(text(e)));
 // No clicking period controls in this bounded mobile candidate. Preserve what was actually displayed.
 const annual_selected=controls.length===1&&selected(controls[0]);
 const layout_evidence={text_cells:[]};
 if(category==="dividends"){
  const wanted=/^(?:No dividends|[A-Z0-9]+ has never paid dividends(?: and has no current plans to do so)?\.?)$/i;
  layout_evidence.text_cells=[...document.querySelectorAll('main div,main span,main p,.js-financials-block-init-ssr div')].filter(e=>e.children.length===0&&shown(e)&&wanted.test(text(e))).slice(0,20).map(e=>({text:text(e)}));
 }
 // R41C: read-only auxiliary evidence; independent of primary parsing and host readiness.
 let financial_extras={summary:{},dividend_events:[],diagnostics:{mobile_auxiliary_scope:"not_observed",release:"R41C.3",coverage:"partial_unverified"}};
 try{
  if(category==="dividends"||category==="earnings"){
   const readExtras=// Targeted visible dividend and earnings auxiliary datasets. No requests or hidden data.
(function financialExtras(root,category){
 const empty={summary:{},dividend_events:[],diagnostics:{}};
 if(!['dividends','earnings'].includes(category))return empty;
 const clean=s=>String(s??'').replace(/[\u200e\u200f\u202a-\u202e\u2066-\u2069]/g,'').replace(/\s+/g,' ').trim();
 const hidden='[hidden],[aria-hidden=true],[inert],script,style,template,noscript,form,[role=dialog],nav,footer';
 const vis=e=>{if(!e||e.closest(hidden)||getComputedStyle(e).visibility!=='visible')return false;for(let a=e;a;a=a.parentElement){const c=getComputedStyle(a);if(c.display==='none'||c.opacity==='0'||c.contentVisibility==='hidden')return false;}return true;};
 const pref=(e,p)=>!!e&&[...e.classList].some(c=>c.startsWith(p+'-'));
 const box=e=>{try{const r=root.createRange();r.selectNodeContents(e);return r.getBoundingClientRect()}catch{return e.getBoundingClientRect()}};
 const text=e=>clean(e?.innerText);const ok=e=>vis(e)&&!e.closest('[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]')&&!e.querySelector('[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]')&&box(e).width>0&&box(e).height>0;
 const scopes=[root.querySelector('main,[role=main]'),root.querySelector('.js-financials-block-init-ssr')?.parentElement].filter(Boolean);
 if(!scopes.length)return {...empty,diagnostics:{scope:'financial_scope_not_found'}};
 const roots=[...new Set(scopes)].filter(e=>!scopes.some(x=>x!==e&&x.contains(e)));
 // The provider may render financial content in a sibling of main; search visible leaves only.
 const all=[];let limit=false;
 for(const s of roots){for(const e of s.querySelectorAll('div,span,p,h1,h2,h3,h4,th,td,time,a,[role=columnheader]')){if(all.length>=12000){limit=true;break;}all.push(e);}if(limit)break;}
 const labels=category==='dividends'?{'Last ex-dividend date':'last_ex_dividend_date','Last payment date':'last_payment_date','Dividend amount':'dividend_amount','Dividend yield TTM':'dividend_yield_ttm'}:{'Next report date':'next_report_date','Report period':'report_period','EPS estimate':'eps_estimate','Revenue estimate':'revenue_estimate'};
 const summary={},diag={summary_conflicts:[],event_rejections:0,event_candidates:0,history_heading_count:0,date_attribute_observations:[],summary_unresolved:[],scan_limit_reached:limit,scope:'rendered_financial_region'};
 const date=/^(?:≈\s*)?(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{1,2},?\s+\d{4}$/i;
 const number=/^[+−-]?(?:\d+(?:\.\d+)?|\.\d+)\s*(?:[KMBT%])?(?:\s+[A-Z]{3})?$/;
 const missing=/^(?:—|–|-|N\/A)$/i;
 const valid=(k,v)=>missing.test(v)||(/date$/.test(k)?date.test(v):k==='report_period'?/^(?:Q[1-4]|H[12])\s+\d{4}$|^\d{4}$/.test(v):number.test(v));
 const relevant=v=>Object.hasOwn(labels,v)||/^(?:Dividend payout history|Ex-dividend date|Record date|Payment date|Amount|Frequency)$/i.test(v)||date.test(v)||number.test(v)||missing.test(v)||/^(Annual|Quarterly|Monthly|Semiannual|Semi-annual|Special|Other|Irregular|One-time|Biannual|Interim|Final)$/i.test(v);
 const leaves=all.filter(e=>e.children.length===0&&relevant(clean(e.textContent))&&ok(e));
 for(const [label,key] of Object.entries(labels)){
  const hits=leaves.filter(e=>text(e)===label);const vals=[];const dateEvidence=[];
  for(const e of hits){let p=e.parentElement;for(let i=0;p&&i<4;i++,p=p.parentElement){if(!roots.some(s=>s.contains(p))||!vis(p)||p.closest('[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]')||p.querySelector('[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]'))break;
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
 const accept=vs=>{if(vs.length!==5||!date.test(vs[0])||!vs.slice(1,3).every(v=>date.test(v)||missing.test(v))||!(number.test(vs[3])||missing.test(vs[3]))||!((/^(Annual|Quarterly|Monthly|Semiannual|Semi-annual|Special|Other|Irregular|One-time|Biannual|Interim|Final)$/i.test(vs[4])||/^[A-Za-z][A-Za-z -]{0,39}$/.test(vs[4]))||missing.test(vs[4]))){diag.event_rejections++;return;}const k=JSON.stringify(vs);if(seen.has(k)){diag.identical_event_observations=(diag.identical_event_observations||0)+1;return;}seen.add(k);events.push({ex_dividend_date:vs[0],record_date:vs[1],payment_date:vs[2],amount_display:vs[3],frequency:vs[4],precision:'DISPLAY_ONLY',authorization:'NONE'});};
 diag.history_parser_revision='R41C.3';diag.history_methods={native:0,structural:0,geometry:0};diag.history_row_scan_limit=false;
 if(heading.length===1){
  const h=heading[0],hy=box(h).bottom,fieldKey=fields.join('|').toLowerCase();
  const following=(a,b)=>!!(a.compareDocumentPosition(b)&Node.DOCUMENT_POSITION_FOLLOWING);
  const restriction='[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]';
  const historyRoot=roots.find(s=>s.contains(h));
  const structuralHeaders=all.filter(e=>historyRoot?.contains(e)&&e.children.length===5&&[...e.children].map(c=>clean(c.textContent)).join('|').toLowerCase()===fieldKey&&vis(e)&&[...e.children].every(ok)&&following(h,e)&&box(e).top>=hy-5);
  diag.structural_history_headers=structuralHeaders.length;
  const headerSets=fields.map(f=>leaves.filter(e=>historyRoot?.contains(e)&&text(e).toLowerCase()===f.toLowerCase()&&following(h,e)&&box(e).top>=hy-5));
  const bands=headerSets[0].map(e=>{const y=box(e).top;return headerSets.map(a=>a.filter(x=>Math.abs(box(x).top-y)<=10))}).filter(a=>a.every(x=>x.length===1)).map(a=>a.map(x=>x[0]));
  diag.geometry_header_bands=bands.length;
  const covered=new Set();
  const common=es=>{let r=es[0];while(r&&!es.every(e=>r.contains(e)))r=r.parentElement;return r;};
  const nativeHeaders=historyRoot?[...historyRoot.querySelectorAll('tr,[role=row]')].filter(r=>vis(r)&&following(h,r)&&[...r.querySelectorAll('td,th,[role=cell],[role=columnheader],[role=gridcell]')].filter(c=>ok(c)&&c.closest('tr,[role=row]')===r).map(text).join('|').toLowerCase()===fieldKey):[];
  diag.native_history_headers=nativeHeaders.length;
  // Multiple distinct header sets are ambiguous. A native header may also be the structural or geometry header.
  let anchor=nativeHeaders.length===1?nativeHeaders[0]:structuralHeaders.length===1?structuralHeaders[0]:bands.length===1?common(bands[0]):null;
  if(nativeHeaders.length>1||structuralHeaders.length>1||bands.length>1||!anchor||!historyRoot?.contains(anchor)||anchor.contains(h)){diag.history_scope='header_unresolved';}
  else{
   const compatible=x=>!x||anchor.contains(x)||x.contains(anchor);
   if(!compatible(structuralHeaders[0])||!compatible(nativeHeaders[0])||!(bands.length===0||bands[0].every(e=>anchor.contains(e)))){diag.history_scope='header_conflict';}
   else{
    // Scope to the table or highest header wrapper that does not contain the history heading.
    // A generic data-name attribute is neither a section boundary nor an access restriction.
    let area=anchor.closest('table,[role=table],[role=grid]');
    if(!area){area=anchor;while(area.parentElement&&historyRoot.contains(area.parentElement)&&!area.parentElement.contains(h))area=area.parentElement;if(area===anchor)area=anchor.parentElement;}
    const boundary=[...area.querySelectorAll('h1,h2,h3,h4,h5,h6,[role=heading],table,[role=table],[role=grid]')].find(e=>vis(e)&&following(anchor,e)&&!anchor.contains(e)&&!e.contains(anchor));
    const inHistory=e=>area.contains(e)&&following(anchor,e)&&!anchor.contains(e)&&(!boundary||following(e,boundary)&&!e.contains(boundary))&&!e.closest(restriction);
    diag.history_scope='unique_heading_and_header';diag.history_boundary=boundary?'next_section':'history_container_end';
    diag.history_structure={container_tag:area.tagName,header_tag:anchor.tagName,header_parent_tag:anchor.parentElement?.tagName||null,header_depth:(()=>{let n=0;for(let e=anchor;e&&e!==area;e=e.parentElement)n++;return n;})(),container_has_data_name:area.hasAttribute('data-name'),boundary_tag:boundary?.tagName||null,structural_rows_with_data_name:0,restricted_or_unrendered_rows:0};
    const add=(r,vs,method)=>{diag.event_candidates++;diag.history_methods[method]++;accept(vs);if(r)covered.add(r);};
    // Native/ARIA path remains independently qualified and traverses every tbody/rowgroup.
    if(nativeHeaders.length===1){
     const table=nativeHeaders[0].closest('table,[role=table],[role=grid]');
     if(table&&historyRoot.contains(table)){
      const rows=[...table.querySelectorAll('tr,[role=row]')].filter(r=>r.closest('table,[role=table],[role=grid]')===table&&inHistory(r)&&vis(r));
      if(rows.length>500)diag.history_row_scan_limit=true;
      for(const r of rows.slice(0,500)){const cc=[...r.querySelectorAll('td,th,[role=cell],[role=columnheader],[role=gridcell]')].filter(c=>ok(c)&&c.closest('tr,[role=row]')===r);const vs=cc.map(text);if(date.test(vs[0]||'')){if(r.querySelector(restriction)||vs.length!==5){covered.add(r);diag.history_structure.restricted_or_unrendered_rows++;continue;}add(r,vs,'native');}}
     }
    }
    // Read every aligned structural row, including nested/split row groups and horizontally offscreen cells.
    if(structuralHeaders.length===1){
     const candidates=all.filter(r=>inHistory(r)&&r.children.length===5&&!covered.has(r)&&vis(r));
     if(candidates.length>500)diag.history_row_scan_limit=true;
     for(const r of candidates.slice(0,500)){if([...covered].some(x=>x.contains(r)||r.contains(x)))continue;const cc=[...r.children];if(!date.test(text(cc[0])))continue;if(r.hasAttribute('data-name')||r.querySelector('[data-name]'))diag.history_structure.structural_rows_with_data_name++;if(!cc.every(ok)||r.querySelector(restriction)){covered.add(r);diag.history_structure.restricted_or_unrendered_rows++;continue;}add(r,cc.map(text),'structural');}
    }
    // Geometry runs even after a partial structural success; only uncovered, visible leaf rows are considered.
    if(bands.length===1){
     const hs=bands[0],rs=hs.map(box),bottom=Math.max(...rs.map(r=>r.bottom));
     // Geometry is meaningful only for five distinct horizontally ordered columns.
     if(rs.every((r,i)=>i===0||r.left>rs[i-1].left+8)){
      const available=leaves.filter(e=>inHistory(e)&&box(e).top>bottom+1&&![...covered].some(r=>r.contains(e)));
      if(available.length>2500)diag.history_row_scan_limit=true;
      const groups=[];for(const e of available.slice(0,2500)){const r=box(e),v=text(e);if(!(date.test(v)||number.test(v)||missing.test(v)||/^(Annual|Quarterly|Monthly|Semiannual|Semi-annual|Special|Other|Irregular|One-time|Biannual|Interim|Final)$/i.test(v)))continue;let g=groups.find(g=>Math.abs(g.y-r.top)<=8);if(!g){g={y:r.top,cells:[]};groups.push(g)}g.cells.push({v,r,e});}
      for(const g of groups){if(!g.cells.some(c=>date.test(c.v)))continue;const slots=fields.map(()=>[]);for(const c of g.cells){const distances=rs.map(r=>Math.min(Math.abs(r.left-c.r.left),Math.abs(r.right-c.r.right)));const i=distances.indexOf(Math.min(...distances));const spacing=Math.min(i?rs[i].left-rs[i-1].left:Infinity,i<4?rs[i+1].left-rs[i].left:Infinity);if(distances[i]<=Math.min(100,spacing*.42))slots[i].push(c.v);}
       diag.event_candidates++;diag.history_methods.geometry++;if(slots.every(a=>a.length===1))accept(slots.map(a=>a[0]));else diag.event_rejections++;}
     }
    }
   }
  }
 }
 return {summary,dividend_events:events,diagnostics:diag};
});
   financial_extras=readExtras(document,category);
   financial_extras.diagnostics={...financial_extras.diagnostics,release:"R41C.3",coverage:"partial_unverified",mobile_auxiliary_scope:"rendered_snapshot_only"};
  }
  const titles={"income-statement":"Financial statements, including revenue, expenses, and profit","balance-sheet":"The company's current financial position","cash-flow":"Operating, investing, and financing activities","dividends":"Company dividend insights"};
  const title=titles[category];
  if(title){
   const restriction='[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]';
   const scope=[...document.querySelectorAll("main,[role=main],.js-financials-block-init-ssr")];
   const hits=[...new Set(scope.flatMap(s=>[...s.querySelectorAll("h1,h2,h3,h4,h5,h6,p,div,span,strong")].slice(0,12000)))].filter(e=>meta(e)===title&&![...e.children].some(c=>meta(c)===title)&&shown(e)&&!e.closest(restriction)&&!e.closest("header,footer,nav"));
   if(hits.length===1){
    const h=hits[0];
    for(let a=h,i=0;i<4&&a.parentElement;i++,a=a.parentElement){
     const parent=a.parentElement;
     if(!scope.some(s=>s.contains(parent))||!vis(parent)||parent.closest(restriction)||parent.querySelector(restriction))break;
     const raw=text(parent);
     if(raw.startsWith(title)&&raw.length>title.length&&raw.length<750){
      const other=[...parent.children].filter(e=>!e.contains(h)&&shown(e));
      if(other.length===1&&text(other[0])===raw.slice(title.length).trim()){
       financial_extras.summary.statement_narrative={label:title,raw_value:text(other[0]),status:"DISPLAYED",precision:"DISPLAY_ONLY"};
       break;
      }
     }
    }
   }
  }
 }catch(e){
  financial_extras={summary:{},dividend_events:[],diagnostics:{release:"R41C.3",coverage:"partial_unverified",mobile_auxiliary_scope:"auxiliary_error",error:String(e?.name||"Error").slice(0,80)}};
 }
 return {direct_tables,diagnostics,annual_selected,layout_evidence,numerical_values_observed,financial_extras};
})
