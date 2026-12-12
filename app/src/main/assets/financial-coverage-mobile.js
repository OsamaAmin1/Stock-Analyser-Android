// R41: bounded explicit period selection and ordinary visible financial-table traversal.
// R40 primary parser and PC financial extras are injected independently. No direct requests.
(function(cfg,probe,parse,extras){
 const packet=probe(cfg,parse);
 if(!['displayed_cells_observed','no_displayed_cells'].includes(packet.parser_status))return packet;
 const clean=s=>String(s??'').replace(/[\u200e\u200f\u202a-\u202e\u2066-\u2069]/g,'').replace(/\s+/g,' ').trim();
 const txt=e=>clean(e?.innerText);
 const lock='[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]';
 const excluded='[hidden],[aria-hidden=true],[inert],script,style,template,noscript,form,[role=dialog],nav,footer,header,[contenteditable=true]';
 const visible=e=>{if(!e||e.closest(excluded)||!e.getClientRects().length)return false;for(let p=e;p;p=p.parentElement){const s=getComputedStyle(p);if(s.display==='none'||s.opacity==='0'||s.contentVisibility==='hidden')return false;}return getComputedStyle(e).visibility==='visible';};
 const enabled=e=>visible(e)&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&!e.closest(lock)&&!e.querySelector(lock);
 const selected=e=>['aria-selected','aria-checked','aria-pressed'].some(a=>e.getAttribute(a)==='true')||e.getAttribute('data-state')==='active';
 const pref=(e,p)=>!!e&&[...e.classList].some(c=>c.startsWith(p+'-'));
 const controls='button,[role=button],[role=radio],[role=tab]';
 const wrapper=document.querySelector('.js-financials-block-init-ssr'),mainCandidate=document.querySelector('main,[role=main]');
 const main=mainCandidate&&(!wrapper||mainCandidate.contains(wrapper))?mainCandidate:wrapper?.parentElement||mainCandidate;
 const tables=packet.direct_tables||[];
 const periodOf=t=>{const p=(t.periods||[]).map(x=>x.label).filter(x=>!['TTM','Current'].includes(x));if(!p.length)return null;if(p.every(x=>/^\d{4}$/.test(x)))return 'Annual';if(p.every(x=>/^(?:Q[1-4](?:\s*(?:['’]\d{2}|\d{4}))?|\d{4}\s*Q[1-4])$/i.test(x)))return 'Quarterly';return null;};
 const choice=(scope,label)=>scope?[...scope.querySelectorAll(controls)].filter(e=>enabled(e)&&txt(e)===label):[];
 const state=window.__staFinancialR41&&window.__staFinancialR41.token===cfg.token?window.__staFinancialR41:(window.__staFinancialR41={token:cfg.token,actions:0,attempts:{},expanded:new WeakSet(),scrolled:new WeakSet(),lastRow:null});
 const sections=cfg.category==='earnings'?['earnings-eps','earnings-revenue']:cfg.category==='dividends'?['dividend-metrics']:['statement'];
 const targets=cfg.category==='earnings'?{ 'earnings-eps':cfg.eps_period,'earnings-revenue':cfg.revenue_period}:cfg.category==='dividends'?{'dividend-metrics':'Annual'}:{statement:cfg.period};
 const pstate={};let nextControl=null;
 for(const section of sections){
  const t=tables.filter(x=>x.section===section),actual=t.length===1?periodOf(t[0]):null,target=targets[section];
  let root=main;
  if(section.startsWith('earnings-')){
   const label=section==='earnings-eps'?'EPS':'Revenue';
   const heads=main?[...main.querySelectorAll('[class*="heading-"]')].filter(e=>visible(e)&&pref(e,'heading')&&[...e.children].some(x=>pref(x,'title')&&txt(x)===label)):[];
   root=heads.length===1?heads[0]:null;
  }
  const a=choice(root,'Annual'),q=choice(root,'Quarterly'),chosen=[...a,...q].filter(selected);
  const selectedPeriod=chosen.length===1?txt(chosen[0]):null;
  const evidence=actual===target&&(section==='dividend-metrics'||selectedPeriod===target);
  pstate[section]={requested:target,header_period:actual,control_selected:selectedPeriod,verified:evidence};
  if(t.length===1&&actual){t[0].selected_period=actual;t[0].period_evidence=pstate[section];}
  if(!evidence&&section!=='dividend-metrics'&&target&&a.length===1&&q.length===1&&selectedPeriod!==target&&(state.attempts[section]||0)<2&&!nextControl){nextControl={section,e:target==='Annual'?a[0]:q[0]};}
 }
 packet.period_evidence=pstate;
 packet.period_verified=sections.every(s=>pstate[s].verified);
 const noDividend=cfg.category==='dividends'&&!packet.numerical_values_observed&&(packet.layout_evidence?.text_cells||[]).filter(x=>[cfg.symbol+' has never paid dividends',cfg.symbol+' has never paid dividends and has no current plans to do so'].some(y=>clean(x.text).replace(/\.$/,'').toLowerCase()===y.toLowerCase())||/^No dividends\.?$/i.test(x.text));
 if(noDividend&&noDividend.length){packet.provider_no_data={status:'explicit_provider_no_dividends',evidence:[...new Set(noDividend.map(x=>x.text))],qualification:'provider_statement_only'};packet.parser_status='explicit_provider_no_data';}
 try{
  packet.financial_extras=extras(document,cfg.category);
  // Other statement summaries: retain exact nearby visible narrative only, not inferred values.
  if(main&&cfg.category!=='earnings'){
   const labels={'income-statement':'Financial statements, including revenue, expenses, and profit','balance-sheet':"The company's current financial position",'cash-flow':'Operating, investing, and financing activities','statistics-and-ratios':'Key financial stats and ratios','dividends':'Company dividend insights'};
   const heads=[...main.querySelectorAll('div,span,h2,h3,h4,p')].filter(e=>visible(e)&&e.children.length===0&&txt(e)===labels[cfg.category]);
   if(heads.length===1){let p=heads[0];for(let i=0;i<4&&p?.parentElement;i++,p=p.parentElement){const parent=p.parentElement,raw=txt(parent),prefix=labels[cfg.category];if(!parent.querySelector(lock)&&raw.startsWith(prefix)&&raw.length>prefix.length&&raw.length<750){packet.financial_extras.summary.statement_narrative={label:prefix,raw_value:raw.slice(prefix.length).trim(),status:'DISPLAYED',precision:'DISPLAY_ONLY'};break;}}}
  }
 }catch(e){packet.financial_extras={summary:{},dividend_events:[],diagnostics:{error:String(e?.name||'Error')}};}
 packet.traversal={status:'observe',actions:state.actions,limit:8,coverage_claim:'none'};
 if(packet.provider_no_data)return packet;
 if(!cfg.allow_actions)return packet;
 if(nextControl&&state.actions<8){state.attempts[nextControl.section]=(state.attempts[nextControl.section]||0)+1;state.actions++;nextControl.e.click();packet.traversal={status:'period_requested',section:nextControl.section,actions:state.actions,limit:8,coverage_claim:'none'};return packet;}
 if(!cfg.traverse){return packet;}
 if(state.actions>=8){packet.traversal.status='bounded_action_limit';return packet;}
 if(!main){packet.traversal.status='financial_region_unverified';return packet;}
 // Do not expand a view whose reporting period has not been established.
 if(!packet.period_verified){packet.traversal.status='period_unverified';return packet;}
 // Explicit row controls only: no guessing via generic icon or class name, no locked controls.
 const rows=[...main.querySelectorAll('[data-name]')].filter(e=>visible(e));
 for(const row of rows){const candidates=[...row.querySelectorAll('button[aria-expanded=false],[role=button][aria-expanded=false]')].filter(e=>enabled(e)&&e.closest('[data-name]')===row&&!state.expanded.has(e));if(candidates.length!==1)continue;const e=candidates[0];state.expanded.add(e);state.actions++;e.click();packet.traversal={status:'row_expansion_requested',metric:clean(row.getAttribute('data-name')),actions:state.actions,limit:8,coverage_claim:'none'};return packet;}
 // Only scroll financial table containers that actually have scrollable overflow and metric rows.
 const scrolls=[main,...main.querySelectorAll('div,section,article')].filter(e=>visible(e)&&!!e.querySelector('[data-name]')&&!state.scrolled.has(e));
 for(const e of scrolls){const s=getComputedStyle(e),horizontal=/auto|scroll|overlay/.test(s.overflowX)&&e.scrollWidth>e.clientWidth+5,vertical=/auto|scroll|overlay/.test(s.overflowY)&&e.scrollHeight>e.clientHeight+5;if(!horizontal&&!vertical)continue;const before=[e.scrollLeft,e.scrollTop];if(horizontal&&e.scrollLeft<e.scrollWidth-e.clientWidth-2)e.scrollLeft=Math.min(e.scrollWidth-e.clientWidth,e.scrollLeft+Math.max(40,e.clientWidth*.8));else if(vertical&&e.scrollTop<e.scrollHeight-e.clientHeight-2)e.scrollTop=Math.min(e.scrollHeight-e.clientHeight,e.scrollTop+Math.max(40,e.clientHeight*.8));const after=[e.scrollLeft,e.scrollTop];if(before[0]===after[0]&&before[1]===after[1]){state.scrolled.add(e);continue;}state.actions++;packet.traversal={status:'financial_scroll_requested',before,after,actions:state.actions,limit:8,coverage_claim:'none'};return packet;}
 // Dividend history is separately scoped to exact heading and ordinary "more" control if present.
 if(cfg.category==='dividends'){
  const heads=[...main.querySelectorAll('h2,h3,h4,div,span')].filter(e=>visible(e)&&e.children.length===0&&txt(e)==='Dividend payout history');
  if(heads.length===1){let area=heads[0].parentElement;for(let i=0;area&&i<5;i++,area=area.parentElement){const more=[...area.querySelectorAll(controls)].filter(e=>enabled(e)&&/^(?:Show|Load|View|See) (?:more(?: dividends| payouts| records)?|all (?:dividends|payouts|records))$/i.test(txt(e))&&!state.expanded.has(e));if(more.length>1)break;if(more.length===1){state.expanded.add(more[0]);state.actions++;more[0].click();packet.traversal={status:'dividend_history_more_requested',actions:state.actions,limit:8,coverage_claim:'none'};return packet;}}}
 }
 // A final rendered metric can be below the document viewport even without nested scroll containers.
 const last=rows[rows.length-1];if(last&&last!==state.lastRow&&typeof last.scrollIntoView==='function'&&last.getBoundingClientRect().bottom>window.innerHeight+8){state.lastRow=last;state.actions++;last.scrollIntoView({block:'end',behavior:'instant'});packet.traversal={status:'financial_scroll_requested',scope:'last_rendered_metric',actions:state.actions,limit:8,coverage_claim:'none'};return packet;}
 packet.traversal.status='no_further_verified_control';return packet;
})
