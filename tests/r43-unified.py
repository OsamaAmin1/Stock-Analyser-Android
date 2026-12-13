"""R43 browser adapter against inherited parser; host wiring and registry smoke checks."""
from pathlib import Path
import os,json
from playwright.sync_api import sync_playwright
root=Path(__file__).resolve().parents[1]
assets=root/'app/src/main/assets'
source={k:(assets/f'{k}.js').read_text() for k in ['financial-unified','financial-mobile','financial-probe-mobile','financial-qualification','financial-supplement']}
expr='('+source['financial-unified']+')'
host=(root/'app/src/main/java/com/stockanalyser/privateapp/MainActivity.java').read_text()
count=0
def ck(v,m):
 global count
 assert v,m
 count+=1
ck('new FinancialRun(financialPlan' in host and 'financialRun.observe(' in host,'native scheduler wired')
ck('financialRun.fault(' in host and 'case SELECT: financialEvaluate' in host,'shared recovery wired')
ck('not_attempted_income_statement_gate' not in host and 'skipRemainingFinancial' not in host,'legacy gate removed')
ck('unit_availability' in host and 'observed_at' in host and 'providerDead' in host,'checkpoint export and renderer protection')
registry=json.loads((assets/'financial-stages.json').read_text());ck(len(registry['stages'])==11 and len({(s['category'],s['view']) for s in registry['stages']})==11,'eleven unique stages')
def cell(v,locked=False):
 return '<div class="container-x">'+('<span class="lockButton-x">locked</span>' if locked else f'<div class="wrap-x"><span class="value-x">{v}</span></div>')+'</div>'
def table(q=False,earn=False,rows=None):
 periods=["Q1 '26","Q2 '26"] if q else ['2024','2025']; rows=rows or (['Reported','Estimate','Surprise'] if earn else ['Total revenue'])
 return '<div class="'+('table-x' if earn else 'tableWrap-x')+'"><div><span>Metrics</span><div class="values-x">'+''.join(map(cell,periods))+'</div></div>'+''.join(f'<div data-name="{m}"><div class="titleText-x">{m}</div><div class="values-x">{cell("1.00")}{cell("2.00",True)}</div></div>' for m in rows)+'</div>'
def controls(q=False,missing=False):
 return f'<div><button aria-pressed="{str(not q).lower()}">Annual</button>'+('' if missing else f'<button aria-pressed="{str(q).lower()}" onclick="window.clicks=(window.clicks||0)+1">Quarterly</button>')+'</div>'
def earn(label,q=False,missing=False):
 return f'<div><div class="heading-x"><div class="title-x">{label}</div>{controls(q,missing)}</div>{table(q,True)}</div>'
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=os.environ.get('STA_CHROMIUM') or None,headless=True,args=['--no-sandbox']);page=b.new_page()
 def run(html=None,cat='income-statement',view='quarterly',**kw):
  if html is not None:page.set_content('<main>'+html+'</main>');page.evaluate('window.clicks=0')
  cfg=dict(category=cat,view=view,expected_path=page.evaluate('location.pathname'),**kw)
  return page.evaluate(expr+'('+json.dumps(cfg)+',('+source['financial-mobile']+'),('+source['financial-probe-mobile']+'),('+source['financial-qualification']+'),('+source['financial-supplement']+'))')
 for cat in ['income-statement','balance-sheet','cash-flow','statistics-and-ratios']:
  r=run(controls()+table(),cat);u=r['units'][0];ck(u['state']=='CONTROL_REQUIRED' and r['action'] is None,'read-only first');ck(page.evaluate('window.clicks')==0,'no click without action')
  r=run(cat=cat,action_unit=u['unit'],action_token=u['controlToken']);ck(r['action']['status']=='dispatched' and page.evaluate('window.clicks')==1,'scoped action')
  r=run(controls(True)+table(True),cat);ck(r['units'][0]['state']=='VERIFIED' and r['units'][0]['numeric']==1,'quarter verified')
  payload=json.loads(r['units'][0]['payload']);ck(payload['rows'][0]['cells'][1]['status']=='LOCKED' and payload['rows'][0]['cells'][1]['display_number'] is None,'locked cell preserved')
  r=run(controls(True)+table(),cat);ck(r['units'][0]['state']=='UNAVAILABLE','stale annual rejected')
  r=run(controls()+table(),cat,view='annual');ck(r['units'][0]['state']=='VERIFIED','annual verified')
  r=run(table(True),cat);ck(r['units'][0]['state']=='HEADER_ONLY','explicit header fallback')
 r=run(controls()+controls()+table());ck(r['units'][0]['state']=='UNAVAILABLE' and not r['action'],'ambiguous control rejected')
 r=run('<div hidden>'+controls()+'</div>'+table());ck(not r['action'] and r['units'][0]['state']=='UNAVAILABLE','hidden control rejected')
 r=run(controls()+table());u=r['units'][0];r=run(action_unit=u['unit'],action_token='wrong');ck(r['action'] is None and page.evaluate('window.clicks')==0,'changed token rejected')
 r=run(earn('EPS',False,True)+earn('Revenue',True),'earnings');ck([u['state'] for u in r['units']]==['UNAVAILABLE','VERIFIED'],'independent earnings')
 r=run(earn('EPS',True)+earn('Revenue',False),'earnings');ck([u['state'] for u in r['units']]==['VERIFIED','CONTROL_REQUIRED'],'reverse earnings')
 r=run(earn('EPS',True)+earn('Revenue',True),'earnings');ck(all(u['state']=='VERIFIED' for u in r['units']),'both earnings')
 r=run(table(False,True,['Dividends per share (FY)']),'dividends','fiscal');ck(r['units'][0]['state']=='VERIFIED' and not r['action'],'fiscal no period click')
 r=run('<p>No financial data available.</p>');ck(r['units'][0]['reason']=='explicit_no_data_text_observed','explicit no data')
 r=run('<p hidden>No financial data available.</p>');ck(r['units'][0]['reason']!='explicit_no_data_text_observed','hidden text not evidence')
 r=run('');ck(r['units'][0]['reason']=='table_not_observed','empty not no data')
 r=run(controls()+table(),view='annual',include_auxiliary=True);ck(any(u['unit']=='auxiliary' and u['state']=='UNAVAILABLE' for u in r['units']),'independent auxiliary absence')
 ck('direct_tables' not in r['raw_probe'] and 'financial_extras' not in r['raw_probe'],'unqualified data excluded from diagnostic envelope')
 b.close()
print(f'R43 unified adapter and wiring: {count} checks passed')
