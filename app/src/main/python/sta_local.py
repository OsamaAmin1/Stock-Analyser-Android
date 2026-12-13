"""Execute unchanged standard-library Python CLI scripts with isolated stdio/module scope."""
import contextlib, io, json, os, pathlib, runpy, sys, threading, traceback
_lock = threading.RLock()

def invoke(root, script, args_json, stdin):
    with _lock:
        root = pathlib.Path(root).resolve()
        target = (root / script).resolve()
        if root not in target.parents or target.suffix != '.py' or not target.is_file():
            return json.dumps({'status':1,'stdout':'','stderr':'SCRIPT_OUTSIDE_RUNTIME'})
        args = json.loads(args_json)
        if not isinstance(args,list) or not all(isinstance(x,str) for x in args):
            return json.dumps({'status':1,'stdout':'','stderr':'INVALID_ARGUMENTS'})
        out, err = io.StringIO(), io.StringIO()
        saved = (sys.argv, sys.path[:], sys.stdin, sys.dont_write_bytecode, os.getcwd())
        modules = dict(sys.modules)
        status = 0
        try:
            sys.argv = [str(target), *args]; sys.path.insert(0,str(target.parent)); sys.stdin=io.StringIO(stdin);sys.dont_write_bytecode=True
            os.chdir(target.parent)
            with contextlib.redirect_stdout(out),contextlib.redirect_stderr(err):
                try: runpy.run_path(str(target),run_name='__main__')
                except SystemExit as e:
                    status=e.code if isinstance(e.code,int) else (0 if e.code is None else 1)
                    if isinstance(e.code,str): print(e.code,file=err)
                except BaseException:
                    status=1;traceback.print_exc(file=err)
        finally:
            sys.argv, oldpath, sys.stdin, sys.dont_write_bytecode, cwd = saved;sys.path[:]=oldpath;os.chdir(cwd)
            # Each original CLI normally gets a fresh interpreter. Remove modules loaded from the locked tree.
            for name, module in list(sys.modules.items()):
                file=getattr(module,'__file__',None)
                if file:
                    try: inside=root in pathlib.Path(file).resolve().parents
                    except (OSError,ValueError): inside=False
                    if inside:
                        if name in modules: sys.modules[name]=modules[name]
                        else: sys.modules.pop(name,None)
            for name,module in modules.items():
                if name not in sys.modules: sys.modules[name]=module
        return json.dumps({'status':status,'stdout':out.getvalue(),'stderr':err.getvalue()},ensure_ascii=False)
