"""R41C.1 isolated history action fixtures; no live provider."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import os
root=Path(__file__).resolve().parents[1]
script=(root/'app/src/main/assets/dividend-history-recovery.js').read_text()
parser=(root/'app/src/main/assets/financial-mobile.js').read_text()
header=['Ex-dividend date','Record date','Payment date','Amount','Frequency']
rows=[['May 12, 2026','May 11, 2026','May 14, 2026','0.991','Annual'],['Nov 11, 2025','Nov 10, 2025','Nov 13, 2025','1.815','Annual'],['Nov 11, 2025','Nov 10, 2025','Nov 13, 2025','0.158','Annual'],['Nov 26, 2024','Nov 27, 2024','Nov 28, 2024','1.720','Other'],['Nov 26, 2024','Nov 27, 2024','Nov 28, 2024','0.166','Other'],['Mar 5, 2024','Mar 4, 2024','Mar 7, 2024','0.968','Annual'],['Mar 5, 2024','Mar 4, 2024','Mar 7, 2024','0.233','Annual'],['Feb 9, 2023','Feb 8, 2023','Feb 13, 2023','0.557','Annual'],['Jan 26, 2022','Jan 25, 2022','Jan 31, 2022','0.394','Annual'],['Jan 6, 2021','Jan 5, 2021','Jan 11, 2021','0.388','Annual']]
def row(xs):return '<div style="display:grid;grid-template-columns:repeat(5,1fr)">'+''.join('<span>'+v+'</span>' for v in xs)+'</div>'
def html(control='',heading='Dividend payout history'):
 return '<main><section><h3>Company dividend insights</h3><button id="unrelated" onclick="window.other=true">Show more</button></section><section><h3>'+heading+'</h3><div id="rows">'+row(header)+''.join(map(row,rows[:5]))+'</div>'+control+'</section></main>'
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.getenv('STA_CHROMIUM') or None,headless=True,args=['--no-sandbox'])
 page=b.new_page(viewport={'width':392,'height':611})
 page.route('https://www.tradingview.com/**',lambda r:r.fulfill(status=200,content_type='text/html',body='<html></html>'))
 page.goto('https://www.tradingview.com/symbols/EGX-ALCN/financials-dividends/')
 def sethtml(x):page.set_content(x)
 def run(scroll=True):return page.evaluate('('+script+')('+str(scroll).lower()+')')
 def count():return len(page.evaluate('('+parser+')("dividends")')['financial_extras']['dividend_events'])
 sethtml(html('<button id="more">Show more</button>'))
 page.eval_on_selector('#more','(e,markup)=>e.onclick=()=>{document.querySelector("#rows").insertAdjacentHTML("beforeend",markup);e.remove()}', ''.join(map(row,rows[5:])))
 assert count()==5
 assert run()['status']=='history_more_requested'
 assert count()==10
 assert not page.evaluate('!!window.other')
 sethtml(html('<button>Show more</button><button>Load more</button>'))
 assert run()['status']=='history_control_ambiguous'
 sethtml(html('<button disabled>Show more</button>'))
 assert run(False)['status']=='no_verified_history_control'
 assert run()['status']=='history_scroll_requested'
 sethtml(html('<div class="lockButton-x"><button>Show more</button></div>'))
 assert run(False)['status']=='no_verified_history_control'
 sethtml(html('<h3>Other information</h3><button>Show more</button>'))
 assert run()['status']=='unrelated_heading_boundary'
 sethtml(html('<button>Show more</button>',heading='Other'))
 assert run()['status']=='history_heading_unresolved'
 page.goto('https://www.tradingview.com/symbols/EGX-ALCN/financials-income-statement/')
 sethtml(html('<button>Show more</button>'))
 assert run()['status']=='wrong_destination'
 b.close()
print('R41C.1 history action fixtures passed: 11 assertions')
