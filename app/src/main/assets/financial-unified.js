// R43 common read/action adapter. Host verifies origin and destination on each evaluation.
(function(cfg,parse,probe,qualify,supplement){
 const result={revision:'R43',category:cfg.category,view:cfg.view,units:[],diagnostics:{},action:null,coverage:'partial_unverified',authorization:'NONE'};
 const defs={'income-statement':['statement'],'balance-sheet':['statement'],'cash-flow':['statement'],'statistics-and-ratios':['statement'],'dividends':['dividend-metrics'],'earnings':['earnings-eps','earnings-revenue']};
 const ids=defs[cfg.category]||[];const clean=x=>String(x??'').replace(/\s+/g,' ').trim();
 const emit=(unit,state,reason,extra={})=>result.units.push({unit,state,reason,...extra});
 const all=(state,reason)=>{for(const id of ids)emit(id,state,reason);if(cfg.include_auxiliary&&!result.units.some(u=>u.unit==='auxiliary'))emit('auxiliary',state,reason);return result;};
 if(!ids.length||!['annual','quarterly','fiscal'].includes(cfg.view)||(cfg.category==='dividends')!==(cfg.view==='fiscal'))return all('ERROR','invalid_request');
 if(location.pathname.replace(/\/$/,'')!==cfg.expected_path)return all('ERROR','destination_mismatch');
 if(!document.body||document.readyState==='loading')return all('LOADING','document_not_ready');
 const skip='[hidden],[aria-hidden=true],[inert],header,footer,nav,form,[role=dialog],[role=menu],[contenteditable=true],[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]';
 const visible=e=>{if(!e||e.closest(skip)||!e.getClientRects().length||getComputedStyle(e).visibility!=='visible')return false;for(let a=e;a;a=a.parentElement){let s=getComputedStyle(a);if(s.display==='none'||s.opacity==='0'||s.contentVisibility==='hidden')return false;}return true;};
 const safe=e=>visible(e)&&!e.querySelector(skip)&&!e.matches(':disabled,[aria-disabled=true]');
 const pref=(e,p)=>[...e.classList].some(c=>c.startsWith(p+'-'));
 const main=document.querySelector('main,[role=main]'),block=document.querySelector('.js-financials-block-init-ssr');
 const roots=[...new Set([main,block?.parentElement].filter(Boolean))];const scope=roots.filter(e=>!roots.some(x=>x!==e&&x.contains(e)));const query=s=>[...new Set(scope.flatMap(e=>[...e.querySelectorAll(s)]))];
 if(!scope.length)return all('LOADING','document_not_ready');
 const selected=e=>['aria-selected','aria-checked','aria-pressed'].some(a=>e.getAttribute(a)==='true')||e.getAttribute('data-state')==='active';
 const mode=e=>{let a=clean(e.getAttribute('aria-label')||e.innerText);return /^(Annual|Yearly|FY)$/i.test(a)?'annual':/^(Quarterly|FQ)$/i.test(a)?'quarterly':null;};
 const controls=query('button,[role=tab],[role=radio]').filter(e=>safe(e)&&mode(e));
 let p;try{p=probe({category:cfg.category,expected_path:cfg.expected_path},c=>parse(c,true));}catch(e){result.diagnostics.error=String(e.name||'Error');return all('ERROR','probe_exception');}
 const {direct_tables,financial_extras,...diagnostic}=p;result.raw_probe=diagnostic;
 result.diagnostics={parser_status:p.parser_status,parser_diagnostics:p.diagnostics,semantic_table_evidence:p.semantic_table_evidence,metric_wrapper_sample:p.metric_wrapper_sample};
 // Independent auxiliary checkpoint; keep original diagnostics and raw evidence. Read-only earnings fallback.
 let a=financial_extras||null;
 if(cfg.include_auxiliary&&cfg.category==='earnings'&&typeof supplement==='function'){
  try{const extra=supplement({category:cfg.category,view:cfg.view,expected_path:cfg.expected_path,act:false,attempted:[]},parse);if(extra?.summary)a={...(a||{}),summary:{...extra.summary,...(a?.summary||{})}};}catch(e){result.diagnostics.auxiliary_error=String(e.name||'Error');}
 }
 if(cfg.include_auxiliary){const v={summary:a?.summary||{},dividend_events:a?.dividend_events||[]};if(Object.keys(v.summary).length||v.dividend_events.length){emit('auxiliary','AUXILIARY','rendered_auxiliary_observed',{signature:JSON.stringify(v),payload:JSON.stringify({...a,...v})});}else emit('auxiliary','UNAVAILABLE','auxiliary_not_observed');}
 if(['parser_error','probe_error'].includes(p.parser_status))return all('ERROR','parser_exception');
 const tables=Array.isArray(direct_tables)?direct_tables:[];
 const leafNodes=query('p,span,div');const scanLimited=leafNodes.length>12000;
 const explicitNoData=leafNodes.slice(0,12000).filter(e=>!e.children.length&&visible(e)).map(e=>clean(e.innerText)).filter(s=>/^(?:No (?:financial |earnings |revenue |EPS )?data (?:available|to display)|(?:Financial|Earnings|Revenue|EPS) data (?:is |are )?not available|No (?:financial|earnings) information available)[.!]?$/i.test(s));
 result.diagnostics.no_data_evidence=[...new Set(explicitNoData)].slice(0,8);result.diagnostics.scan_limited=scanLimited;
 const scoped=(id)=>{
  if(cfg.view==='fiscal')return {cs:[],target:null,control:'not_required'};
  let cs=controls;
  if(cfg.category==='earnings'){
   const section=id==='earnings-eps'?'EPS':'Revenue';const heads=query('[class*="heading-"]').filter(h=>pref(h,'heading')&&visible(h)&&[...h.children].some(c=>pref(c,'title')&&clean(c.innerText)===section));
   if(heads.length!==1)return {cs:[],target:null,control:heads.length?'ambiguous':'absent'};
   cs=controls.filter(c=>heads[0].contains(c));
  }
  const wanted=cs.filter(c=>mode(c)===cfg.view),opposite=cs.filter(c=>mode(c)!==cfg.view);
  if(wanted.length>1||opposite.length>1||cs.filter(selected).length>1)return {cs,target:null,control:'ambiguous'};
  const target=wanted[0]||null;let uniqueGroup=cfg.category==='earnings';
  if(target&&opposite.length===1&&cfg.category!=='earnings')for(let a=target.parentElement,i=0;a&&i<4;a=a.parentElement,i++){let peers=controls.filter(c=>a.contains(c));if(peers.length===2&&peers.includes(opposite[0])){uniqueGroup=true;break;}if(peers.length>2)break;}
  return {cs,target:uniqueGroup?target:null,control:opposite.some(selected)?'contradictory':uniqueGroup&&target&&selected(target)?'selected':target?'unselected':'absent'};
 };
 for(const id of ids){const c=scoped(id);const ts=tables.filter(t=>t.section===id);let q=ts.length===1?qualify(ts[0],cfg.view,c.control):{ok:false,reason:ts.length?'ambiguous_table':'table_not_observed'};
  if(q.ok){const payload=JSON.stringify(ts[0]);emit(id,q.state,q.reason,{signature:payload,payload,control_evidence:c.control,numeric:q.numeric});continue;}
  const canAct=!!c.target&&!selected(c.target)&&!scanLimited;
  const token=JSON.stringify([cfg.expected_path,id,cfg.view,c.cs.map(e=>[mode(e),selected(e)])]);
  if(canAct){emit(id,'CONTROL_REQUIRED',q.reason,{controlToken:token});if(cfg.action_unit===id&&cfg.action_token===token&&!result.action){try{c.target.scrollIntoView({block:'center',inline:'nearest',behavior:'instant'});if(!safe(c.target)||selected(c.target)||mode(c.target)!==cfg.view||location.pathname.replace(/\/$/,'')!==cfg.expected_path)throw Error('target_changed');c.target.click();result.action={unit:id,status:'dispatched',token};}catch(e){result.action={unit:id,status:'action_error',reason:String(e.name||'Error')};}}}
  else emit(id,'UNAVAILABLE',q.reason==='table_not_observed'&&explicitNoData.length&&ids.length===1?'explicit_no_data_text_observed':c.control==='absent'&&q.reason==='period_mismatch'?'control_absent':q.reason,{control_evidence:c.control});
 }
 return result;
})
