"""Actual Chromium DOM fixtures; not a live provider or Android device test.
Run: python tests/r41-browser-fixtures.py (requires playwright and Chromium).
"""
from pathlib import Path
import os, json
from playwright.sync_api import sync_playwright
ROOT=Path(__file__).resolve().parents[1]
A=ROOT/'app/src/main/assets'
probe=(A/'financial-probe-mobile.js').read_text()
parser=(A/'financial-mobile.js').read_text()
extras=(A/'financial-extras-mobile.js').read_text()
coverage=(A/'financial-coverage-mobile.js').read_text()
base='http://127.0.0.1:8765/symbols/EGX-ALCN/financials-'
n=0

def ck(v,label):
 global n
 assert v,label
 n+=1

def el(val,sub=''):
 return f'<div class="container-x"><div class="wrap-x"><span class="value-x">{val}</span>{sub}</div></div>'

def row(metric,*cells):
 return f'<div data-name="{metric}"><div class="titleText-x">{metric}</div><div class="values-x">'+''.join(cells)+'</div></div>'

def table(labels,rows,cls='tableWrap-x'):
 return f'<div class="{cls}"><div><span>Metrics</span><span class="description-x">Currency: EGP</span><div class="values-x">'+''.join(el(x) for x in labels)+'</div></div>'+''.join(rows)+'</div>'

def controls(selected='Annual'):
 return ''.join(f'<button role="radio" aria-checked="{str(x==selected).lower()}" onclick="switchPeriod(\'{x}\')">{x}</button>' for x in ['Annual','Quarterly'])

def tiles(d):
 return ''.join(f'<div class="tile"><span>{k}</span><div class="data-x">{v}</div></div>' for k,v in d.items())

