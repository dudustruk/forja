// Forja: faz o app abrir sem internet e buscar a versão nova quando houver internet.
// Seus treinos NÃO ficam aqui: ficam no armazenamento do navegador (localStorage), que este arquivo não toca.
const CACHE='forja-v2';
const BASE=['./','index.html','exercicios.js','manifest.webmanifest','icon-192.png','icon-512.png','icon-maskable-512.png','fonts/inter-400.woff2','fonts/inter-500.woff2','fonts/inter-600.woff2','fonts/inter-700.woff2','fonts/inter-tight-700.woff2'];
self.addEventListener('install',e=>{e.waitUntil((async()=>{
  const c=await caches.open(CACHE);await c.addAll(BASE);
  try{const t=await (await fetch('exercicios.js',{cache:'no-cache'})).text();const imgs=[...new Set(t.match(/img\/[^"']+\.webp/g)||[])];
    await Promise.all(imgs.map(u=>c.add(u).catch(()=>{})))}catch(err){}
  self.skipWaiting()})())});
self.addEventListener('activate',e=>{e.waitUntil((async()=>{for(const k of await caches.keys())if(k!==CACHE)await caches.delete(k);await self.clients.claim()})())});
// Página e lista de exercícios: tenta a internet primeiro (pega a versão nova); sem internet ou lenta, usa a cópia guardada.
async function redePrimeiro(req){
  const c=await caches.open(CACHE);
  const rede=fetch(req,{cache:'no-cache'}).then(r=>{if(r.ok)c.put(req,r.clone());return r});
  const espera=new Promise(res=>setTimeout(res,3500,null));
  try{const r=await Promise.race([rede,espera]);if(r)return r}catch(err){}
  const g=await c.match(req,{ignoreSearch:true})||(req.mode==='navigate'?await c.match('index.html'):null);
  return g||rede;
}
// Fotos e ícones: usa a cópia guardada e atualiza em segundo plano.
async function guardadoPrimeiro(req){
  const c=await caches.open(CACHE);const g=await c.match(req);
  const rede=fetch(req).then(r=>{if(r.ok||r.type==='opaque')c.put(req,r.clone());return r}).catch(()=>null);
  return g||await rede||Response.error();
}
self.addEventListener('fetch',e=>{
  const req=e.request;if(req.method!=='GET')return;
  const u=new URL(req.url);
  if(u.origin===location.origin){
    if(req.mode==='navigate'||/\/(index\.html|exercicios\.js|manifest\.webmanifest)?$/.test(u.pathname)||u.pathname.endsWith('/exercicios.js')||u.pathname.endsWith('/index.html'))e.respondWith(redePrimeiro(req));
    else e.respondWith(guardadoPrimeiro(req));
  }
  // A fonte (Google Fonts) fica por conta do próprio navegador.
});
