// R40 mobile adaptation of recovered R24 acquisition_r4/adapters/financial_structure.js.
// Visible, structurally aligned statement cells only; no hidden values, no accounting admission.
// Separate candidate: not a replacement or re-lock of the desktop parser.
(function(category){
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
 const period=p=>/^(?:\d{4}|(?:Q[1-4]|H[12])(?:\s*(?:['’]\d{2}|\d{4}))?|\d{4}\s*(?:Q[1-4]|H[12])|TTM|Current)$/i.test(p.label);
 const num=s=>{const m=clean(s).replace(/−/g,"-").match(/^([+-]?(?:(?:\d{1,3}(?:,\d{3})+|\d+)(?:\.\d+)?|\.\d+))\s*([KMBT%×]?)$/);if(!m)return null;const exponent={K:3,M:6,B:9,T:12}[m[2]]||0;let [whole,frac=""]=m[1].replace(/^[+-]/,"").replace(/,/g,"").split(".");let digits=(whole||"0")+frac,pos=(whole||"0").length+exponent;let scaled=pos>=digits.length?digits+"0".repeat(pos-digits.length):pos>0?digits.slice(0,pos)+"."+digits.slice(pos):"0."+"0".repeat(-pos)+digits;scaled=scaled.replace(/^0+(?=\d)/,"");return {decimal_text:(m[1].startsWith("-")?"-":"")+scaled,display_suffix:m[2]||null,display_decimal_places:frac.length,scale_exponent:exponent,precision:"DISPLAY_ONLY"}};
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
   const cells=cs.map((c,i)=>{const base={column_index:i,period:periods[i].label,reporting_period:periods[i].reporting_period,raw_value:null,raw_change:null,status:"UNAVAILABLE",display_number:null};if(locked(c))return {...base,status:"LOCKED"};if(!vis(c))return base;const w=unique(own(c,"wrap"));if(!vis(w))return base;const v=text(unique(own(w,"value").filter(shown)));if(!unique(own(w,"value").filter(shown)))return base;if(!v||/^(?:—|–|-|N\/A)$/i.test(v))return {...base,raw_value:v,status:"MISSING"};const number=num(v);if(!number)return {...base,raw_value:v,status:"UNRECOGNIZED_FORMAT"};const change=text(unique(own(w,"change").filter(shown)));return {...base,raw_value:v,raw_change:num(change)?.display_suffix==="%"?change:null,status:"DISPLAYED",display_number:number}});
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
 return {direct_tables,diagnostics,annual_selected,layout_evidence,numerical_values_observed,financial_extras:{summary:{},dividend_events:[],diagnostics:{mobile_auxiliary_scope:"not_acquired"}}};
})
