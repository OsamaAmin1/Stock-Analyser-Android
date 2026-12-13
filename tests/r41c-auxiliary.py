"""R41C read-only auxiliary DOM qualification; synthetic layout based on source screenshots."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import os, html, subprocess, json
ROOT=Path(__file__).resolve().parents[1]
path='app/src/main/assets/financial-mobile.js'
src=(ROOT/path).read_text()
base=subprocess.check_output(['git','show','1c1a99b0e61ab066a8232ccd9fad445533407087:'+path]).decode()
n=0
def ck(v,l):
 global n
 assert v,l
 n+=1
def el(v,c=''):
 return f'<div class="container-x"><div class="wrap-x"><span class="value-x">{v}</span>{c}</div></div>'
def row(m,*cells):
 return f'<div data-name="{m}"><div class="titleText-x">{m}</div><div class="values-x">'+''.join(cells)+'</div></div>'
def table(labels,rows,cls='tableWrap-x'):
 return f'<div class="{cls}"><div><span>Metrics</span><span class="description-x">Currency: EGP</span><div class="values-x">'+''.join(el(x) for x in labels)+'</div></div>'+''.join(rows)+'</div>'
def tiles(d):
 return ''.join(f'<div class="tile"><span>{k}</span><div class="data-x">{v}</div></div>' for k,v in d.items())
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
def hist(native=True,rows=events):
 if native:
  return '<h3>Dividend payout history</h3><table><tr>'+''.join(f'<th>{x}</th>' for x in fields)+'</tr>'+''.join('<tr>'+''.join(f'<td>{x}</td>' for x in r)+'</tr>' for r in rows)+'</table>'
 return '<h3>Dividend payout history</h3><div class="history"><div>'+''.join(f'<span>{x}</span>' for x in fields)+'</div>'+''.join('<div>'+''.join(f'<span>{x}</span>' for x in r)+'</div>' for r in rows)+'</div>'
divtab=table(['2024','2025'],[row('Dividends per share (FY)',el('1.89'),el('2.96'))],cls='table-x')
summary={'Last ex-dividend date':'May 12, 2026','Last payment date':'May 14, 2026','Dividend amount':'0.991 EGP','Dividend yield TTM':'9.69%'}
with sync_playwright() as q:
 browser=q.chromium.launch(executable_path=os.getenv('STA_CHROMIUM') or None,headless=True,args=['--no-sandbox'])
 page=browser.new_page(viewport={'width':392,'height':611})
 def run(cat,markup,inject=False):
  page.set_content('<html><body><main>'+markup+'</main></body></html>')
  old=page.evaluate('('+base+')('+json.dumps(cat)+')')
  if inject: page.evaluate("()=>{const q=document.querySelector.bind(document);document.querySelector=(s)=>{if(s==='main,[role=main]')throw Error('aux only');return q(s)}}")
  new=page.evaluate('('+src+')('+json.dumps(cat)+')')
  ck({k:v for k,v in old.items() if k!='financial_extras'}=={k:v for k,v in new.items() if k!='financial_extras'},'all non-auxiliary fields identical '+cat)
  return new['financial_extras']
 for native in [True,False]:
  e=run('dividends',tiles(summary)+divtab+hist(native))
  ck(len(e['dividend_events'])==10,'ten '+str(native))
  ck([[r['ex_dividend_date'],r['record_date'],r['payment_date'],r['amount_display'],r['frequency']] for r in e['dividend_events']]==events,'all five fields')
  ck(e['summary']['dividend_amount']['raw_value']=='0.991 EGP','amount')
  ck(e['summary']['dividend_yield_ttm']['raw_value']=='9.69%','yield')
  ck(e['summary']['last_ex_dividend_date']['raw_value']=='May 12, 2026','ex date')
  ck(e['summary']['last_payment_date']['raw_value']=='May 14, 2026','pay date')
  ck(e['diagnostics']['coverage']=='partial_unverified','bounded')
 e=run('dividends',tiles(summary)+divtab+hist(True,events+[events[0]]))
 ck(len(e['dividend_events'])==10 and e['diagnostics']['identical_event_observations']>=1,'identical observations noted')
 e=run('dividends','<div hidden>'+tiles(summary)+hist()+'</div>'+divtab)
 ck(not e['summary'] and not e['dividend_events'],'hidden excluded')
 e=run('dividends','<div class="lockButton-x">'+tiles(summary)+hist()+'</div>'+divtab)
 ck(not e['summary'] and not e['dividend_events'],'locked excluded')
 e=run('dividends',tiles(summary)+tiles({'Dividend amount':'9.999 EGP'})+divtab)
 ck('dividend_amount' not in e['summary'],'conflicting values refused')
 e=run('dividends',tiles(summary)+divtab+hist()+hist())
 ck(not e['dividend_events'],'ambiguous heading refused')
 e=run('dividends','<p>ALCN has never paid dividends and has no current plans to do so.</p>')
 ck(not e['dividend_events'],'no data not fabricated')
 e=run('earnings',tiles({'Next report date':'≈ Mar 3, 2027','Report period':'Q3 2026','EPS estimate':'—','Revenue estimate':'—'}))
 ck(e['summary']['next_report_date']['raw_value']=='≈ Mar 3, 2027','approximate date')
 ck(e['summary']['report_period']['raw_value']=='Q3 2026','report period')
 ck(e['summary']['eps_estimate']['status']=='MISSING' and e['summary']['revenue_estimate']['status']=='MISSING','missing not zero')
 e=run('earnings','<div class="tile"><span>Next report date</span><time datetime="2027-03-03" style="display:inline-block;width:90px;height:18px"></time></div>')
 ck(e['summary']['next_report_date']['status']=='ATTRIBUTE_OBSERVED','date attribute marked not displayed')
 annual=table(['2024','2025'],[row('Cash flow from investing activities',el('288.85 M'),el('−3.79 B','<span class="change-x">−1,411.19%</span>'))])
 for cat,title in [('income-statement','Financial statements, including revenue, expenses, and profit'),('balance-sheet',"The company's current financial position"),('cash-flow','Operating, investing, and financing activities'),('dividends','Company dividend insights')]:
  e=run(cat,'<div><h3>'+title+'</h3><p>Source narrative 1.45 B EGP.</p></div>'+annual)
  ck(e['summary']['statement_narrative']['raw_value']=='Source narrative 1.45 B EGP.','exact narrative '+cat)
 e=run('dividends',divtab+tiles(summary),True)
 ck(e['diagnostics']['mobile_auxiliary_scope']=='auxiliary_error','exception isolated')
 browser.close()
print(f'R41C DOM assertions passed: {n}/{n}')
