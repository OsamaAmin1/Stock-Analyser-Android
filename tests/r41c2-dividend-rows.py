"""R41C.2 nested and mixed dividend row coverage, synthetic DOM reproductions."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import os, subprocess, json
root=Path(__file__).resolve().parents[1]
path='app/src/main/assets/financial-mobile.js'
old=subprocess.check_output(['git','show','06aa50d9ba88ccc931d704a60092f19dd5cedebb:'+path]).decode()
new=(root/path).read_text()
fields=['Ex-dividend date','Record date','Payment date','Amount','Frequency']
events=[
 ['May 12, 2026','May 11, 2026','May 14, 2026','0.991','Annual'],
 ['Nov 11, 2025','Nov 10, 2025','Nov 13, 2025','1.815','Annual'],
 ['Nov 11, 2025','Nov 10, 2025','Nov 13, 2025','0.158','Annual'],
 ['Nov 26, 2024','Nov 27, 2024','Nov 28, 2024','1.720','Other'],
 ['Nov 26, 2024','Nov 27, 2024','Nov 28, 2024','0.166','Other'],
 ['Mar 5, 2024','Mar 4, 2024','Mar 7, 2024','0.968','Annual'],
 ['Mar 5, 2024','Mar 4, 2024','Mar 7, 2024','0.233','Annual'],
 ['Feb 9, 2023','Feb 8, 2023','Feb 13, 2023','0.557','Annual'],
 ['Jan 26, 2022','Jan 25, 2022','Jan 31, 2022','0.394','Annual'],
 ['Jan 6, 2021','Jan 5, 2021','Jan 11, 2021','0.388','Annual']]
style='<style>.r{display:grid;grid-template-columns:repeat(5,160px);height:30px}.r span{white-space:nowrap}.history{width:392px;overflow:auto}.geo{position:relative;width:800px;height:150px}.geo span{position:absolute;white-space:nowrap}</style>'
def row(v):return '<div class="r">'+''.join('<span>'+x+'</span>' for x in v)+'</div>'
def rows(v):return ''.join(map(row,v))
def wrap(content):return '<h3>Dividend payout history</h3><div class="history">'+content+'</div>'
def flat_geo(v):
 return '<div class="geo">'+''.join(f'<span style="left:{i*160}px;top:{j*30}px">{x}</span>' for j,r in enumerate(v) for i,x in enumerate(r))+'</div>'
def unpack(p):return [[r[k] for k in ['ex_dividend_date','record_date','payment_date','amount_display','frequency']] for r in p['financial_extras']['dividend_events']]
with sync_playwright() as q:
 b=q.chromium.launch(executable_path=os.getenv('STA_CHROMIUM') or None,headless=True,args=['--no-sandbox'])
 page=b.new_page(viewport={'width':392,'height':611})
 def run(markup,expected,oldcount=None,geometry=False):
  page.set_content(style+'<main>'+markup+'</main>')
  a=page.evaluate('('+old+')("dividends")')
  z=page.evaluate('('+new+')("dividends")')
  assert {k:v for k,v in a.items() if k!='financial_extras'}=={k:v for k,v in z.items() if k!='financial_extras'}
  assert a['financial_extras']['summary']==z['financial_extras']['summary']
  if oldcount is not None:assert len(unpack(a))==oldcount,unpack(a)
  assert unpack(z)==expected,(unpack(z),z['financial_extras']['diagnostics'])
  if geometry:assert z['financial_extras']['diagnostics']['history_methods']['geometry']==5
  assert z['financial_extras']['diagnostics']['coverage']=='partial_unverified'
  return z
 run(wrap(row(fields)+rows(events[:5])+'<div class="batch"><div>'+rows(events[5:])+'</div></div>'),events,5)
 run(wrap('<div>'+row(fields)+rows(events[:5])+'</div><div>'+rows(events[5:])+'</div>'),events,5)
 run(wrap(row(fields)+rows(events[:5])+flat_geo(events[5:])),events,5,True)
 run(wrap(row(fields)+rows(events[:5])+'<div hidden>'+rows(events[5:])+'</div>'),events[:5],5)
 run(wrap(row(fields)+rows(events[:5])+'<div class="lockButton-x">'+rows(events[5:])+'</div>'),events[:5],5)
 run(wrap(row(fields)+rows(events[:5]))+'<h3>Unrelated table</h3>'+rows(events[5:]),events[:5],5)
 run(wrap(row(fields)+rows(events)+rows([events[0]])),events,10)
 run(wrap(row(fields)+rows(events)),events,10)
 run(wrap(row(fields)+rows(events[:5])+row(fields)+rows(events[5:])),[])
 b.close()
print('R41C.2 targeted nested/geometry fixtures passed: 9 cases; primary and summary parity in each.')
