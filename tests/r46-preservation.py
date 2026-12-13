import subprocess,pathlib,hashlib,json
root=pathlib.Path(__file__).resolve().parent.parent
base='f464764793b5131ec9084f4810833c01a59adaa0'
# Acquisition/parser assets and old tests must remain byte-identical to the exact R44 commit.
allowed={'build.gradle','app/build.gradle','app/src/main/AndroidManifest.xml','app/src/main/java/com/stockanalyser/privateapp/MainActivity.java','.github/workflows/build-apk.yml'}
for p in subprocess.check_output(['git','ls-tree','-r','--name-only',base],cwd=root).decode().splitlines():
 if p in allowed:continue
 old=subprocess.check_output(['git','show',base+':'+p],cwd=root)
 assert (root/p).read_bytes()==old,p
host='app/src/main/java/com/stockanalyser/privateapp/MainActivity.java'
old=subprocess.check_output(['git','show',base+':'+host],cwd=root).decode();new=(root/host).read_text()
# The only acquisition-host changes are UI launch affordances, not capture or transformation logic.
new=new.replace(' private Button openWorkspace;','')
start=new.index('        openWorkspace=new Button(this);');end=new.index('        manualControls=new LinearLayout(this);',start)
new=new[:start]+new[end:]
for line in ['        openWorkspace.setVisibility(View.GONE);\n','        openWorkspace.setVisibility(View.VISIBLE);\n','        if(!restoring)openWorkspace.performClick();\n']:
 new=new.replace(line,'')
new=new.replace('private void fail(String msg){openWorkspace.setVisibility(View.GONE);','private void fail(String msg){')
assert new==old,'R44 MainActivity changed outside workspace navigation'
print('PASS: all R44 inherited acquisition files and capture logic preserved')
