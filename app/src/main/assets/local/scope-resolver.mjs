// Source-bound scope resolution only. No trading/financial mathematical producer is changed.
const nonfinancial=new Set(['Automotive','Basic Resources','Building Materials','Education','Energy','Food & Beverages','Healthcare & Pharmaceuticals','Industrial Goods & Services','Real Estate','Telecom & IT','Textiles & Durables','Transport & Logistics','Travel & Leisure','Utilities']);
export function resolveScope(raw,registeredSector){
  const pages=raw.financial_capture?.pages??[],captureYear=Number(raw.captured_at_utc?.slice(0,4));
  if(!Number.isInteger(captureYear)||captureYear<1900)return {status:'UNAVAILABLE',reason:'CAPTURE_YEAR_UNAVAILABLE'};
  const years=new Map();let bank=false,nonbank=false;
  for(const p of pages){if(!['income-statement','balance-sheet','cash-flow'].includes(p.category)||p.requested_view!=='annual')continue;
    for(const t of p.probe?.direct_tables??[]){if(t.kind!=='direct_css_statement')continue;for(const r of t.rows??[]){
      const observed=(r.cells??[]).filter(c=>c.status==='DISPLAYED'&&c.display_number);
      const name=String(r.metric??'').toLowerCase();if(observed.length){if(/net interest income|interest income \(bank|loans and advances to customers|customer deposits/.test(name))bank=true;if(/cost of goods sold|gross profit/.test(name))nonbank=true;}
      for(const c of observed){if(!/^\d{4}$/.test(c.period)||Number(c.period)>captureYear)continue;const a=years.get(c.period)??new Set();a.add(p.category);years.set(c.period,a);}
    }}
  }
  const year=[...years].filter(([,v])=>v.has('income-statement')&&v.has('balance-sheet')).map(([y])=>y).sort().at(-1)??null;
  const directory=registeredSector==='Banks'?'BANK':nonfinancial.has(registeredSector)?'NON_FINANCIAL':null;
  const evidence=bank&&!nonbank?'BANK':nonbank&&!bank?'NON_FINANCIAL':null;
  if(bank&&nonbank||evidence&&directory&&evidence!==directory)return {status:'UNAVAILABLE',year,sector:null,reason:'CONFLICTING_SECTOR_EVIDENCE'};
  const sector=evidence??directory;
  if(!year||!sector)return {status:'UNAVAILABLE',year,sector,reason:!year?'COMMON_ANNUAL_PERIOD_UNAVAILABLE':'SECTOR_EVIDENCE_UNAVAILABLE'};
  return {status:'RESOLVED',year,sector,year_basis:'LATEST_OBSERVED_COMMON_ANNUAL_LABEL',sector_basis:evidence?'OBSERVED_STATEMENT_METRICS':'REGISTERED_EGX_COMPANY_SECTOR'};
}
