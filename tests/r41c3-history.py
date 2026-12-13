"""R41C.3 synthetic DOM regression; no live provider completeness claim."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import os, html, subprocess, json
root=Path(__file__).resolve().parents[1]
path='app/src/main/assets/financial-mobile.js'
new=(root/path).read_text()
old=subprocess.check_output(['git','show','1c1a99b0e61ab066a8232ccd9fad445533407087:'+path]).decode()
fields=['Ex-dividend date','Record date','Payment date','Amount','Frequency']
events=[[f'Jan {i+1}, 2020',f'Jan {i+1}, 2020',f'Jan {i+2}, 2020',f'0.{i+1:03d}','Annual'] for i in range(10)]
style='<style>.r{display:grid;grid-template-columns:repeat(5,160px);height:30px}.r span{white-space:nowrap}.history{width:392px;overflow:auto}</style>'
def row(v,attr=''):return f'<div class="r" {attr}>'+''.join(f'<span>{html.escape(x)}</span>' for x in v)+'</div>'
def rows(v,attr=''):return ''.join(row(x,attr) for x in v)
def wrap(s,attr=''):return '<h3>Dividend payout history</h3><div class="history" '+attr+'>'+s+'</div>'
five=rows(events[:5]); rest=rows(events[5:]); header=row(fields)
fixtures={
 'flat_ten':(wrap(header+five+rest),10),
 'split_groups':(wrap(header+five+'<div class="batch"><div>'+rest+'</div></div>'),10),
 'row_data_name':(wrap(header+rows(events[:5],'data-name="payout"')+'<div>'+rest+'</div>'),10),
 'wrapper_data_name':(wrap(header+five+'<div>'+rest+'</div>','data-name="payout-history"'),10),
 'cell_data_name':(wrap(header+five.replace('<span>','<span data-name="cell">')+'<div>'+rest+'</div>'),10),
 'only_five':(wrap(header+five),5),
 'hidden':(wrap(header+five+'<div hidden>'+rest+'</div>'),5),
 'locked':(wrap(header+five+'<div class="lockButton-x">'+rest+'</div>'),5),
 'locked_cell':(wrap(header+five+rest.replace('<span>','<span class="lockButton-x">',1)),9),
 'unrelated_outside_wrapper':(wrap(header+five)+rest,5),
 'unrelated_heading':(wrap(header+five+'<h3>Unrelated</h3>'+rest),5),
 'duplicate':(wrap(header+five+five+rest),10),
 'ambiguous_headers':(wrap(header+five+header+rest),0),
 'ambiguous_headings':(wrap(header+five)+wrap(header+rest),0),
}
keys=['ex_dividend_date','record_date','payment_date','amount_display','frequency']
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.getenv('STA_CHROMIUM') or None,headless=True,args=['--no-sandbox']);page=b.new_page(viewport={'width':392,'height':611})
 for name,(markup,count) in fixtures.items():
  page.set_content(style+'<main>'+markup+'</main>')
  baseline=page.evaluate('('+old+') ("dividends")'); result=page.evaluate('('+new+') ("dividends")')
  assert {k:v for k,v in result.items() if k!='financial_extras'}=={k:v for k,v in baseline.items() if k!='financial_extras'},name
  e=result['financial_extras']; actual=[[x[k] for k in keys] for x in e['dividend_events']]
  assert len(actual)==count,(name,actual,e['diagnostics'])
  assert all(x in events for x in actual) and len({tuple(x) for x in actual})==count,name
  assert e['diagnostics']['coverage']=='partial_unverified',name
  if count==10:assert actual==events,name
  if count==5:assert actual==events[:5],name
  print(name,len(actual),e['diagnostics'].get('history_structure'))
 b.close()
print(f'R41C3: {len(fixtures)} history fixtures and primary parity passed')
