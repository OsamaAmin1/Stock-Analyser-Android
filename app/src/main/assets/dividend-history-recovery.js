// R41C.1: ordinary visible dividend history control only. Never unlock or change periods.
(function(allowScroll){
 const clean=s=>String(s??'').replace(/\s+/g,' ').trim();
 const txt=e=>clean(e?.innerText);
 const forbidden='[hidden],[aria-hidden=true],[inert],[role=dialog],form,nav,header,footer,[class*="lockButton-"],[title*="Upgrade to get full access"],[aria-label*="Upgrade to get full access"]';
 const visible=e=>{if(!e||e.closest(forbidden)||!e.getClientRects().length)return false;for(let p=e;p;p=p.parentElement){const c=getComputedStyle(p);if(c.display==='none'||c.visibility!=='visible'||c.opacity==='0'||c.contentVisibility==='hidden')return false;}return true};
 if(!/^\/symbols\/EGX-[^/]+\/financials-dividends\/?$/i.test(location.pathname))return {status:'wrong_destination'};
 const root=document.querySelector('main,[role=main]')||document.querySelector('.js-financials-block-init-ssr');
 if(!root)return {status:'no_financial_root'};
 const heading=[...root.querySelectorAll('h2,h3,h4,h5,div,span')].filter(e=>e.children.length===0&&clean(e.textContent)==='Dividend payout history'&&visible(e));
 if(heading.length!==1)return {status:'history_heading_unresolved',heading_count:heading.length};
 const h=heading[0],fields='ex-dividend date|record date|payment date|amount|frequency';
 const headers=[...root.querySelectorAll('div,tr,[role=row]')].filter(e=>e.children.length===5&&[...e.children].map(c=>clean(c.textContent).toLowerCase()).join('|')===fields&&visible(e)&&[...e.children].every(visible)&&!!(h.compareDocumentPosition(e)&Node.DOCUMENT_POSITION_FOLLOWING));
 if(headers.length!==1)return {status:'history_header_unresolved',header_count:headers.length};
 const hd=headers[0];let last=hd;
 for(let r=hd.nextElementSibling,i=0;r&&i<500;r=r.nextElementSibling,i++){if(r.children.length!==5||!visible(r)||![...r.children].every(visible))break;if(!/^(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{1,2},?\s+\d{4}$/i.test(txt(r.children[0])))break;last=r;}
 if(last===hd)return {status:'no_aligned_history_rows'};
 let area=hd.parentElement;
 for(let i=0;area&&area!==root&&i<5;i++,area=area.parentElement){
  // Never operate outside history scope or across a subsequent unrelated heading.
  if(!root.contains(area)||area.querySelector('[data-name]'))break;
  const cs=[...area.querySelectorAll('button,[role=button]')].filter(e=>visible(e)&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&!e.querySelector(forbidden)&&!!(last.compareDocumentPosition(e)&Node.DOCUMENT_POSITION_FOLLOWING)&&/^(?:(?:Show|Load|View|See) (?:more(?: dividends| payouts| records)?|all (?:dividends|payouts|records)))$/i.test(txt(e)));
  if(cs.length>1)return {status:'history_control_ambiguous',control_count:cs.length};
  if(cs.length===1){const e=cs[0];const between=[...area.querySelectorAll('h1,h2,h3,h4,h5,[role=heading]')].some(x=>visible(x)&&(last.compareDocumentPosition(x)&Node.DOCUMENT_POSITION_FOLLOWING)&&(x.compareDocumentPosition(e)&Node.DOCUMENT_POSITION_FOLLOWING));if(between)return {status:'unrelated_heading_boundary'};const label=txt(e);e.click();return {status:'history_more_requested',label};}
 }
 if(allowScroll){last.scrollIntoView({block:'end',behavior:'auto'});return {status:'history_scroll_requested'};}
 return {status:'no_verified_history_control'};
})