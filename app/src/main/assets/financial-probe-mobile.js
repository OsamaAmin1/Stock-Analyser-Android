// Android host adapter for R24 financial.go / financial_probe.js.
// Data admission is separate. Scope only public rendered financial statement content.
(function(cfg,parse){
 const path=location.pathname.replace(/\/$/,"");
 const envelope={document_path:path,document_ready_state:document.readyState,body_present:!!document.body,parser_status:"not_run",numerical_values_observed:false};
 if(path!==cfg.expected_path)return {...envelope,parser_status:"destination_mismatch"};
 if(!document.body||document.readyState==="loading")return {...envelope,parser_status:"document_loading"};
 const main=document.querySelector('main,[role=main]'),selector='[class*="tableWrap-"],.js-financials-block-init-ssr';
 const scope=main&&(!document.querySelector(selector)||main.querySelector(selector))?main:document.body;
 const excluded='[hidden],[aria-hidden=true],[inert],header,footer,nav,[role=navigation],[role=menu],[role=dialog],form,script,style,template,noscript,svg,canvas,input,textarea,select,[contenteditable=true]';
 const marker='[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]';
 const visible=e=>{if(!e||e.closest(excluded))return false;for(let a=e;a;a=a.parentElement){let c=getComputedStyle(a);if(c.display==="none"||c.opacity==="0"||c.contentVisibility==="hidden")return false;}return getComputedStyle(e).visibility==="visible"&&e.getClientRects().length>0;};
 const isLocked=e=>{for(let a=e;a&&a!==scope;a=a.parentElement){if(a.matches(marker))return true;if([...a.classList].some(c=>c.startsWith("container-"))&&a.parentElement&&[...a.parentElement.classList].some(c=>c.startsWith("values-"))&&a.querySelector(marker))return true;}return false;};
 const txt=e=>String(e.innerText||"").replace(/\s+/g," ").trim().slice(0,180);
 const counters={main_present:!!main,viewport_width:window.innerWidth,viewport_height:window.innerHeight,financial_wrappers:scope.querySelectorAll(selector).length,metric_wrappers:scope.querySelectorAll("[data-name]").length,semantic_tables:scope.querySelectorAll('table,[role=table],[role=grid],[role=treegrid]').length};
 const result={...envelope,counters,parser_status:"observed_empty"};
 try{
  const p=parse(cfg.category);Object.assign(result,p);result.parser_status=p.numerical_values_observed?"displayed_cells_observed":"no_displayed_cells";
 }catch(e){result.parser_status="parser_error";result.parser_error=String(e?.name||"Error").slice(0,80);}
 // Preserve a bounded structural diagnostic even if direct CSS parsing failed.
 // Native tables retain only explicitly visible unlocked cells; no inferred period bindings.
 const semantic='table,[role=table],[role=grid],[role=treegrid]';
 const roots=[...scope.querySelectorAll(semantic)].filter(t=>visible(t)&&!!t.closest(selector));
 result.semantic_table_evidence=roots.slice(0,8).map(t=>{
   const rows=[...t.querySelectorAll('tr,[role=row]')].filter(r=>visible(r)&&r.closest(semantic)===t);
   return {row_count_observed:rows.length,truncated:rows.length>30,rows:rows.slice(0,30).map(r=>[...r.querySelectorAll('td,th,[role=cell],[role=gridcell],[role=columnheader],[role=rowheader]')].filter(c=>visible(c)&&!isLocked(c)&&c.closest('tr,[role=row]')===r).slice(0,20).map(c=>({role:c.getAttribute("role")||c.tagName,text:txt(c)}))),qualification:"unqualified_layout_only"};
 });
 const sample=[...scope.querySelectorAll('[data-name]')].filter(e=>!e.closest(excluded)&&!isLocked(e)).slice(0,12);
 result.metric_wrapper_sample=sample.map(e=>({label:String(e.getAttribute("data-name")||"").slice(0,120),rendered:visible(e),value_wrappers:e.querySelectorAll('[class*="value-"]').length}));
 return result;
})
