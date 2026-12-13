"""Final increment: reproduced control failures and bounded, scoped recovery."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import json,os
root=Path(__file__).resolve().parents[1]
parser=(root/'app/src/main/assets/financial-mobile.js').read_text()
supp=(root/'app/src/main/assets/financial-supplement.js').read_text()
host=(root/'app/src/main/java/com/stockanalyser/privateapp/MainActivity.java').read_text()
assert 'EXTRA_CATEGORIES={"income-statement","balance-sheet","cash-flow","statistics-and-ratios","earnings"}' in host
assert 'return "quarterly";' in host
assert '?20000:35000' in host
assert 'packet.optBoolean("partial_sections_observed")' in host
n=4

def cell(v):return f'<div class="container-x"><div class="wrap-x"><span class="value-x">{v}</span></div></div>'
def row(name):return f'<div data-name="{name}"><div class="titleText-x">{name}</div><div class="values-x">{cell("1.00")}{cell("2.00")}</div></div>'
def table(q,earn=False):return '<div class="'+('table-x' if earn else 'tableWrap-x')+'"><div><span>Metrics</span><div class="values-x">'+''.join(map(cell,["Q1 '26","Q2 '26"] if q else ['2024','2025']))+'</div></div>'+(''.join(map(row,['Reported','Estimate','Surprise'])) if earn else row('Total revenue'))+'</div>'
def controls(q=False,missing=False):return '<div><button aria-pressed="'+str(not q).lower()+'">Annual</button>'+('' if missing else '<button aria-pressed="'+str(q).lower()+'">Quarterly</button>')+'</div>'
def earn(section,q=False,missing=False):return '<div><div class="heading-x"><div class="title-x">'+section+'</div>'+controls(q,missing)+'</div>'+table(q,True)+'</div>'
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.getenv('STA_CHROMIUM') or None,headless=True,args=['--no-sandbox']);page=b.new_page()
 def run(markup,category='earnings',attempted=None):
  page.set_content('<main>'+markup+'</main>');cfg={'category':category,'view':'quarterly','act':True,'attempted':attempted or [],'expected_path':page.evaluate('location.pathname')};return page.evaluate('('+supp+')('+json.dumps(cfg)+',('+parser+'))')
 def ck(ok):
  global n
  assert ok
  n+=1
 r=run(earn('EPS',False,True)+earn('Revenue'));ck(r['action_key']=='period:revenue' and not r['view_verified'] and not r['tables'])
 r=run(earn('EPS',False,True)+earn('Revenue',True));ck(r['partial_sections_observed'] and not r['view_verified'] and [x['section'] for x in r['tables']]==['earnings-revenue'])
 r=run(earn('EPS',True)+earn('Revenue',False,True));ck(r['partial_sections_observed'] and [x['section'] for x in r['tables']]==['earnings-eps'])
 r=run(earn('EPS',True)+earn('Revenue',True));ck(r['view_verified'] and len(r['tables'])==2)
 r=run(earn('EPS')+earn('EPS')+earn('Revenue',False,True));ck(not r['action'] and not r['view_verified'])
 r=run(earn('EPS',False,True)+earn('Revenue'),attempted=['period:revenue']);ck(not r['action'] and not r['tables'])
 r=run(controls()+table(False),'statistics-and-ratios',['period:0']);ck(r['action_key']=='period:0:retry' and not r['tables'])
 r=run(controls()+table(False),'statistics-and-ratios',['period:0','period:0:retry']);ck(not r['action'] and not r['tables'])
 r=run(controls(True)+table(False),'statistics-and-ratios',['period:0']);ck(not r['view_verified'] and not r['tables'])
 r=run(controls(True)+table(True),'statistics-and-ratios',['period:0']);ck(r['view_verified'] and len(r['tables'])==1)
 for cat in ['income-statement','balance-sheet','cash-flow']:
  r=run(controls(True)+table(True),cat);ck(r['view_verified'] and len(r['tables'])==1)
 r=run('<p>No financial data available.</p>','statistics-and-ratios');ck(r['status']=='explicit_no_data_observed')
 r=run('','statistics-and-ratios');ck(r['status']=='period_unverified')
 b.close()
print(f'R42.1 final checks passed: {n}/{n}')
