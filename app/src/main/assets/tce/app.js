
"use strict";
(async function boot(){
const $=id=>document.getElementById(id);
let raw, F, capture, bars=[], expected=null, chart=null,loaded=false,busy=false;const reports=[];const workspaceSources=new Map();let workspaceReady=false,workspaceLast='',workspaceTimer=null;let name='SMA20 smoke';
try{const [cr,br]=await Promise.all([fetch('./capture.json',{cache:'no-store'}),fetch('./builtins.json')]);if(!cr.ok||!br.ok)throw Error('Local assets unavailable');raw=await cr.json();F=await br.json();capture=TCEAdapter.validate(raw);}
catch(e){$('chartEmpty').textContent='No verified saved capture available.';$('status').textContent=String(e);return;}
$('headerSymbol').textContent=capture.symbol;
$('editor').value=F.smoke;
function selectSeries(index){const s=capture.series[index];if(!s)throw Error('Select a saved series');bars=s.bars;expected=bars.length>=20?bars.slice(-20).reduce((v,b)=>v+b.close,0)/20:null;F.first=s.first;F.last=s.last;F.hash=capture.sha256;F.symbol=capture.symbol;F.group=s.index;F.adjustment=s.adjustment;F.session=s.session;$('dataInfo').textContent=`${F.symbol} · ${bars.length} candles · ${F.first} → ${F.last} · ${s.adjustment} · ${s.session}`;}
const seriesSelect=$('seriesSelect');for(const s of capture.series){const opt=document.createElement('option');opt.value=String(s.index);opt.textContent=`Series ${s.index+1} · ${s.bars.length} bars · ${s.adjustment} · ${s.session}`;seriesSelect.append(opt);}if(capture.series.length===1){selectSeries(0);seriesSelect.hidden=true;}else{const opt=document.createElement('option');opt.value='';opt.textContent='Select an observed series (no merging)';seriesSelect.prepend(opt);seriesSelect.value='';$('dataInfo').textContent=capture.symbol+' · multiple saved series';}
seriesSelect.onchange=()=>{if(seriesSelect.value===''){bars=[];return;}selectSeries(Number(seriesSelect.value));};
function note(msg,extra){const r={time:new Date().toISOString(),message:msg,...(extra||{})};reports.push(r);$('log').textContent=reports.map(x=>JSON.stringify(x,null,2)).join('\n');try{localStorage.setItem('tce-last-run:'+capture.sha256,JSON.stringify(reports.slice(-100)));}catch(e){$('status').textContent='Diagnostic storage unavailable';}}
function disable(on){busy=on;for(const id of ['run','clear','reset'])$(id).disabled=on||(!loaded&&id!=='run');$('local').disabled=on||loaded;seriesSelect.disabled=on||loaded;}
function loadScript(url){return new Promise((resolve,reject)=>{const s=document.createElement('script');s.src=url;s.onload=resolve;s.onerror=()=>reject(new Error('Could not load '+url));document.head.appendChild(s);});}
async function showChart(){tab('chart');await new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)));}
async function makeChart(){await showChart();chart=new window.Vela.Vela('#chart',{data:bars,timeframe:'1D',theme:'light'});chart.registerEngine('pine',new window.VelaPinets.PineWorkerEngine());await chart.ready();bindPresetStorage();$('headerSymbol').textContent=F.symbol+' · 1D';bindReplay();await bindWorkspace();$('chartEmpty').hidden=true;}
async function start(){if(busy||loaded)return;if(!bars.length){$('status').textContent='Select an observed saved series first.';tab('settings');return;}disable(true);$('status').textContent='Loading bundled runtime…';try{await loadScript('./vendor/vela.global.min.js');await loadScript('./vendor/vela-pinets.global.min.js');if(!window.Vela?.Vela||!window.VelaPinets?.PineWorkerEngine)throw Error('Expected local library exports missing');await makeChart();loaded=true;$('status').textContent='Offline chart ready';note('CHART_READY',{mode:'local-only',bars:bars.length,source:F.hash,group:F.group});}catch(e){$('status').textContent='Bundled runtime unavailable. No online fallback.';note('LOAD_ERROR',{error:String(e)});tab('settings');}finally{disable(false);}}
$('local').onclick=start;
$('run').onclick=async()=>{if(busy)return;if(!loaded){await start();if(!loaded)return;}const src=$('editor').value;const warm=src.match(/\bcalBars\s*=\s*input\.int\(\s*(\d+)/);if(warm&&bars.length<=Number(warm[1])){const message='Insufficient saved history for default calibration: '+bars.length+' candles available; at least '+(Number(warm[1])+1)+' required. Import a longer capture or explicitly adjust calibration inputs.';note('INSUFFICIENT_DEFAULT_HISTORY',{available:bars.length,required:Number(warm[1])+1});if(!confirm(message+' Run anyway?'))return;}if(!/^\s*\/\/@version\s*=\s*[56]\b/.test(src)){note('REJECTED',{reason:'Only versioned Pine v5/v6 allowed in this lab'});return;}if(scriptKind(src)==='Strategy'){$('testerResults').replaceChildren();$('testerStatus').textContent='Strategy execution pending…';}disable(true);let t=performance.now();$('status').textContent='Executing in Pine worker…';try{await showChart();const r=await chart.runIndicator(src);if(!r.ok){note('PINE_ERROR',{script:name,ms:Math.round(performance.now()-t),error:String(r.error?.message||r.error)});$('status').textContent='Pine compile/runtime failure';tab('library');return;}rememberWorkspaceScript(r.handle,src);const ctx=await r.handle.context();const kind=scriptKind(src);if(kind==='Strategy'){try{renderStrategyResult(await r.handle.context(['strategy','trades','warnings']),name,false,{source:src,inputs:r.handle.inputValues(),replay:chart.replay?.state?.active?{cursorTime:chart.replay.state.cursorTime,remaining:chart.replay.state.remaining}:null});tab('tester');}catch(e){$('testerResults').replaceChildren();$('testerStatus').textContent='Strategy results unavailable: '+String(e.message||e);note('STRATEGY_CONTEXT_ERROR',{error:String(e)});}}note('OUTPUT_INVENTORY',{kind,contextKeys:Object.keys(ctx||{}),plotKeys:Object.keys(ctx?.plots||{}),outputTypes:Object.fromEntries(Object.entries(ctx?.plots||{}).map(([k,v])=>[k,{keys:Object.keys(v||{}).slice(0,12),length:Array.isArray(v)?v.length:v?.data?.length??null}]))});note('PINE_EXECUTION_RETURNED',{script:name,ms:Math.round(performance.now()-t),plotKeys:Object.keys(ctx?.plots||{}),warnings:ctx?.warnings||[],phase:ctx?.phase??null,barIndex:ctx?.barIndex??null});if(src===F.smoke&&expected!==null){const p=ctx?.plots?.SMA20;const arr=Array.isArray(p)?p:Array.isArray(p?.data)?p.data:null;const last=arr?.at(-1);const value=typeof last==='number'?last:last?.value;const pass=Number.isFinite(value)&&Math.abs(value-expected)<=1e-6;note(pass?'SMA_PARITY_PASS':'SMA_PARITY_NOT_VERIFIED',{expected,actual:value??null,tolerance:1e-6,reason:!Number.isFinite(value)?'Unexpected or unavailable plot shape':pass?'Matched independent last-bar reference':'Numeric mismatch'});} $('status').textContent='Execution returned — review diagnostics and visual output';}catch(e){note('PINE_ERROR',{script:name,error:String(e)});$('status').textContent='Execution failed';tab('library');}finally{disable(false);}};
$('clear').onclick=async()=>{if(!loaded||busy)return;await showChart();for(const h of [...chart.indicators()])await h.remove();saveWorkspace();note('INDICATORS_REMOVED')};$('reset').onclick=()=>{if(!editorDirty()||confirm('Discard unsaved editor changes and reload?'))location.reload()};$('export').onclick=()=>download('TCE-R52.5-test-report.json',JSON.stringify({prototype:'TCE-R52.5',mode:'offline-only',data:{symbol:capture.symbol,bars:bars.length,first:F.first,last:F.last,sha256:capture.sha256,group:F.group,adjustment:F.adjustment},expectedSMA20:expected,reports},null,2),'application/json');

// R52.2 library: no external services; originals are immutable. Browser storage is best effort.
const LIBKEY='at-sta-tce-script-library-v1', SCHEMA='AT-STA-TCE-SCRIPT-LIBRARY-V1';
const CATEGORIES=['AMSE','Reversal','Indicator','Strategy','Other'];
const BASE=[{id:'builtin-smoke',name:'SMA20 smoke test',version:'V1.0',category:'Indicator',notes:'Independent numeric smoke test from R52.1.',source:F.smoke,locked:true,builtin:true,created:'2026-12-25',updated:'2026-12-25'}];
const CLASSKEY='at-sta-tce-classification-v1';
const initialGroups=['Trend','Momentum','Volume','Volatility','Price Action','Market Structure','Trading Strategies','Unclassified'].map((name,i)=>({id:'g'+i,name,parent:null}));
let classification={groups:initialGroups,tags:[],assignments:{}};
function validateClassification(o){if(!o||!Array.isArray(o.groups)||!Array.isArray(o.tags)||!o.assignments||typeof o.assignments!=='object'||Array.isArray(o.assignments))throw Error('Invalid classification');const ids=new Set();for(const g of o.groups){if(typeof g.id!=='string'||ids.has(g.id)||typeof g.name!=='string'||!g.name.trim())throw Error('Invalid group');ids.add(g.id);}if(!ids.has('g7'))throw Error('Unclassified missing');for(const g of o.groups){let p=g.parent,seen=new Set([g.id]);while(p!==null){if(seen.has(p)||!ids.has(p))throw Error('Invalid group tree');seen.add(p);p=o.groups.find(x=>x.id===p).parent;}}const ts=new Set();for(const t of o.tags){if(typeof t.id!=='string'||ts.has(t.id)||typeof t.name!=='string'||!t.name.trim())throw Error('Invalid tag');ts.add(t.id);}for(const a of Object.values(o.assignments)){if(!ids.has(a.groupId)||!Array.isArray(a.tagIds)||a.tagIds.some(t=>!ts.has(t)))throw Error('Invalid assignment');}return o;}
function saveClassification(next){validateClassification(next);localStorage.setItem(CLASSKEY,JSON.stringify(next));classification=next;}
function readClassification(){try{const raw=localStorage.getItem(CLASSKEY);if(raw)classification=validateClassification(JSON.parse(raw));}catch(e){msg('Classification storage unreadable: '+e.message);}}
function assignment(id){return classification.assignments[id]||{groupId:'g7',tagIds:[]};}
function groupPath(id){const g=classification.groups.find(x=>x.id===id);return g?(g.parent?groupPath(g.parent)+' / ':'')+g.name:'Unclassified';}
function inGroup(id,target){return id===target||!!classification.groups.find(g=>g.id===id&&g.parent&&inGroup(g.parent,target));}
function classify(id,groupId,tagIds){const next=JSON.parse(JSON.stringify(classification));next.assignments[id]={groupId,tagIds:[...new Set(tagIds)]};saveClassification(next);}

function changeTaxonomy(operation,args){
 const next=JSON.parse(JSON.stringify(classification));
 const {id,name,parent=null,target}=args;
 const clean=()=>{const n=String(name||'').trim();if(!n||n.length>100)throw Error('Name must contain 1–100 characters');return n;};
 const group=()=>{const g=next.groups.find(x=>x.id===id);if(!g||id==='g7')throw Error('Group unavailable or protected');return g;};
 const tag=()=>{const t=next.tags.find(x=>x.id===id);if(!t)throw Error('Tag unavailable');return t;};
 const uniqueGroup=(n,p,except)=>{if(next.groups.some(g=>g.id!==except&&g.parent===p&&g.name.toLowerCase()===n.toLowerCase()))throw Error('Duplicate sibling group');};
 const uniqueTag=(n,except)=>{if(next.tags.some(t=>t.id!==except&&t.name.toLowerCase()===n.toLowerCase()))throw Error('Duplicate tag');};
 switch(operation){
 case 'createGroup':{const n=clean();if(parent==='g7')throw Error('Unclassified cannot have children');uniqueGroup(n,parent);next.groups.push({id:newId(),name:n,parent});break;}
 case 'renameGroup':{const g=group(),n=clean();uniqueGroup(n,g.parent,id);g.name=n;break;}
 case 'moveGroup':{const g=group();if(parent==='g7')throw Error('Unclassified cannot have children');uniqueGroup(g.name,parent,id);g.parent=parent;break;}
 case 'deleteGroup':{group();const removed=new Set([id]);let changed=true;while(changed){changed=false;for(const g of next.groups)if(removed.has(g.parent)&&!removed.has(g.id)){removed.add(g.id);changed=true;}}const dest=target||'g7';if(removed.has(dest)||!next.groups.some(g=>g.id===dest))throw Error('Invalid reassignment group');next.groups=next.groups.filter(g=>!removed.has(g.id));for(const a of Object.values(next.assignments))if(removed.has(a.groupId))a.groupId=dest;break;}
 case 'createTag':{const n=clean();uniqueTag(n);next.tags.push({id:newId(),name:n});break;}
 case 'renameTag':{const t=tag(),n=clean();uniqueTag(n,id);t.name=n;break;}
 case 'mergeTag':case 'deleteTag':{tag();if(operation==='mergeTag'&&(target===id||!next.tags.some(t=>t.id===target)))throw Error('Invalid merge target');for(const a of Object.values(next.assignments))a.tagIds=[...new Set(a.tagIds.flatMap(t=>t!==id?[t]:operation==='mergeTag'?[target]:[]))];next.tags=next.tags.filter(t=>t.id!==id);break;}
 default:throw Error('Unknown taxonomy operation');
 }
 saveClassification(next);
}
let library=[],storageOK=true,storageError='',selectedId=null,editorBaseline=F.smoke,editingId=null,formBaseline=null;
const pineVersion=src=>String(src).match(/^\s*\uFEFF?\s*\/\/@version\s*=\s*([56])\b/)?.[1]||null;
const now=()=>new Date().toISOString();
function newId(){return globalThis.crypto?.randomUUID?.()||'script-'+Date.now().toString(36)+'-'+Math.random().toString(36).slice(2);}
function validateRecord(r){if(!r||typeof r!=='object'||typeof r.id!=='string'||!r.id||r.id.length>150||typeof r.name!=='string'||!r.name.trim()||r.name.length>120||typeof r.version!=='string'||!r.version.trim()||r.version.length>60||!CATEGORIES.includes(r.category)||typeof r.source!=='string'||r.source.length>1000000||!pineVersion(r.source)||typeof r.notes!=='string'||r.notes.length>4000||typeof r.locked!=='boolean')throw Error('Invalid library record / unsupported Pine version.');return {id:r.id,name:r.name.trim(),version:r.version.trim(),category:r.category,notes:r.notes,source:r.source,locked:r.locked,builtin:false,created:typeof r.created==='string'?r.created:now(),updated:typeof r.updated==='string'?r.updated:now()};}
function showStorage(){ $('storageStatus').textContent=storageOK?'Saved in this app’s private local storage. Export a backup before reinstalling.':'Storage unavailable or unreadable — use Backup library before closing. '+storageError; $('storageStatus').className=storageOK?'muted':'warn';}
function saveLibrary(){try{localStorage.setItem(LIBKEY,JSON.stringify({schema:SCHEMA,scripts:library.filter(r=>!r.builtin)}));storageOK=true;storageError='';}catch(e){storageOK=false;storageError=String(e.message||e);}showStorage();renderLibrary();return storageOK;}
function readLibrary(){library=BASE.map(r=>({...r}));try{const raw=localStorage.getItem(LIBKEY);if(raw){const o=JSON.parse(raw);if(o.schema!==SCHEMA||!Array.isArray(o.scripts))throw Error('Unknown storage format');const checked=o.scripts.map(validateRecord);const ids=new Set(BASE.map(r=>r.id));for(const r of checked){if(ids.has(r.id)){const b=BASE.find(x=>x.id===r.id);if(b&&b.source===r.source)continue;throw Error('Duplicate saved ID');}ids.add(r.id);library.push(r);}}storageOK=true;}catch(e){storageOK=false;storageError=String(e.message||e);}showStorage();}
const get=id=>library.find(r=>r.id===id);
function msg(s){$('libraryStatus').textContent=s;}
let currentPage='chart',settingsReturn='chart';
function tab(which){if(which==='settings'&&currentPage!=='settings')settingsReturn=currentPage;currentPage=which;const isChart=which==='chart';document.body.classList.toggle('chart-mode',isChart);$('chartPage').hidden=!isChart;$('libraryPage').hidden=isChart;$('pageTitle').textContent=({chart:'Chart',library:'Script Library',editor:'Pine Editor',tester:'Strategy Tester',settings:'Settings'})[which];for(const sec of $('libraryPage').querySelectorAll('section')){if(sec.id==='libraryForm'){if(which!=='library')sec.hidden=true;continue;}sec.hidden=(sec.dataset.page||'library')!==which;}if(which==='library'){if(formBaseline!==null)$('libraryForm').hidden=false;renderLibrary();}window.scrollTo(0,0);if(isChart)requestAnimationFrame(()=>window.dispatchEvent(new Event('resize')));}
function scriptKind(src){const clean=String(src).replace(/\/\*[\s\S]*?\*\//g,'').replace(/^\s*\/\/.*$/gm,'');const m=clean.match(/^\s*(indicator|strategy|study)\s*\(/m);return m?.[1]==='strategy'?'Strategy':m?'Indicator':'Unknown';}
function editorDirty(){return $('editor').value!==editorBaseline;}
function editorInfo(){const r=get(selectedId);$('editorMeta').textContent=(r?`${r.name} · ${r.version}${r.locked?' · Locked reference':''}`:name)+(editorDirty()?' · Unsaved changes':'');}
function openEditor(r){if(editorDirty()&&!confirm('Discard unsaved chart editor changes?'))return false;selectedId=r.id||null;name=r.name+(r.version?' '+r.version:'');$('editor').value=r.source;editorBaseline=r.source;editorInfo();tab('editor');lines();$('editor').scrollIntoView({block:'start'});return true;}
function element(tag,text,cls){const e=document.createElement(tag);if(text!==undefined)e.textContent=text;if(cls)e.className=cls;return e;}
function action(label,fn,cls){const b=element('button',label,cls);b.type='button';b.onclick=fn;return b;}
function download(filename,content,mime){if(!window.STATceExport){msg('Native export unavailable');return;}if(!window.STATceExport.save(filename,mime,content))msg('Export rejected or already pending');}
const safeFile=s=>s.replace(/[^a-zA-Z0-9._-]+/g,'_').slice(0,140)||'script';
function formValues(){return {name:$('libName').value.trim(),version:$('libVersion').value.trim(),category:$('libCategory').value,notes:$('libNotes').value,source:$('libSource').value,locked:$('libLocked').value==='true'};}
function formDirty(){return formBaseline!==null&&JSON.stringify(formValues())!==formBaseline;}
function closeForm(){editingId=null;formBaseline=null;$('libraryForm').hidden=true;$('formStatus').textContent='';}
function confirmForm(){return !formDirty()||confirm('Discard unsaved script details?');}
function openForm(r=null,copy=false,override=null){if(!confirmForm())return;editingId=r&&!copy&&!r.locked?r.id:null;const p=override||r||{name:'',version:'V1.0',category:'Indicator',notes:'',source:'//@version=6\nindicator("New indicator", overlay=true)\nplot(close)\n',locked:false};$('libName').value=p.name;$('libVersion').value=copy&&r?r.version+'-draft':p.version;$('libCategory').value=p.category;$('libNotes').value=p.notes;$('libSource').value=p.source;$('libLocked').value=String(editingId?!!p.locked:false);$('formTitle').textContent=editingId?'Edit draft':copy?'Save as new version':'New script';$('formStatus').textContent='';$('libraryForm').hidden=false;formBaseline=JSON.stringify(formValues());tab('library');$('libraryForm').scrollIntoView({block:'start'});}
function renderLibrary(){const q=$('scriptSearch').value.trim().toLowerCase(),filter=$('scriptFilter').value;const filtered=library.filter(r=>(filter==='all'||(filter==='locked'?r.locked:(['Indicator','Strategy'].includes(filter)?scriptKind(r.source)===filter:r.category===filter)))&&`${r.name} ${r.version} ${r.category} ${r.notes}`.toLowerCase().includes(q));$('libCount').textContent=`${filtered.length} / ${library.length} scripts`;const list=$('scriptList');list.replaceChildren();if(!filtered.length)list.append(element('p','No matching scripts.','muted'));for(const r of filtered){const box=element('article',undefined,'script-card');box.append(element('h3',r.name),element('div',r.version,'muted'));const tags=element('div');for(const t of new Set([scriptKind(r.source),r.category,'Pine v'+pineVersion(r.source),r.locked?'Locked':'Draft',...(r.builtin?['Built-in']:[])]))tags.append(element('span',t,'tag'+(t==='Locked'?' locked':'')));box.append(tags);if(r.notes)box.append(element('p',r.notes,'muted'));box.append(element('div',`${r.source.split(/\r?\n/).length} lines · Updated ${r.updated.slice(0,10)}`,'muted'));const row=element('div',undefined,'row');row.append(action('Open in editor',()=>openEditor(r),'primary'),action('Run on chart',()=>{if(busy){msg('Wait for the current execution to finish.');return;}if(openEditor(r))$('run').click();}),action('New version',()=>openForm(r,true)),action('Export .pine',()=>download(safeFile(r.name+'-'+r.version)+'.pine',r.source,'text/plain')));if(!r.locked){row.append(action('Edit',()=>openForm(r)),action('Lock',()=>{if(confirm('Lock this reference? Future edits require a new version.')){r.locked=true;r.updated=now();if(editingId===r.id)closeForm();saveLibrary();msg('Reference locked.');editorInfo();}}),action('Delete',()=>{if(confirm('Delete this draft from the library?')){library=library.filter(x=>x.id!==r.id);if(editingId===r.id)closeForm();if(selectedId===r.id){selectedId=null;editorInfo();}saveLibrary();msg('Draft deleted.');}},'danger'));}box.append(row);list.append(box);}}
$('homeButton').onclick=()=>{if(busy)return;if(!confirmForm()||editorDirty()&&!confirm('Leave unsaved editor changes?'))return;saveWorkspace();window.STATceExport.home();};$('settingsButton').onclick=()=>{if(busy)return;if(currentPage==='settings'&&settingsReturn==='chart'&&!loaded){start();return;}tab(currentPage==='settings'?settingsReturn:'settings');};$('scriptSearch').oninput=renderLibrary;$('scriptFilter').onchange=renderLibrary;$('newScript').onclick=()=>openForm();$('cancelScript').onclick=()=>{if(confirmForm())closeForm();};
$('saveScript').onclick=()=>{try{const old=get(editingId);if(old?.locked)throw Error('Reference is locked; save a new version.');const v=formValues();if(library.some(x=>x.id!==editingId&&x.name.toLowerCase()===v.name.toLowerCase()&&x.version.toLowerCase()===v.version.toLowerCase()))throw Error('Name and version already exist. Use a unique version.');const r=validateRecord({...v,id:editingId||newId(),created:old?.created||now(),updated:now()});if(old){library=library.map(x=>x.id===r.id?r:x);}else library.push(r);const saved=saveLibrary();closeForm();msg(saved?'Saved '+r.name+' '+r.version:'Saved for this session only. Export a backup.');}catch(e){$('formStatus').textContent=e.message;}};
$('editor').addEventListener('input',editorInfo);$('smoke').onclick=()=>openEditor(get('builtin-smoke'));
$('file').onchange=async e=>{const f=e.target.files[0];if(f){try{if(f.size>1000000)throw Error('Script exceeds 1 MB');const source=await f.text();if(!pineVersion(source))throw Error('Expected Pine v5 or v6');openEditor({name:f.name,version:'',source});}catch(err){note('IMPORT_ERROR',{error:String(err)});}finally{e.target.value='';}}};
$('saveEditor').onclick=()=>{const r=get(selectedId);openForm(r,true,{name:r?.name||name.replace(/\.(pine|txt)$/i,''),version:r?.version||'V1.0',category:r?.category||'Other',notes:r?.notes||'',source:$('editor').value});};
$('importScript').onchange=async e=>{let added=0,skipped=0;const errors=[];for(const f of Array.from(e.target.files)){try{if(f.size>1000000)throw Error('Script exceeds 1 MB');const source=await f.text();if(!pineVersion(source))throw Error('Expected Pine v5/v6 header');if(library.some(r=>r.source===source)){skipped++;continue;}const stem=f.name.replace(/\.(pine|txt)$/i,'').slice(0,120)||'Imported script';const category=/amse/i.test(stem)?'AMSE':/reversal/i.test(stem)?'Reversal':/\bstrategy\s*\(/.test(source)?'Strategy':'Other';let version='Imported',i=2;while(library.some(r=>r.name.toLowerCase()===stem.toLowerCase()&&r.version.toLowerCase()===version.toLowerCase()))version='Imported '+i++;library.push(validateRecord({id:newId(),name:stem,version,category,notes:'Imported from '+f.name,source,locked:false,created:now(),updated:now()}));added++;}catch(err){errors.push(f.name+': '+err.message);}}if(added)saveLibrary();msg(`Imported ${added}; identical skipped ${skipped}.`+(errors.length?'\n'+errors.join('\n'):''));e.target.value='';};
$('backupLibrary').onclick=()=>{download('TCE-Script-Library-'+new Date().toISOString().slice(0,10)+'.json',JSON.stringify({schema:SCHEMA,exported:now(),scripts:library},null,2),'application/json');msg('Backup prepared (includes sources and metadata).');};
$('restoreLibrary').onchange=async e=>{const f=e.target.files[0];if(!f)return;try{if(f.size>20000000)throw Error('Backup exceeds 20 MB');const o=JSON.parse(await f.text());if(o.schema!==SCHEMA||!Array.isArray(o.scripts)||o.scripts.length>1000)throw Error('Invalid backup schema');const all=o.scripts.map(validateRecord);const next=library.map(r=>({...r}));let added=0,skipped=0;for(const r of all){if(next.some(x=>x.name.toLowerCase()===r.name.toLowerCase()&&x.version.toLowerCase()===r.version.toLowerCase()&&x.source===r.source&&x.notes===r.notes&&x.category===r.category&&x.locked===r.locked)){skipped++;continue;}if(next.some(x=>x.id===r.id))r.id=newId();const base=r.version.slice(0,45);let i=2;while(next.some(x=>x.name.toLowerCase()===r.name.toLowerCase()&&x.version.toLowerCase()===r.version.toLowerCase()))r.version=base+'-restored-'+i++;next.push(r);added++;}library=next;saveLibrary();msg(`Restored ${added}; skipped ${skipped}. Existing versions preserved.`);}catch(err){msg('Restore failed: '+err.message);}finally{e.target.value='';}};
window.addEventListener('beforeunload',e=>{if(editorDirty()||formDirty()){e.preventDefault();e.returnValue='';}});

const ed=$('editor');function lines(){ $('lineNumbers').textContent=ed.value.split('\n').map((_,i)=>i+1).join('\n');$('lineNumbers').scrollTop=ed.scrollTop;}ed.addEventListener('input',lines);ed.addEventListener('scroll',lines);$('editorUndo').onclick=()=>{ed.focus();document.execCommand('undo');lines();};$('editorRedo').onclick=()=>{ed.focus();document.execCommand('redo');lines();};$('editorFind').onclick=()=>{const q=prompt('Find in source');if(!q)return;let i=ed.value.indexOf(q,ed.selectionEnd);if(i<0)i=ed.value.indexOf(q);if(i>=0){ed.focus();ed.setSelectionRange(i,i+q.length);}else alert('Not found');};$('editorIndent').onclick=()=>{ed.focus();document.execCommand('insertText',false,'    ');lines();};lines();
if(F.library){if(F.library.schema!==SCHEMA||!Array.isArray(F.library.scripts))throw Error('Invalid bundled library');const ids=new Set(BASE.map(r=>r.id));for(const raw of F.library.scripts){const r=validateRecord(raw);if(ids.has(r.id))throw Error('Duplicate bundled ID');ids.add(r.id);BASE.push({...r,builtin:true,locked:true});}}readLibrary();readClassification();selectedId='builtin-smoke';editorInfo();renderLibrary();disable(false);try{const previous=JSON.parse(localStorage.getItem('tce-last-run:'+capture.sha256)||'[]');if(Array.isArray(previous)&&previous.length<=100){reports.push(...previous);$('log').textContent=reports.map(x=>JSON.stringify(x,null,2)).join('\n');}}catch(e){}const entry=location.hash.slice(1);if(entry==='editor'||entry==='library'){tab(entry);}else if(entry==='tester'){if(!bars.length){tab('tester');tab('settings');return;}try{const saved=JSON.parse(localStorage.getItem(workspaceKey()+':result')||'null');if(saved?.ctx?.strategy&&saved.meta?.captureSha256===capture.sha256)renderStrategyResult(saved.ctx,saved.script,true,saved.meta);}catch(e){note('RESULT_RESTORE_ERROR',{error:String(e)});}tab('tester');if(!$('testerResults').children.length){$('testerStatus').textContent='No saved strategy result for this capture. Run a strategy from the local library.';$('testerResults').append(action('Choose strategy',()=>{tab('library');}));}}else if(bars.length){start();}else{tab('settings');}



function renderStrategyResult(ctx,script,restored=false,meta=null){
 const root=$('testerResults');root.replaceChildren();
 const execution=restored?meta:{...meta,bars:bars.length,captureSha256:capture.sha256,group:F.group,adjustment:F.adjustment,session:F.session};
 const st=ctx?.strategy;
 if(!st||typeof st!=='object'){$('testerStatus').textContent='No native strategy summary returned.';return;}
 $('testerStatus').textContent=script+' — '+F.symbol+' · '+(restored?(meta?.bars??'unknown') : bars.length)+' candles · '+(restored?'saved historical snapshot':'execution snapshot')+(execution?.replay?' · Replay snapshot':'')+'; parity not qualified.';
 const fields={initialCapital:'Initial capital',equity:'Equity',netPnl:'Net profit',openPnl:'Open P&L',grossProfit:'Gross profit',grossLoss:'Gross loss',wins:'Winning trades',losses:'Losing trades',even:'Even trades',maxDrawdown:'Maximum drawdown',maxRunup:'Maximum runup',position:'Position',avgPrice:'Average price',cagr:'CAGR (native units)',sharpe:'Sharpe',sortino:'Sortino',buyHoldPnl:'Buy & hold P&L',buyHoldPct:'Buy & hold (native units)',outperformance:'Outperformance'};
 const fmt=v=>typeof v==='number'&&Number.isFinite(v)?v.toLocaleString(undefined,{maximumFractionDigits:6}):v==null?'—':String(v);
 const table=element('table');for(const [key,label] of Object.entries(fields)){if(!Number.isFinite(st[key]))continue;const row=element('tr');row.append(element('th',label),element('td',fmt(st[key])));table.append(row);}root.append(table);
 const trades=Array.isArray(ctx.trades)?ctx.trades:[];root.append(element('h3','Native trades · '+trades.length));if(!trades.length)root.append(element('p','No trade records returned by engine.'));
 for(const tr of trades){const card=element('div',undefined,'script-card');card.append(element('h3',fmt(tr.id)+' · '+fmt(tr.side)+' · '+(tr.open?'Open':'Closed')));for(const [label,value] of [['Quantity',tr.qty],['Entry price',tr.entry?.price],['Entry time (engine timestamp)',tr.entry?.time],['Exit price',tr.exit?.price],['Exit time (engine timestamp)',tr.exit?.time],['P&L',tr.pnl],['Commission',tr.commission],['Drawdown',tr.maxDrawdown],['Runup',tr.maxRunup]])card.append(element('p',label+': '+fmt(value)));root.append(card);}
 root.append(action('View chart',async()=>{if(!loaded)await start();else tab('chart');}));
 root.append(action('Export native results',()=>download('TCE-strategy-result.json',JSON.stringify({script,symbol:F.symbol,captureSha256:restored?meta?.captureSha256??null:capture.sha256,bars:restored?meta?.bars??null:bars.length,execution,strategy:st,trades,warnings:ctx.warnings||[],qualification:'unverified'},null,2),'application/json')));
 if(!restored&&!execution?.replay)try{localStorage.setItem(workspaceKey()+':result',JSON.stringify({script,meta:execution,ctx:{strategy:st,trades,warnings:ctx.warnings||[]}}));}catch(e){note('RESULT_SAVE_ERROR',{error:String(e)});} note('STRATEGY_RESULT_RETURNED',{script,fields:Object.keys(st),tradeCount:trades.length});
}

function bindReplay(){
 const replay=chart.replay, toggle=$('replayToggle'), panel=$('replayControls'), date=$('replayDate'), status=$('replayStatus');
 if(!replay||!replay.bounds){toggle.disabled=true;return;}
 const iso=t=>new Date(t).toISOString().slice(0,10);
 const bounds=replay.bounds;date.min=iso(bounds.first);date.max=iso(bounds.last);date.value=date.min;
 let starting=false;
 function sync(){const st=replay.state; $('replayStart').disabled=starting||st.active;$('replayPlay').disabled=starting||!st.active;$('replayStep').disabled=starting||!st.active||st.playing;$('replayStop').disabled=starting||!st.active;date.disabled=starting||st.active;$('replayPlay').textContent=st.playing?'Pause':'Play';status.textContent=st.active?'Replay · '+(st.cursorTime==null?'—':iso(st.cursorTime))+' · '+st.remaining+' remaining':'Full saved history';}
 function safe(fn){return async()=>{try{await fn();sync();}catch(e){sync();status.textContent='Replay: '+String(e.message||e);note('REPLAY_ERROR',{error:String(e)});}};}
 toggle.onclick=()=>{panel.hidden=!panel.hidden;chart.resize();};
 $('replayStart').onclick=safe(async()=>{if(starting||replay.state.active)return;const from=Date.parse(date.value+'T23:59:59.999Z');if(!Number.isFinite(from)||date.value<date.min||date.value>=date.max)throw Error('Choose a saved date before the last candle');starting=true;sync();try{await replay.start({from});}finally{starting=false;}});
 $('replayPlay').onclick=safe(()=>replay.state.playing?replay.pause():replay.play(Number($('replaySpeed').value)));
 $('replayStep').onclick=safe(()=>replay.step());
 $('replayStop').onclick=safe(()=>replay.stop());
 $('replaySpeed').onchange=safe(()=>{if(replay.state.playing)replay.play(Number($('replaySpeed').value));});
 for(const event of ['replay:start','replay:step','replay:play','replay:pause','replay:end'])chart.on(event,sync);
 sync();
}

function bindPresetStorage(){
 const presets=chart.indicatorPresets;
 if(!presets||typeof presets.get!=='function'||typeof presets.set!=='function')return;
 const key='AT-STA-TCE-NATIVE-PRESETS-V1';
 try{const raw=localStorage.getItem(key);if(raw!==null){const saved=JSON.parse(raw);if(!saved||typeof saved!=='object'||Array.isArray(saved))throw Error('Invalid saved presets');presets.set(saved);}}catch(e){note('PRESETS_RESTORE_ERROR',{error:String(e)});return;}
 chart.on('indicator:presets',()=>{try{localStorage.setItem(key,JSON.stringify(presets.get()));}catch(e){note('PRESETS_SAVE_ERROR',{error:String(e)});}});
}

function workspaceKey(){return 'AT-STA-TCE-WORKSPACE-V1:'+JSON.stringify([capture.symbol,F.group,F.adjustment,F.session,'1D']);}
function rememberWorkspaceScript(handle,source){workspaceSources.set(handle.id,source);}

function saveWorkspace(){
 if(!workspaceReady||!chart||busy||chart.replay?.state?.active)return;
 try{
 const handles=chart.indicators();const indicators=handles.map(h=>{const source=typeof h.source==='string'?h.source:workspaceSources.get(h.id);if(h.nativeType)return {nativeType:h.nativeType,inputs:h.inputValues(),props:h.propValues(),visible:h.visible};if(!source)throw Error('Untracked native indicator; existing workspace preserved');const record=library.find(r=>r.source===source);return {libraryId:record?.id||null,source:source,inputs:h.inputValues(),props:h.propValues(),visible:h.visible};});
 const drawings=chart.drawings;
 const panels=chart.panes.supported?chart.panes.list().map(p=>({id:p.id,kind:p.kind,heightWeight:p.heightWeight,collapsed:p.collapsed,maximized:p.maximized,members:p.indicators.map(i=>handles.findIndex(h=>h.id===i.id)).filter(i=>i>=0)})):undefined;const state={schema:1,indicators,panels,range:chart.getVisibleRange(),drawings:typeof drawings?.toJSON==='function'?drawings.toJSON():undefined};
 const encoded=JSON.stringify(state);if(encoded!==workspaceLast){localStorage.setItem(workspaceKey(),encoded);workspaceLast=encoded;}
 }catch(e){if(workspaceLast!=='error:'+String(e)){workspaceLast='error:'+String(e);note('WORKSPACE_SAVE_ERROR',{error:String(e)});}}
}
async function bindWorkspace(){
 try{
 const raw=localStorage.getItem(workspaceKey());
 if(raw){const w=JSON.parse(raw);if(w.schema!==1||!Array.isArray(w.indicators))throw Error('Invalid workspace schema');
 const restored=[];for(const i of w.indicators){if(i.nativeType){const h=chart.indicators().find(h=>h.nativeType===i.nativeType&&!restored.includes(h));if(!h)throw Error('Native indicator unavailable: '+i.nativeType);h.setInputs(i.inputs||{});h.setProps(i.props||{});restored.push(h);continue;}const source=i.source||(i.libraryId?get(i.libraryId)?.source:null);if(!source)throw Error('Saved script unavailable');const r=await chart.runIndicator(source);if(!r.ok)throw Error('Saved indicator execution failed');rememberWorkspaceScript(r.handle,source);r.handle.setInputs(i.inputs||{});r.handle.setProps(i.props||{});restored.push(r.handle);}const paneMap=restoreWorkspacePanels(w.panels,restored);restored.forEach((h,i)=>h.setVisible(w.indicators[i].visible!==false));
 if(w.drawings!==undefined){if(typeof chart.drawings?.fromJSON!=='function')throw Error('Native drawing restore unavailable');const remap=value=>Array.isArray(value)?value.map(remap):value&&typeof value==='object'?Object.fromEntries(Object.entries(value).map(([k,v])=>[k,k==='paneId'&&typeof v==='string'?(paneMap.get(v)||v):remap(v)])):value;await chart.drawings.fromJSON(remap(w.drawings));}
 if(w.range)chart.setVisibleRange(w.range);
 workspaceLast=raw;
 }
 try{const saved=JSON.parse(localStorage.getItem(workspaceKey()+':result')||'null');if(saved?.ctx?.strategy&&saved.meta?.captureSha256===capture.sha256){renderStrategyResult(saved.ctx,saved.script,true,saved.meta);}}catch(e){note('RESULT_RESTORE_ERROR',{error:String(e)});} workspaceReady=true;
 workspaceTimer=setInterval(saveWorkspace,2000);
 window.addEventListener('pagehide',saveWorkspace);
 document.addEventListener('visibilitychange',()=>{if(document.hidden)saveWorkspace();});
 }catch(e){note('WORKSPACE_RESTORE_ERROR',{error:String(e)});}
}


function restoreWorkspacePanels(saved,handles){
 const paneMap=new Map([['price','price']]);if(!Array.isArray(saved)||!chart.panes.supported)return paneMap;
 const p=chart.panes, mapped=[];
 for(const group of saved){
 const members=group.members.map(i=>handles[i]).filter(Boolean);
 let id='price';
 if(group.kind!=='price'){
 if(!members.length)continue;
 p.moveIndicator(members[0].id,{newPane:true});
 id=p.list().find(x=>x.indicators.some(i=>i.id===members[0].id))?.id;
 if(!id||id==='price')throw Error('Native pane creation failed');
 }
 for(const h of members.slice(group.kind==='price'?0:1))p.moveIndicator(h.id,id==='price'?'price':{pane:id});
 mapped.push({id,group});if(group.id)paneMap.set(group.id,id);
 }
 for(let i=1;i<mapped.length;i++){const id=mapped[i].id;for(let n=0;n<mapped.length;n++){const pos=p.list().findIndex(x=>x.id===id);if(pos<=i)break;p.move(id,'up');}}
 for(const {id,group} of mapped){if(Number.isFinite(group.heightWeight)&&group.heightWeight>0)p.setHeightWeight(id,group.heightWeight);p.collapse(id,!!group.collapsed);}
 const max=mapped.find(x=>x.group.maximized);if(max)p.maximize(max.id);return paneMap;
}
})().catch(e=>{document.getElementById('chartEmpty').textContent='Local workspace unavailable: '+String(e);});
