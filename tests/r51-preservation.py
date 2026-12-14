"""Compare acquisition methods and immutable source files against exact R48 revision."""
import pathlib,hashlib,subprocess,sys,json
root=pathlib.Path(__file__).resolve().parent.parent
base='453180d2a8c35f30eefd85e8058a03802e870017'
oldroot=pathlib.Path(sys.argv[1]) if len(sys.argv)>1 else None
if oldroot:
 old={str(p.relative_to(oldroot)):p.read_bytes() for p in oldroot.rglob('*') if p.is_file()}
else:
 old={p:subprocess.check_output(['git','show',base+':'+p],cwd=root) for p in subprocess.check_output(['git','ls-tree','-r','--name-only',base],cwd=root).decode().splitlines()}
changed_allowed={'.github/workflows/build-apk.yml','app/build.gradle','app/src/main/AndroidManifest.xml','app/src/main/assets/home.html','app/src/main/assets/workspace.html','app/src/main/assets/local/index.html','app/src/main/java/com/stockanalyser/privateapp/MainActivity.java','app/src/main/java/com/stockanalyser/privateapp/WorkspaceActivity.java','app/src/main/java/com/stockanalyser/privateapp/CaptureExport.java','app/src/main/java/com/stockanalyser/privateapp/HtmlReport.java','tests/HtmlReportTest.java'}
changed=[]
for p,b in old.items():
 assert (root/p).is_file(),p
 if (root/p).read_bytes()!=b:
  assert p in changed_allowed,p;changed.append(p)
assert set(changed)==changed_allowed,(changed,changed_allowed)
# Exact method slices, including all acquisition schedule, parsing, stages, native collector checks and callback guards.
p='app/src/main/java/com/stockanalyser/privateapp/MainActivity.java'
a=old[p].decode();b=(root/p).read_text()
for first,last in [('    private void captureManual()', '    private void showProgress('),('    private void scheduleAcquisition()', '    private void manualFallback('),('    private java.util.List<FinancialRun.Stage> readFinancialPlan()', '    private void accept(JSONObject x)throws'),('    private byte[] currentExport()', '    @Override protected void onActivityResult(')]:
 assert a[a.index(first):a.index(last)]==b[b.index(first):b.index(last)],first
# Original native acceptance and source provenance logic unchanged up to the Home-only handoff.
first='    private void accept(JSONObject x,boolean restoring)';last='        if(!restoring)openWorkspace.performClick();'
assert a[a.index(first):a.index(last)]==b[b.index(first):b.index('        if(!restoring){\n            try{byte[] bytes=ExportBytes.encode(exportJson);activeHash=library.save(bytes);')]
print('PASS:',len(old)-len(changed),'/',len(old),'R48 inherited source files byte-identical; 11 bounded host/UI/build/test changes; acquisition method and acceptance logic preserved')