with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=os.environ.get('STA_CHROMIUM','/usr/bin/chromium'),headless=True,args=['--no-sandbox'])
 page=browser.new_page(viewport={'width':900,'height':800})
 html=''
 def load(category,markup):
  global html
  html=markup;page.set_content('<html><body><main>'+html+'</main></body></html>');page.evaluate('()=>{delete window.__staFinancialR41}')
 def run(category,**kw):
  cfg={'category':category,'symbol':'ALCN','expected_path':page.evaluate('location.pathname.replace(/\\/$/,"")'),'period':'Annual','eps_period':'Quarterly','revenue_period':'Annual','token':'test','allow_actions':False,'traverse':False}|kw
  return page.evaluate('cfg=>('+coverage+')(cfg,('+probe+'),('+parser+'),('+extras+'))',cfg)
 change='<span class="change-x">−1,411.19%</span>'
 annual=table(['2024','2025'],[row('Cash flow from investing activities',el('288.85 M'),el('−3.79 B',change)),row('Grouped amount',el('1,234.50 K'),el('12,34.00')),row('Zero and locked',el('0.00'),'<div class="container-x"><button class="lockButton-x">Upgrade</button></div>')])
 quarter=table(["Q2 '26","Q3 '26"],[row('Cash flow from investing activities',el('−1.40 B'),el('0.00'))])
 script=f'<script>function switchPeriod(p){{document.querySelectorAll("[role=radio]").forEach(e=>e.setAttribute("aria-checked",e.textContent===p));document.getElementById("table").innerHTML=p==="Annual"?{json.dumps(annual)}:{json.dumps(quarter)};}}</script>'
 load('cash-flow',controls()+f'<div id="table">{annual}</div>'+script)
 a=run('cash-flow');r=a['direct_tables'][0]['rows'];ck(a['period_verified'],'annual selected with actual headers');ck(r[0]['cells'][1]['raw_change']=='−1,411.19%','comma grouped YoY preserved');ck(r[0]['cells'][1]['display_number']['decimal_text']=='-3790000000','negative B unchanged');ck(r[1]['cells'][0]['display_number']['decimal_text']=='1234500','grouped K exact');ck(r[1]['cells'][1]['status']=='UNRECOGNIZED_FORMAT','malformed comma refused');ck(r[2]['cells'][0]['display_number']['decimal_text']=='0.00','zero preserved');ck(r[2]['cells'][1]['status']=='LOCKED' and r[2]['cells'][1]['display_number'] is None,'locked value excluded')
 b=run('cash-flow',period='Quarterly',allow_actions=True,traverse=True);ck(b['traversal']['status']=='period_requested' and not b['period_verified'],'request is not confirmation');c=run('cash-flow',period='Quarterly');ck(c['period_verified'] and c['direct_tables'][0]['selected_period']=='Quarterly','quarterly confirmed by control and headers');ck(c['direct_tables'][0]['rows'][0]['cells'][0]['raw_value']=='−1.40 B','quarter data not relabelled annual')
 load('cash-flow',controls()+controls()+annual+script);a=run('cash-flow',period='Quarterly',allow_actions=True,traverse=True);ck(not a['period_verified'] and a['traversal']['status']=='period_unverified','ambiguous controls refused')
 load('cash-flow',controls('Quarterly')+annual+script);a=run('cash-flow',period='Quarterly',allow_actions=True,traverse=True);ck(not a['period_verified'],'selected control without matching headers unverified')
 load('cash-flow',controls()+table(['2024','2025'],[row('Total assets',el('1 B'),el('2 B'))])+script)
 # Inject a uniquely identifiable ordinary expansion control into a metric row.
 page.evaluate('''()=>{let r=document.querySelector('[data-name]');let b=document.createElement('button');b.setAttribute('aria-expanded','false');b.textContent='Expand';b.onclick=()=>{b.setAttribute('aria-expanded','true');let n=r.cloneNode(true);n.setAttribute('data-name','Current assets');n.querySelector('button').remove();r.after(n);};r.prepend(b);}''')
 a=run('cash-flow',allow_actions=True,traverse=True);ck(a['traversal']['status']=='row_expansion_requested','explicit expansion requested');b=run('cash-flow');ck(any(r['metric']=='Current assets' for r in b['direct_tables'][0]['rows']),'expanded row observed')
 load('dividends','<p>ALCN has never paid dividends and has no current plans to do so.</p>');a=run('dividends',allow_actions=True,traverse=True);ck(a['parser_status']=='explicit_provider_no_data' and not a['numerical_values_observed'],'explicit no-data without fabricated values')
 load('dividends','<p>ADIB has never paid dividends and has no current plans to do so.</p>');a=run('dividends');ck('provider_no_data' not in a,'different company text refused')
 load('dividends','<p>Loading</p>');a=run('dividends');ck('provider_no_data' not in a,'empty page not no-data')
 divtable=table(['2024','2025'],[row('Dividends per share (FY)',el('1.89'),el('2.96'))],cls='table-x')
 head=['Ex-dividend date','Record date','Payment date','Amount','Frequency']
 vals=[['Nov 11, 2025','Nov 10, 2025','Nov 13, 2025','1.815','Annual'],['Nov 11, 2025','Nov 10, 2025','Nov 13, 2025','0.158','Annual'],['May 12, 2026','May 11, 2026','May 14, 2026','0.991','Annual']]
 hist='<h3>Dividend payout history</h3><table><tr>'+''.join('<th>'+x+'</th>' for x in head)+'</tr>'+''.join('<tr>'+''.join('<td>'+v+'</td>' for v in x)+'</tr>' for x in vals)+'</table>'
 load('dividends',tiles({'Last ex-dividend date':'May 12, 2026','Last payment date':'May 14, 2026','Dividend amount':'0.991 EGP','Dividend yield TTM':'9.69%'})+divtable+hist)
 a=run('dividends');e=a['financial_extras'];ck(a['period_verified'],'annual dividend header evidence');ck(len(e['dividend_events'])==3,'same date distinct payments retained, duplicate observations deduped');ck({v['amount_display'] for v in e['dividend_events']}=={'1.815','0.158','0.991'},'dividend precision preserved');ck(e['summary']['dividend_amount']['raw_value']=='0.991 EGP','dividend summary amount');ck(e['summary']['last_payment_date']['raw_value']=='May 14, 2026','payment date');ck(e['summary']['dividend_yield_ttm']['raw_value']=='9.69%','yield snapshot')
 load('earnings',tiles({'Next report date':'≈ Mar 3, 2027','Report period':'Q3 2026','EPS estimate':'—','Revenue estimate':'—'})+'<div class="heading-x"><span class="title-x">EPS</span>'+controls('Quarterly')+'</div>'+table(["Q3 '24","Q4 '24"],[row('Reported',el('0.41'),el('0.34'))],cls='table-x')+'<div class="heading-x"><span class="title-x">Revenue</span>'+controls('Annual')+'</div>'+table(['2026','2027'],[row('Reported',el('59.27 B'),el('—')),row('Estimate',el('52.91 B'),el('53.01 B'))],cls='table-x'))
 a=run('earnings');ck(a['period_verified'],'EPS and revenue independent periods verified');ck(a['direct_tables'][1]['rows'][1]['metric_role']=='ESTIMATE','estimate separated');ck(a['financial_extras']['summary']['next_report_date']['raw_value']=='≈ Mar 3, 2027','approximate next report date preserved');ck(a['financial_extras']['summary']['eps_estimate']['status']=='MISSING','unavailable estimate retained');ck(run('earnings',expected_path='/symbols/EGX-ABUK/financials-earnings')['parser_status']=='destination_mismatch','wrong destination rejected')
 # Source narrative is raw evidence, not inferred accounting values.
 load('cash-flow',controls()+annual+'<div><h3>Operating, investing, and financing activities</h3><p>Free cash flow for Q2 26 is 1.45 B EGP.</p></div>')
 a=run('cash-flow');ck(a['financial_extras']['summary']['statement_narrative']['raw_value']=='Free cash flow for Q2 26 is 1.45 B EGP.','source narrative captured')
 # A normal rendered overflow container is scrolled without bypassing access controls.
 load('cash-flow',controls()+'<div id="scroll" style="width:150px;overflow-x:auto"><div style="width:1200px">'+annual+'</div></div>')
 a=run('cash-flow',allow_actions=True,traverse=True);ck(a['traversal']['status']=='financial_scroll_requested','horizontal traversal requested');ck(page.locator('#scroll').evaluate('(e)=>e.scrollLeft')>0,'ordinary scroll actually moved')
 # Explicitly locked expandable controls cannot be clicked.
 load('cash-flow',controls()+annual)
 page.evaluate("""()=>{let b=document.createElement('button');b.setAttribute('aria-expanded','false');b.className='lockButton-x';b.innerText='Upgrade';b.onclick=()=>{window.badClick=true};document.querySelector('[data-name]').prepend(b)}""")
 a=run('cash-flow',allow_actions=True,traverse=True);ck(not page.evaluate('!!window.badClick'),'provider restriction preserved')
 browser.close()
print(f'R41 Chromium DOM fixtures passed: {n}/{n}')
