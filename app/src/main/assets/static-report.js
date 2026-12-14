/* App-side renderer only. None of this source is included in the exported document. */
window.buildStaticReport = function () {
  if (!state || !R()) throw Error('No completed assessment');
  const saved={screen,tab,ftab,route,opened,range,agg,chartType,cursor,full,position,profile,holding,finScope,reportOnly};
  const includeHolding=document.getElementById('export-holding')?.checked===true;
  const doc=document.implementation.createHTMLDocument('Stock analysis');
  doc.documentElement.lang='en';
  const meta=doc.createElement('meta');meta.setAttribute('charset','utf-8');doc.head.prepend(meta);
  const viewport=doc.createElement('meta');viewport.name='viewport';viewport.content='width=device-width, initial-scale=1';doc.head.append(viewport);
  const csp=doc.createElement('meta');csp.httpEquiv='Content-Security-Policy';csp.content="default-src 'none'; script-src 'none'; style-src 'unsafe-inline'; img-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'";doc.head.append(csp);
  doc.title=(state.capture.requested_symbol||'Stock')+' — complete analysis';
  const css=doc.createElement('style');css.textContent=document.querySelector('style').textContent+`\nmain{max-width:1000px;padding-bottom:24px}.report-nav{display:flex;flex-wrap:wrap;gap:8px;margin:12px 0}.report-nav a{color:var(--blue);text-decoration:none;border:1px solid var(--line);border-radius:6px;padding:6px 8px;background:white}.report-section{margin:24px 0;scroll-margin-top:10px}.report-section>h2{padding-bottom:7px;border-bottom:2px solid var(--line)}.report-sub{margin:14px 0}.chartplot{cursor:default;touch-action:auto}.history-wrap{overflow-x:auto;max-width:100%}.history{border-collapse:collapse;width:100%;font-size:11px;font-variant-numeric:tabular-nums}.history th,.history td{border-bottom:1px solid var(--line);padding:4px;text-align:right;white-space:nowrap}.history th:first-child,.history td:first-child{text-align:left}.history th{background:#e7effc}.report-label{color:var(--muted);font-size:12px;margin:8px 0}svg{max-width:100%}@media print{.report-nav{display:none}.report-section{break-before:auto}main{max-width:none}.chartbox{break-inside:avoid}}`;
  if(/@import|url\s*\(/i.test(css.textContent))throw Error('Unsafe report stylesheet');doc.head.append(css);
  const el=(tag,text,cls)=>{let n=doc.createElement(tag);if(text!==undefined)n.textContent=text;if(cls)n.className=cls;return n;};
  const header=el('header');header.append(el('b','Stock Analyser — complete stock analysis'),el('p','Saved assessment · no live data or execution'));doc.body.append(header);
  const reportMain=el('main');doc.body.append(reportMain);
  const nav=el('nav',undefined,'report-nav');reportMain.append(el('h2',state.capture.requested_symbol),el('p','Exported '+new Date().toISOString(),'report-label'),el('p','Daily charts show all captured history; current assessments remain fixed to the capture. Expand evidence and data tables using native HTML controls.','report-label'),nav);
  const section=(id,name)=>{const n=el('section',undefined,'report-section');n.id=id;n.append(el('h2',name));const a=el('a',name);a.href='#'+id;nav.append(a);reportMain.append(n);return n;};
  const sub=(parent,name)=>{let n=el('div',undefined,'report-sub');n.append(el('h3',name));parent.append(n);return n;};
  // Reconstruct an inert, allowlisted DOM. No script, executable attributes, remote URLs, inputs or raw state.
  const htmlTags=new Set('div span p b strong small h2 h3 h4 section article details summary table thead tbody tfoot tr td th ul ol li i em figure figcaption br hr'.split(' '));
  const svgTags=new Set('svg g path rect line circle ellipse polyline polygon text tspan title desc'.split(' '));
  const svgAttrs=new Set('viewBox width height x y x1 y1 x2 y2 cx cy r rx ry d points fill stroke stroke-width stroke-linecap stroke-linejoin stroke-dasharray opacity fill-opacity stroke-opacity font-size font-weight text-anchor dominant-baseline transform preserveAspectRatio aria-label aria-hidden'.split(' '));
  const clean=(n,parent)=>{if(n.nodeType===3){parent.append(doc.createTextNode(n.textContent));return;}if(n.nodeType!==1)return;let t=n.localName;
    if(['script','style','iframe','object','embed','img','input','select','textarea','label','form','link','meta','a'].includes(t)||n.classList.contains('controls')||n.classList.contains('tabs')||n.classList.contains('steps'))return;
    if(t==='button'){if(!n.classList.contains('tile'))return;t='div';}
    const svg=n.namespaceURI==='http://www.w3.org/2000/svg';if(svg?!svgTags.has(t):!htmlTags.has(t))return;
    const out=svg?doc.createElementNS('http://www.w3.org/2000/svg',t):el(t);if(n.hasAttribute('class'))out.setAttribute('class',n.getAttribute('class'));
    if(svg)for(const a of n.attributes){if(svgAttrs.has(a.name)&&!/(?:url\s*\(|javascript:|data:)/i.test(a.value))out.setAttribute(a.name,a.value);}
    if(t==='details'&&n.classList.contains('card'))out.setAttribute('open','');
    if(['td','th'].includes(t)&&n.hasAttribute('colspan')&&/^\d+$/.test(n.getAttribute('colspan')))out.setAttribute('colspan',n.getAttribute('colspan'));
    if(t==='i'){const color=n.style.backgroundColor||n.style.background;if(/^(?:#[0-9a-f]{3,8}|rgb\([\d, ]+\))$/i.test(color))out.style.backgroundColor=color;}
    for(const child of n.childNodes)clean(child,out);parent.append(out);
  };
  const append=(parent,markup)=>{const template=document.createElement('template');template.innerHTML=markup;for(const n of template.content.childNodes)clean(n,parent);};
  const history=(parent,name,columns,rows)=>{if(!rows.length)return;const d=el('details',undefined,'evidence');d.append(el('summary',name+' ('+rows.length+' records)'));const wrap=el('div',undefined,'history-wrap'),table=el('table',undefined,'history'),head=el('thead'),tr=el('tr');for(const c of columns)tr.append(el('th',c));head.append(tr);table.append(head);const body=el('tbody');for(const row of rows){const tr=el('tr');for(const value of row)tr.append(el('td',value??'Unavailable'));body.append(tr);}table.append(body);wrap.append(table);d.append(wrap);parent.append(d);};
  try{
    reportOnly=true;range='All';agg='D';chartType='Candle';cursor=null;full=false;opened=null;profile=null;ftab=null;tab=null;position='observer';if(!includeHolding)holding=null;
    const a=section('overview','01 · Stock overview');append(a,overview());
    history(a,'Daily OHLCV observations',['Date','Open','High','Low','Close','Volume'],(G()?.bars||[]).map(b=>[timeKey(b.time),p(b.open),p(b.high),p(b.low),p(b.close),fmt(b.volume)]));
    const b=section('technical','02 · Technical analysis');append(b,panel('Technical health','chart',`<div class="grid three health">${techTabs().map(techTile).join('')}</div>`));
    for(const t of techTabs()){tab=t;const q=sub(b,t);for(const c of C().technical.filter(x=>x.tab===t)){const d=el('div');append(d,techCard(c));q.append(d);}}
    const f=section('fundamental','03 · Fundamental analysis');append(f,panel('Fundamental health','report',`<small>FY${h(R()?.scope?.year)} · ${h(nice(R()?.scope?.sector))}</small><div class="grid fundtiles">${C().fundamental.tabs.map(fundTile).join('')}</div>`));
    for(const x of profiles()){profile=x.id;append(f,profilePanel());}profile=null;
    for(const scope of ['Annual','Quarterly','TTM','Current']){finScope=scope;const q=sub(f,scope+' evidence');for(const t of C().fundamental.tabs){ftab=t.id;const tmp=document.createElement('template');tmp.innerHTML=fundamental();const heading=el('h4',t.name);q.append(heading);for(const d of tmp.content.querySelectorAll('details.card'))clean(d,q);}}
    const o=section('opportunity','04 · Opportunity assessment');append(o,opportunity());
    const st=section('strategy','05 · Strategy assessment');append(st,strategy());
    const su=section('setup','06 · Setup assessment');const pl=section('plan','07 · Trade planning');const si=section('simulation','08 · Historical evidence');
    for(const q of C().routes){route=q.id;const s=sub(su,q.name);const tmp=document.createElement('template');tmp.innerHTML=setup();for(const n of tmp.content.querySelectorAll('.charthead'))n.closest('section')?.remove();for(const n of tmp.content.childNodes)clean(n,s);append(sub(pl,q.name),plan());append(sub(si,q.name),simulation());}
    append(section('provenance','09 · Capture and limitations'),reports());
    return '<!doctype html>'+doc.documentElement.outerHTML;
  }finally{screen=saved.screen;tab=saved.tab;ftab=saved.ftab;route=saved.route;opened=saved.opened;range=saved.range;agg=saved.agg;chartType=saved.chartType;cursor=saved.cursor;full=saved.full;position=saved.position;profile=saved.profile;holding=saved.holding;finScope=saved.finScope;reportOnly=saved.reportOnly;}
};

// Native chunk stream: return a Boolean, never a multi-megabyte Javascript result.
window.deliverStaticReport=function(token){try{const data=new TextEncoder().encode(window.buildStaticReport());if(!STAExport.begin(token,state.capture_sha256,data.length))return false;for(let offset=0;offset<data.length;){const end=Math.min(offset+32768,data.length),chunk=data.subarray(offset,end);let text='';for(let i=0;i<chunk.length;i+=8192)text+=String.fromCharCode(...chunk.subarray(i,i+8192));if(STAExport.append(token,offset,btoa(text))!==end)return false;offset=end;}return STAExport.finish(token)===true;}catch(e){return false;}};
