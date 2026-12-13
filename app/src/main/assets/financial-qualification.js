// Common structural qualification, no coercion of unavailable values.
(function qualify(table,view,control){
 const bad=reason=>({ok:false,reason});
 if(!table||!Array.isArray(table.periods)||table.periods.length<2||!Array.isArray(table.rows)||!table.rows.length)return bad('structure_unverified');
 const annual=/^\d{4}$/;const quarter=/^(?:Q[1-4]\s*(?:['’]?\d{2}|\d{4})|\d{4}\s*Q[1-4])$/i;
 const neutral=new Set(['TTM','Current']);const seen=new Set();let specific=0;
 for(const p of table.periods){const v=p.label,rp=p.reporting_period||'';const key=JSON.stringify([v,rp]);if(seen.has(key))return bad('duplicate_period');seen.add(key);
  if(neutral.has(v))continue;
  if(view==='quarterly'?(quarter.test(v)||(/^Q[1-4]$/i.test(v)&&/\b\d{4}\b/.test(rp))):annual.test(v))specific++;else return bad('period_mismatch');
 }
 if(!specific)return bad('no_explicit_period');
 if(table.selected_period&&table.selected_period.toLowerCase()!==view&&view!=='fiscal')return bad('contradictory_table_selection');
 if(control==='contradictory'||control==='ambiguous')return bad('contradictory_or_ambiguous_control');
 const metrics=new Set();let numeric=0;
 for(const r of table.rows){if(!r.metric||metrics.has(r.metric)||!Array.isArray(r.cells)||r.cells.length!==table.periods.length)return bad('row_identity_or_alignment');metrics.add(r.metric);
  for(const [i,c] of r.cells.entries()){const p=table.periods[i];if(c.column_index!==i||c.period!==p.label||(c.reporting_period||'')!==(p.reporting_period||''))return bad('cell_period_mismatch');
   if(c.status==='DISPLAYED'){if(!c.display_number||typeof c.display_number.decimal_text!=='string'||!/^[-+]?\d+(?:\.\d+)?$/.test(c.display_number.decimal_text)||typeof c.raw_value!=='string'||!c.raw_value)return bad('displayed_value_unverified');numeric++;}
   else if(!['LOCKED','MISSING','UNAVAILABLE','UNRECOGNIZED_FORMAT'].includes(c.status)||c.display_number!=null||c.raw_change!=null||(c.status==='LOCKED'&&c.raw_value!=null))return bad('unsafe_unavailable_value');
  }
 }
 return {ok:true,numeric,state:control==='selected'||view==='fiscal'?'VERIFIED':'HEADER_ONLY',reason:numeric?'coherent_period_table':'coherent_table_no_numerical_values'};
})
