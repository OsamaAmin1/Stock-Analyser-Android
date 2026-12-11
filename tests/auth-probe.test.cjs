const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const src=fs.readFileSync('app/src/main/assets/auth-probe.js','utf8');
let n=0;
function run({flag,logged=false,anon=false,password=false,logout=false,hidden=false,path='/',challenge=false},expected){
 const el={getClientRects:()=>hidden?[]:[{}],closest:()=>null,innerText:logout?'Sign out':'',getAttribute:()=>null};
 const doc={title:challenge?'Access denied':'TradingView',body:{innerText:''},querySelectorAll:s=>s.includes('captcha')?[]:s.includes('--logged')?logged?[el]:[]:s.includes('--anonymous')?anon?[el]:[]:s.includes('password')?password?[el]:[]:logout?[el]:[]};
 const actual=vm.runInNewContext(src,{window:{is_authenticated:flag},document:doc,location:{pathname:path},getComputedStyle:()=>({visibility:'visible',opacity:'1'})});
 assert.equal(actual,expected);n++;
}
run({},'unverified');run({logged:true},'verified');run({anon:true},'login_required');run({flag:true},'verified');run({flag:false},'login_required');run({flag:true,anon:true},'unverified');run({flag:false,logged:true},'unverified');run({password:true,flag:true},'login_required');run({logout:true},'verified');run({logged:true,hidden:true},'unverified');run({path:'/accounts/signin/'},'login_required');run({challenge:true,flag:true},'access_review_required');run({flag:true,path:'/accounts/signin/'},'verified');
console.log('Authentication probe fixtures passed: '+n+'/'+n);