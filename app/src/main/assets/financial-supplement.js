// R42: supplemental visible controls and evidence. Never invoked for dividends.
(function(cfg,parse){
 const out={revision:'R42',category:cfg.category,requested_view:cfg.view,coverage:'partial_unverified',authorization:'NONE',action:null,action_key:null,control_evidence:[],no_data_evidence:[],summary:{},tables:[],view_verified:false};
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
 const controls=[...root.querySelectorAll('button,[role=tab],[role=radio]')].filter(e=>safe(e)&&/^(Annual|Yearly|FY|Quarterly|FQ)$/i.test(text(e)));
 const annual=e=>/^(Annual|Yearly|FY)$/i.test(text(e)),quarter=e=>/^(Quarterly|FQ)$/i.test(text(e));
 const quarterlyPeriod=x=>/(?:^|\s)Q[1-4](?:\s|$|['’])/i.test(x.label)||/(?:^|\s)Q[1-4](?:\s|$|['’])/i.test(x.reporting_period);
 const wanted=cfg.view==='quarterly'?quarter:annual;
 out.control_evidence=controls.map(e=>({label:text(e),selected:selected(e)})).slice(0,20);
 // Earnings has two independent period groups: only click if each group unambiguously contains annual and quarterly.
 const targets=[];
 for(const e of controls.filter(wanted)){
  let a=e.parentElement;for(let i=0;a&&a!==root&&i<4;i++,a=a.parentElement){const peers=controls.filter(x=>a.contains(x));if(peers.length===2&&peers.some(annual)&&peers.some(quarter)){targets.push(e);break;}if(peers.length>2)break;}
 }
 const expected=cfg.category==='earnings'?2:1;
 const currentTables=out.tables.filter(t=>t.rows?.some(r=>r.cells?.some(c=>c.status==='DISPLAYED')));
 const matches=t=>cfg.view==='quarterly'?t.periods.some(quarterlyPeriod)&&!t.periods.some(x=>/^\d{4}$/.test(x.label)&&!quarterlyPeriod(x)):t.periods.some(x=>/^\d{4}$/.test(x.label))&&!t.periods.some(quarterlyPeriod);
 out.view_verified=(cfg.category==='earnings'?currentTables.length===2:currentTables.length>=1)&&currentTables.every(matches)&&(cfg.category!=='earnings'||new Set(currentTables.map(t=>t.section)).size===2)&&targets.length===expected&&targets.every(selected);
 if(!out.view_verified){
  if(cfg.act&&!limit&&targets.length===expected){const target=targets.find((e,i)=>!selected(e)&&!(cfg.attempted||[]).includes('period:'+i));if(target){out.action_key='period:'+targets.indexOf(target);target.click();out.action='period_control_clicked';}}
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
