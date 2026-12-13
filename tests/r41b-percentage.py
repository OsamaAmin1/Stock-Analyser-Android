"""R41B single-defect regression in real Chromium DOM. No live provider test."""
from pathlib import Path
from playwright.sync_api import sync_playwright
import os, html
root=Path(__file__).resolve().parents[1]
parser=(root/'app/src/main/assets/financial-mobile.js').read_text()
def cell(value,change=None,locked=False):
    if locked: return '<div class="container-x"><button class="lockButton-x">Upgrade</button></div>'
    c='' if change is None else '<span class="change-x">'+html.escape(change)+'</span>'
    return '<div class="container-x"><div class="wrap-x"><span class="value-x">'+html.escape(value)+'</span>'+c+'</div></div>'
cases=[
 ('−3.79 B','−1,411.19%','DISPLAYED','-3790000000','−1,411.19%',False),
 ('1.59 B','+25.34%','DISPLAYED','1590000000','+25.34%',False),
 ('288.85 M','—','DISPLAYED','288850000',None,False),
 ('0.00','0.00%','DISPLAYED','0.00','0.00%',False),
 ('45.51 K','+1,234,567.89%','DISPLAYED','45510','+1,234,567.89%',False),
 ('1.00','-1,000%','DISPLAYED','1.00','-1,000%',False),
 ('1.00','12,34.56%','DISPLAYED','1.00',None,False),
 ('1.00','1,0000%','DISPLAYED','1.00',None,False),
 ('1.00','1,234.5.6%','DISPLAYED','1.00',None,False),
 ('1.00','1,234.5','DISPLAYED','1.00',None,False),
 ('—','+1,234%','MISSING',None,None,False),
 ('99.00','+1,234%','LOCKED',None,None,True),
 ('1,234.50 K','+1,234%','UNRECOGNIZED_FORMAT',None,None,False),
]
rows=''.join('<div data-name="Case '+str(i)+'"><div class="titleText-x">Case '+str(i)+'</div><div class="values-x">'+cell('2.00','+1.00%')+cell(v,c,l)+'</div></div>' for i,(v,c,s,d,g,l) in enumerate(cases))
markup='<main><div class="tableWrap-x"><div><span>Metrics</span><span class="description-x">Currency: EGP</span><div class="values-x">'+cell('2024')+cell('2025')+'</div></div>'+rows+'</div></main>'
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path=os.getenv('STA_CHROMIUM') or None,headless=True,args=['--no-sandbox'])
    page=browser.new_page()
    page.set_content(markup)
    result=page.evaluate('('+parser+')("cash-flow")')
    assert len(result['direct_tables'])==1
    actual=result['direct_tables'][0]['rows']
    assert len(actual)==len(cases)
    for i,(v,c,s,d,g,l) in enumerate(cases):
        observed=actual[i]['cells'][1]
        assert observed['status']==s,(i,observed)
        assert (observed['display_number'] or {}).get('decimal_text')==d,(i,observed)
        assert observed['raw_change']==g,(i,observed)
        assert observed['period']=='2025'
        assert actual[i]['cells'][0]['raw_change']=='+1.00%'
    browser.close()
print(f'R41B Chromium regression: {len(cases)} cases, {len(cases)*5+2} assertions passed')
