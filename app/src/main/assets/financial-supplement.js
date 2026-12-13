// R42.1: bounded correction of observed R42 control and duplicate-view defects.
(function(cfg,parse){
 const out={revision:'R42.1',category:cfg.category,requested_view:cfg.view,coverage:'partial_unverified',authorization:'NONE',action:null,action_key:null,control_evidence:[],no_data_evidence:[],summary:{},tables:[],view_verified:false};
 if(cfg.category==='dividends')return {...out,status:'excluded'};
 if(location.pathname.replace(/\/$/,'')!==cfg.expected_path||!document.body||document.readyState==='loading')return {...out,status:'destination_or_document_unverified'};
 const clean=s=>String(s??'').replace(/\s+/g,' ').trim();
 const forbidden='[hidden],[aria-hidden=true],[inert],header,footer,nav,form,[role=dialog],[contenteditable=true],[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]';
 const visible=e=>{if(!e||e.closest(forbidden)||getComputedStyle(e).visibility!=='visible'||!e.getClientRects().length)return false;for(let a=e;a;a=a.parentElement){const s=getComputedStyle(a);if(s.display==='none'||s.opacity==='0'||s.contentVisibility==='hidden')return false;}return true;};
 const safe=e=>visible(e)&&!e.querySelector(forbidden)&&!e.matches(':disabled,[aria-disabled=true]');
 const text=e=>clean(e?.innerText);
 const main=document.querySelector('main,[role=main]'),block=document.querySelector('.js-financials-block-init-ssr');
 const root=block&&main&&!main.contains(block)?block.parentElement:main||block?.parentElement;
 if(!root)return {...out,status:'financial_scope_unverified'};
 const nodes=[...root.querySelectorAll('p,span,div,time')];
 const limit=nodes.length>12000;out.scan_limit_reached=limit;
 const leaves=nodes.slice(0,12000).filter(e=>!e.children.length&&visible(e));
 const none=/^(?:No (?:financial |earnings |revenue |EPS )?data (?:available|to display)|(?:Financial|Earnings|Revenue|EPS) data (?:is |are )?not available|No (?:financial|earnings) information available)[.!]?$/i;
 out.no_data_evidence=[...new Set(leaves.map(text).filter(v=>none.test(v)))].slice(0,8);
 const p=parse(cfg.category,true);out.tables=p.direct_tables||[];out.summary=p.financial_extras?.summary||{};
 // Read exact named tiles only, including explicitly missing values. No estimate inferred from historical tables.
 if(cfg.category==='earnings'){
  const labels={'Next report date':'next_report_date','Report period':'report_period','EPS estimate':'eps_estimate','Revenue estimate':'revenue_estimate'};
  for(const [label,key] of Object.entries(labels)){
   if(out.summary[key]||p.financial_extras?.diagnostics?.summary_conflicts?.includes(key)||limit)continue;
   const observations=[];
   for(const e of leaves.filter(x=>text(x)===label))for(let a=e.parentElement,i=0;a&&a!==root&&i<4;a=a.parentElement,i++){
    if(!safe(a))break;
    if(leaves.filter(x=>a.contains(x)&&Object.hasOwn(labels,text(x))).length!==1)break;
    const raw=clean(text(a).slice(label.length));
    const isMissing=/^(?:—|–|-|N\/A|Not available)$/i.test(raw);
    const isValid=key.endsWith('estimate')?/^[+−-]?(?:\d{1,3}(?:,\d{3})+|\d+|\.\d+)(?:\.\d+)?\s*[KMBT]?(?:\s*[A-Z]{3})?$/.test(raw):key==='report_period'?/^(?:Q[1-4]|H[12])\s+\d{4}$/.test(raw):/^(?:[≈~]\s*)?(?:[A-Za-z]{3,9}\s+\d{1,2},?\s+\d{4}|\d{4}-\d{2}-\d{2})$/.test(raw);
    if(text(a).startsWith(label)&&(isMissing||isValid)){observations.push(raw);break;}
   }
   const u=[...new Set(observations)];if(u.length===1)out.summary[key]={label,raw_value:u[0],status:/^(?:—|–|-|N\/A|Not available)$/i.test(u[0])?'MISSING':'DISPLAYED',precision:'DISPLAY_ONLY',...(/date$/.test(key)?{approximate:/^[≈~]/.test(u[0])}:{})};
  }
 }
 const selected=e=>['aria-selected','aria-checked','aria-pressed'].some(a=>e.getAttribute(a)==='true')||e.getAttribute('data-state')==='active';
 const label=e=>clean(e.getAttribute('aria-label')||text(e));
 const controls=[...root.querySelectorAll('button,[role=tab],[role=radio]')].filter(e=>safe(e)&&/^(Annual|Yearly|FY|Quarterly|FQ)$/i.test(label(e))); 
 const annual=e=>/^(Annual|Yearly|FY)$/i.test(label(e)),quarter=e=>/^(Quarterly|FQ)$/i.test(label(e));
 const quarterlyPeriod=x=>/(?:^|\s)Q[1-4](?:\s|$|['’])/i.test(x.label)||/(?:^|\s)Q[1-4](?:\s|$|['’])/i.test(x.reporting_period);
 const wanted=cfg.view==='quarterly'?quarter:annual;
 out.control_evidence=controls.map(e=>({label:label(e),selected:selected(e)})).slice(0,20);
 // R24 PC acquisition used explicit EPS/Revenue heading scopes. Do not require both controls before acting on one.
 const targets=[];
 for(const e of controls.filter(wanted)){
  let a=e.parentElement;for(let i=0;a&&a!==root&&i<4;i++,a=a.parentElement){const peers=controls.filter(x=>a.contains(x));if(peers.length===2&&peers.some(annual)&&peers.some(quarter)){targets.push(e);break;}if(peers.length>2)break;}
 }
 const currentTables=out.tables.filter(t=>t.rows?.some(r=>r.cells?.some(c=>c.status==='DISPLAYED')));
 const matches=t=>cfg.view==='quarterly'?t.periods.some(quarterlyPeriod)&&!t.periods.some(x=>/^\d{4}$/.test(x.label)&&!quarterlyPeriod(x)):t.periods.some(x=>/^\d{4}$/.test(x.label))&&!t.periods.some(quarterlyPeriod);
 const attempted=cfg.attempted||[];
 // One retry for the live failed statistics transition, after the first ordinary click. No infinite polling actions.
 const actionFor=(e,key,retry)=>{if(!cfg.act||limit||!e||selected(e))return false;const k=!attempted.includes(key)?key:retry&&!attempted.includes(key+':retry')?key+':retry':null;if(!k)return false;if(k.endsWith(':retry')||cfg.category==='earnings')e.scrollIntoView({block:'center',inline:'nearest',behavior:'instant'});out.action_key=k;e.click();out.action='period_control_clicked';return true;};
 if(cfg.category==='earnings'){
  const pref=(e,p)=>[...e.classList].some(c=>c.startsWith(p+'-'));
  const sections=['EPS','Revenue'];const verified=[];let all=true;
  out.section_evidence=sections.map(section=>{
   const heads=[...root.querySelectorAll('[class*="heading-"]')].filter(h=>pref(h,'heading')&&visible(h)&&[...h.children].some(c=>pref(c,'title')&&text(c)===section));
   const cs=heads.length===1?controls.filter(e=>heads[0].contains(e)&&wanted(e)):[];
   const t=currentTables.filter(t=>t.section==='earnings-'+section.toLowerCase());
   const ok=cs.length===1&&selected(cs[0])&&t.length===1&&matches(t[0])&&t[0].selected_period?.toLowerCase()===cfg.view;
   if(ok)verified.push(t[0]);else all=false;
   if(!ok&&!out.action&&cs.length===1)actionFor(cs[0],'period:'+section.toLowerCase(),false);
   return {section,heading_count:heads.length,target_count:cs.length,selected:cs.length===1&&selected(cs[0]),table_verified:ok};
  });
  out.view_verified=all;out.tables=verified;out.partial_sections_observed=!all&&verified.length>0;
  return {...out,status:out.action?'transition_requested':all?'view_observed':verified.length?'partial_sections_observed':out.no_data_evidence.length&&!currentTables.length?'explicit_no_data_observed':'period_unverified'};
 }
 out.view_verified=currentTables.length>=1&&currentTables.every(matches)&&targets.length===1&&targets.every(selected);
 if(!out.view_verified){
  if(targets.length===1)actionFor(targets[0],'period:0',cfg.category==='statistics-and-ratios');
  out.observed_matching_tables=currentTables.filter(matches);out.tables=[];return {...out,status:out.action?'transition_requested':out.no_data_evidence.length&&!currentTables.length?'explicit_no_data_observed':'period_unverified'};
 }
 // Expand only named accounting components relevant to liquidity, debt, cash-flow and profitability decisions.
 const allow=new Set(['Total assets','Total liabilities','Total equity',"Total liabilities & shareholders' equities",'Total debt','Net debt','Cash flow from operating activities','Cash flow from investing activities','Cash flow from financing activities','Total revenue','Cost of goods sold','Operating expenses (excl. COGS)','Non-operating income (total)']);
 const buttons=[...root.querySelectorAll('button[aria-expanded],[role=button][aria-expanded]')].filter(e=>safe(e));
 // Row containers can contain locked historical cells, so require safety of the control itself, not all row cells.
 const eligible=buttons.filter(e=>{const r=e.closest('[data-name]');return r&&visible(r)&&allow.has(clean(r.getAttribute('data-name')))&&buttons.filter(b=>b.closest('[data-name]')===r).length===1;});
 out.expansion_evidence=eligible.slice(0,24).map(e=>({metric:e.closest('[data-name]').getAttribute('data-name'),expanded:e.getAttribute('aria-expanded')==='true'}));
 const pending=eligible.filter(e=>e.getAttribute('aria-expanded')==='false');
 const next=pending.find(e=>!(cfg.attempted||[]).includes('expand:'+e.closest('[data-name]').getAttribute('data-name')));
 if(cfg.category!=='earnings'&&cfg.act&&!limit&&next){out.action_key='expand:'+next.closest('[data-name]').getAttribute('data-name');next.click();out.action='metric_expansion_clicked';}
 out.scan_limit_reached=limit||eligible.length>24;out.status=out.action?'transition_requested':pending.length?'expansion_pending':'view_observed';
 return out;
})
