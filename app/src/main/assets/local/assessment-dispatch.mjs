// Additive host dispatch; delegates qualified analysis to the original pinned private runtime.
import fs from 'node:fs';
import {createHash} from 'node:crypto';
import {runLocal} from '/private/local-assess.mjs';
import {adaptTrading} from '/private/runtime/engine/mobile_integration_r44/adapter.mjs';
import {analyzeTechnical,technicalScope} from '/private/runtime/engine/analytical_v1/core.mjs';
import {verifyAnalyticalPins} from '/private/runtime/engine/analytical_v1/verify.mjs';
import {verifyPins} from '/private/runtime/engine/modular_r8/locked-contracts.mjs';
import {analyzeTrading} from '/private/runtime/engine/technical.mjs';
import {relationships} from '/private/runtime/engine/modular_r3/relationships.mjs';
import {project} from '/private/project.mjs';
import {chartProjection} from '/private/chart-projection.mjs';
import {resolveScope} from './scope-resolver.mjs';
const safe=async fn=>{try{return {status:'EVALUATED',result:await fn()}}catch(e){return {status:'UNAVAILABLE',reason:String(e.message)}}};
export async function assessCapture(bytes,context={},progress=()=>{}){
 const raw=JSON.parse(bytes.toString('utf8')),s=resolveScope(raw,context.registeredSector),source_sha256=createHash('sha256').update(bytes).digest('hex');
 if(s.status==='RESOLVED'){
   // Original auto-scope route for observed statement metrics. A registered sector is used only when no conflicting statement evidence exists.
   const result=await runLocal(bytes,s.sector_basis==='OBSERVED_STATEMENT_METRICS'?{}:{year:s.year,sector:s.sector},progress);
   result.local_scope_basis=s;return result;
 }
 // No invented year or sector. Invoke the same independent technical producer used in R44; qualify fundamental and paired results unavailable.
 progress('Independent technical analysis');verifyAnalyticalPins();verifyPins();const t=await safe(()=>adaptTrading(raw));
 const options={scripts:technicalScope().filter(id=>!['SCR-024','SCR-082'].includes(id)),parameter_mode:'NATIVE_RESEARCH_DEFAULTS',parameters:{'SCR-004':{Window_Size:20},'SCR-005':{Target_Timeframe:'1W'}}};
 const technical=t.status==='EVALUATED'?await safe(async()=>{const a=t.result;if(a.qualification.status==='QUALIFIED_RESEARCH_CONTRACT')return {mode:'LOCKED_TECHNICAL_INTERFACE',data:await analyzeTechnical(a.capture,options,null)};const data=await analyzeTrading(a.capture,{...options,series_index:0});const r=await relationships(data,null);data.outcomes['SCR-024']=r.outcome;return {mode:'MATHEMATICAL_REPLAY_ONLY',data};}):{status:'UNAVAILABLE',reason:t.reason};
 const reason=s.reason,catalog=JSON.parse(fs.readFileSync('/private/workspace-catalog.json','utf8')),unavailable={status:'UNAVAILABLE',reason};
 const base={symbol:raw.requested_symbol,source_sha256,scope:{year:s.year??null,sector:s.sector??null},technical,fundamental:unavailable,limitations:['Financial scope not established from the captured evidence: '+reason+'. Independent technical research retained.','Latest observed daily bar closure and source completeness are unverified.','No execution authority.']};
 const manifest={admission:unavailable,integrated:unavailable,profile:unavailable,routeAvailability:catalog.routes.map(r=>({id:r.id,status:'UNAVAILABLE',reason})),independent:{technical:technical.status,fundamental:'UNAVAILABLE',annual_indicators:null}};
 const result=project(base,manifest,catalog);result.local_scope_basis=s;result.runtime='LOCAL_R46';progress('Preparing available evidence');result.charts=await chartProjection(technical.result?.data,catalog);return result;
}
