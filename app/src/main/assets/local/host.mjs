// Narrow, offline runtime compatibility boundary. No trading formulas.
const origin=location.origin;
const adapter=globalThis.STALocal;
if(!adapter)throw Error('LOCAL_ENGINE_BRIDGE_REQUIRED');
const enc=new TextEncoder(),dec=new TextDecoder();
export function normalize(v){const u=new URL(String(v),origin+'/');if(u.origin!==origin||u.search||u.hash)throw Error('LOCAL_PATH_REQUIRED');const s=decodeURIComponent(u.pathname);if(s.includes('\\')||s.split('/').includes('..'))throw Error('UNSAFE_PATH');return s;}
export function decode(s){const b=atob(s),a=new Uint8Array(b.length);for(let i=0;i<b.length;i++)a[i]=b.charCodeAt(i);return a;}
export function base64(a){let s='';for(let i=0;i<a.length;i+=8192)s+=String.fromCharCode(...a.subarray(i,i+8192));return btoa(s);}
export class Bytes extends Uint8Array{toString(encoding='utf8'){if(encoding==='hex')return Array.from(this,x=>x.toString(16).padStart(2,'0')).join('');if(encoding==='base64')return base64(this);if(!['utf8','utf-8'].includes(encoding))throw Error('UNSUPPORTED_ENCODING');return dec.decode(this);}}
export function bytes(x){return typeof x==='string'?enc.encode(x):x instanceof Uint8Array?x:new Uint8Array(x);}
const cache=new Map(), hashes=new WeakMap();
export function readFileSync(p,encoding){const key=normalize(p);let data=cache.get(key);if(!data){const answer=JSON.parse(adapter.read(key));if(answer.error)throw Error(answer.error+':'+key);data=new Bytes(decode(answer.bytes));cache.set(key,data);if(answer.sha256)hashes.set(data,answer.sha256);}return encoding?data.toString(typeof encoding==='string'?encoding:encoding.encoding):data;}
export function existsSync(p){try{readFileSync(p);return true;}catch{return false;}}
export const fs={readFileSync,existsSync};
export const promises={readFile:async(p,e)=>readFileSync(p,e),access:async(p)=>{readFileSync(p);}};
// SHA-256 adapter: immutable source file digests supplied by the native bridge; all other inputs hashed using standard SHA-256.
const K=new Uint32Array([0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2]);
const rot=(x,n)=>(x>>>n)|(x<<(32-n));
export function sha256(a){a=bytes(a);const n=a.length,len=Math.ceil((n+9)/64)*64,p=new Uint8Array(len);p.set(a);p[n]=128;const view=new DataView(p.buffer);view.setUint32(len-8,Math.floor(n/0x20000000));view.setUint32(len-4,(n*8)>>>0);let H=new Uint32Array([0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19]);const w=new Uint32Array(64);for(let k=0;k<len;k+=64){for(let i=0;i<16;i++)w[i]=view.getUint32(k+i*4);for(let i=16;i<64;i++){let x=w[i-15],y=w[i-2];w[i]=(w[i-16]+(rot(x,7)^rot(x,18)^(x>>>3))+w[i-7]+(rot(y,17)^rot(y,19)^(y>>>10)))>>>0;}let [a,b,c,d,e,f,g,h]=H;for(let i=0;i<64;i++){const t=(h+(rot(e,6)^rot(e,11)^rot(e,25))+((e&f)^(~e&g))+K[i]+w[i])>>>0,u=((rot(a,2)^rot(a,13)^rot(a,22))+((a&b)^(a&c)^(b&c)))>>>0;h=g;g=f;f=e;e=(d+t)>>>0;d=c;c=b;b=a;a=(t+u)>>>0;}[a,b,c,d,e,f,g,h].forEach((x,i)=>H[i]=(H[i]+x)>>>0);}return Array.from(H,x=>x.toString(16).padStart(8,'0')).join('');}
export function createHash(name){if(name!=='sha256')throw Error('UNSUPPORTED_HASH');let parts=[];return {update(x){parts.push(x);return this;},digest(encoding){if(encoding!=='hex')throw Error('UNSUPPORTED_DIGEST');if(parts.length===1&&hashes.has(parts[0]))return hashes.get(parts[0]);let data=parts.map(bytes),out=new Uint8Array(data.reduce((s,x)=>s+x.length,0)),i=0;for(const p of data){out.set(p,i);i+=p.length;}return sha256(out);}};}
export function fileURLToPath(u){return normalize(u);}
export function pathToFileURL(p){return new URL(normalize(p),origin);}
export const path={resolve:(...p)=>normalize(p.join('/')),join:(...p)=>normalize(p.join('/')),dirname:p=>normalize(p).replace(/\/[^/]*$/,'')||'/',basename:p=>normalize(p).split('/').at(-1)};
export function spawnSync(command,args,options){if(command!=='python'||!Array.isArray(args)||!args.length||typeof options?.input!=='string')throw Error('UNSUPPORTED_LOCAL_PROCESS');const response=JSON.parse(adapter.python(normalize(args[0]),JSON.stringify(args.slice(1)),options.input));if(response.stdout?.length>(options.maxBuffer??1048576))throw Error('LOCAL_PYTHON_OUTPUT_TOO_LARGE');return response;}
export function spawn(){throw Error('EXTERNAL_PROCESS_DISABLED');}
export function isDeepStrictEqual(a,b){if(Object.is(a,b))return true;if(!a||!b||typeof a!=='object'||typeof b!=='object'||Object.getPrototypeOf(a)!==Object.getPrototypeOf(b))return false;if(Array.isArray(a)&&a.length!==b.length)return false;const ak=Reflect.ownKeys(a),bk=Reflect.ownKeys(b);return ak.length===bk.length&&ak.every(k=>Object.hasOwn(b,k)&&isDeepStrictEqual(a[k],b[k]));}
// Only inert JSON input and trusted modules. Proxy-sensitive evidence must fail closed in this host.
export const types={isProxy(x){if(x!==null&&typeof x==='object')throw Error('PROXY_SENSITIVE_EVIDENCE_REQUIRES_NATIVE_NODE_HOST');return false;}};
export function gunzipSync(){throw Error('COMPRESSED_FILE_IMPORT_NOT_SUPPORTED_IN_LOCAL_HOST');}
export function gzipSync(){throw Error('COMPRESSED_FILE_EXPORT_NOT_SUPPORTED_IN_LOCAL_HOST');}
export const processShim={argv:[],env:{AT_STA_PYTHON:'python',PYTHONDONTWRITEBYTECODE:'1'},execPath:'disabled'};
