// عامل الخدمة: يحفظ ملفات التطبيق للعمل دون إنترنت (نسخة الويب/آيفون/أي منصة). لا يعترض إلا طلبات نفس الموقع.
const V = 'anwar-v1';
const SHELL = ['./', 'index.html', 'feedback-config.js', 'manifest.webmanifest', 'icons/icon-192.png', 'icons/icon-512.png', 'img/imam-ali-shrine.png'];
self.addEventListener('install', (e) => { e.waitUntil(caches.open(V).then((c) => c.addAll(SHELL)).then(() => self.skipWaiting())); });
self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys().then((ks) => Promise.all(ks.filter((k) => k.startsWith('anwar-v') && k !== V).map((k) => caches.delete(k)))).then(() => self.clients.claim()));
});
async function sliceRange(req, res) {
  const m = /bytes=(\d+)-(\d*)/.exec(req.headers.get('range') || ''); if (!m) return res;
  const buf = await res.arrayBuffer(), s = +m[1], e = m[2] ? Math.min(+m[2], buf.byteLength - 1) : buf.byteLength - 1;
  return new Response(buf.slice(s, e + 1), { status: 206, statusText: 'Partial Content', headers: { 'Content-Type': res.headers.get('Content-Type') || 'audio/mpeg', 'Content-Range': 'bytes ' + s + '-' + e + '/' + buf.byteLength, 'Content-Length': String(e - s + 1) } });
}
self.addEventListener('fetch', (e) => {
  const r = e.request; if (r.method !== 'GET') return;
  const u = new URL(r.url); if (u.origin !== location.origin) return;
  e.respondWith((async () => {
    const c = await caches.open(V), hit = await c.match(r.url, { ignoreSearch: true });
    if (r.headers.has('range')) return hit ? sliceRange(r, hit) : fetch(r);
    const net = fetch(r).then((res) => { if (res.status === 200 && res.type === 'basic') c.put(r.url, res.clone()); return res; }).catch(() => hit);
    return hit || net;
  })());
});
