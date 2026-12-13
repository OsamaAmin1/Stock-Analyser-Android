"""Synthetic visible DOM coverage; separate from live provider qualification."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import os, json
root=Path(__file__).resolve().parents[1]
parser=(root/'app/src/main/assets/financial-mobile.js').read_text()
supp=(root/'app/src/main/assets/financial-supplement.js').read_text()
cat='income-statement'; path='/symbols/EGX-ALCN/financials-income-statement'; count=0

def cell(v):return f'<div class="container-x"><div class="wrap-x"><span class="value-x">{v}</span></div></div>'
def row(name,extra=''):return f'<div data-name="{name}"><div class="titleText-x">{name}{extra}</div><div class="values-x">{cell("1.00")}{cell("2.00")}</div></div>'
def table(periods,rows=None,cls='tableWrap-x'):return f'<div class="{cls}"><div><span>Metrics</span><div class="values-x">'+''.join(map(cell,periods))+'</div></div>'+(rows or row('Total revenue'))+'</div>'
def controls(q=False):return f'<div><button aria-pressed="{str(not q).lower()}">Annual</button><button aria-pressed="{str(q).lower()}">Quarterly</button></div>'
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.getenv('STA_CHROMIUM') or None,headless=True,args=['--no-sandbox']);page=b.new_page()
 def run(markup,view='quarterly',act=True,attempted=None,category=cat,expected=None):
  page.set_content('<main>'+markup+'</main>');url=page.evaluate('location.pathname')
  return check(view,act,attempted,category,expected or url)
 def check(view,act,attempted,category,expected):
  cfg={'category':category,'requested_view':view,'view':view,'act':act,'attempted':attempted or [],'expected_path':expected}
  return page.evaluate('('+supp+')('+json.dumps(cfg)+',('+parser+'))')
 def ck(v,reason):
  global count
  assert v,reason
  count+=1
 r=run(controls()+table(['2024','2025']));ck(r['action']=='period_control_clicked' and not r['tables'],'quarter click, no annual mislabel')
 r=run(controls()+table(['2024','2025']),attempted=['period:0']);ck(not r['action'] and not r['view_verified'],'no re-click')
 r=run(controls(True)+table(['Q1 26','Q2 26']));ck(r['view_verified'] and len(r['tables'])==1,'quarter label grammar')
 r=run(controls(True)+table(['2024','2025']));ck(not r['view_verified'] and not r['tables'],'stale annual after toggle')
 r=run(controls()+table(['2024','2025']),view='annual');ck(r['view_verified'],'annual verified')
 r=run(controls()+controls()+table(['2024','2025']));ck(not r['action'] and not r['view_verified'],'ambiguous controls')
 r=run('<div hidden>'+controls()+'</div>'+table(['2024','2025']));ck(not r['action'],'hidden controls')
 r=run(controls()+table(['2024','2025'],row('Total revenue','<button aria-expanded="false">Expand</button>')),view='annual');ck(r['action']=='metric_expansion_clicked','allowed expansion')
 r=run(controls()+table(['2024','2025'],row('Total revenue','<button aria-expanded="false">Expand</button>')),view='annual',attempted=['expand:Total revenue']);ck(r['status']=='expansion_pending' and not r['action'],'no repeated expansion')
 r=run(controls()+table(['2024','2025'],row('Total revenue','<button aria-expanded="true">Collapse</button>')+row('Net income')),view='annual');ck(r['view_verified'] and r['status']=='view_observed' and len(r['tables'][0]['rows'])==2,'expanded rows kept')
 r=run(controls()+table(['2024','2025'],row('Unrelated metric','<button aria-expanded="false">Expand</button>')),view='annual');ck(not r['action'],'unapproved expansion not clicked')
 r=run(controls()+table(['2024','2025'],row('Total revenue','<button class="lockButton-x" aria-expanded="false">Expand</button>')),view='annual');ck(not r['action'],'locked expansion refused')
 r=run('<p>No financial data available.</p>');ck(r['status']=='explicit_no_data_observed','explicit no data')
 r=run('<p hidden>No financial data available.</p>');ck(r['status']=='period_unverified','hidden no data not admitted')
 r=run('');ck(r['status']=='period_unverified','empty page not no-data')
 r=run(controls()+table(['2024','2025']),expected='/wrong');ck(r['status']=='destination_or_document_unverified','wrong destination')
 r=run('<p>No financial data available.</p>',category='dividends');ck(r['status']=='excluded','dividend untouched')
 r=run('<div><span>EPS estimate</span><span>Not available</span></div><div><span>Revenue estimate</span><span>2.4 B EGP</span></div><div><span>Next report date</span><span>~ Mar 3, 2027</span></div>',category='earnings');ck(r['summary']['eps_estimate']['status']=='MISSING' and r['summary']['revenue_estimate']['raw_value']=='2.4 B EGP' and r['summary']['next_report_date']['raw_value']=='~ Mar 3, 2027','earnings tiles explicit or missing')
 # two independent earnings period groups, same provider-style heading relationship
 def earn(label,q):return '<div><div class="heading-x"><div class="title-x">'+label+'</div>'+controls(q)+'</div>'+table(['Q1 26','Q2 26'] if q else ['2024','2025'],row('Reported')+row('Estimate')+row('Surprise'),cls='table-x')+'</div>'
 r=run(earn('EPS',True)+earn('Revenue',True),category='earnings');ck(r['view_verified'] and len(r['tables'])==2,'two earnings tables separately verified')
 r=run(earn('EPS',True)+earn('Revenue',False),category='earnings');ck(not r['view_verified'] and r['action']=='period_control_clicked','mixed earnings modes not mislabeled')
 b.close()
print(f'R42 supplemental checks passed: {count}/{count}')
