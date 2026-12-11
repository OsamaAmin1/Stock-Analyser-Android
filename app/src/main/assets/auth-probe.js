(function(){
 const visible=e=>!!e&&e.getClientRects().length>0&&getComputedStyle(e).visibility==='visible'&&getComputedStyle(e).opacity!=='0'&&!e.closest('[hidden],[aria-hidden=true]');
 const any=s=>[...document.querySelectorAll(s)].some(visible);
 if(/captcha|verify you are human|access denied|just a moment|security verification|too many requests/i.test(document.title+' '+(document.body?.innerText||'').slice(0,600))||any('iframe[src*="captcha"],iframe[src*="challenges.cloudflare.com"]'))return 'access_review_required';
 const password=any('input[type=password]');
 const logged=any('.tv-header__user-menu-button--logged'),anon=any('.tv-header__user-menu-button--anonymous');
 const logout=[...document.querySelectorAll('a[href],button,[role=menuitem]')].some(e=>visible(e)&&(/^(sign out|log out|logout)$/i.test((e.innerText||'').trim())||/^\/accounts\/(signout|logout)\/?$/i.test(e.getAttribute('href')||'')));
 // Only a provider-published boolean authentication flag is inspected; no account object, cookie or token is read.
 const flag=typeof window.is_authenticated==='boolean'?window.is_authenticated:null;
 if(password)return 'login_required';
 if((flag===true||logged||logout)&&!anon&&flag!==false)return 'verified';
 if((flag===false||anon)&&!logged&&!logout&&flag!==true)return 'login_required';
 if(location.pathname.startsWith('/accounts/signin')&&flag!==true)return 'login_required';
 return 'unverified';
})()