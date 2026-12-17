const CACHE_VERSION = 'v5.1.3';
const CACHE_STATIC = `hesab-static-${CACHE_VERSION}`;
const CACHE_MEDIA = `hesab-media-${CACHE_VERSION}`;

const STATIC_ASSETS = [
  './',
  './index.html',
  './backup-saver-bridge.js',
  './manifest.json',
  './icon-192.png',
  './icon-512.png',
  'https://cdn.jsdelivr.net/gh/rastikerdar/vazirmatn@v33.003/Vazirmatn-font-face.css'
];

self.addEventListener('install', event => {
  self.skipWaiting();
  event.waitUntil(
    caches.open(CACHE_STATIC).then(cache => {
      return Promise.all(
        STATIC_ASSETS.map(url =>
          cache.add(url).catch(err => console.warn('cache skip:', url, err))
        )
      );
    })
  );
});

self.addEventListener('activate', event => {
  event.waitUntil(
    caches.keys().then(keys =>
      Promise.all(
        keys.filter(k => k !== CACHE_STATIC && k !== CACHE_MEDIA)
            .map(k => caches.delete(k))
      )
    ).then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', event => {
  const req = event.request;

  if (req.method === 'POST' && req.url.includes('share-target')) {
    event.respondWith(handleShareTarget(req));
    return;
  }

  if (req.method !== 'GET') return;

  if (req.mode === 'navigate' || req.url.endsWith('/') || req.url.includes('index.html')) {
    event.respondWith(
      fetch(req).then(res => {
        const clone = res.clone();
        caches.open(CACHE_STATIC).then(c => c.put(req, clone));
        return res;
      }).catch(() => caches.match(req).then(r => r || caches.match('./index.html')))
    );
    return;
  }

  event.respondWith(
    caches.match(req).then(cached => {
      if (cached) return cached;
      return fetch(req).then(res => {
        if (res && res.status === 200 && (req.url.includes('vazirmatn') || req.url.includes('.woff') || req.url.includes('.css') || req.url.includes('.png'))) {
          const clone = res.clone();
          caches.open(CACHE_STATIC).then(c => c.put(req, clone));
        }
        return res;
      });
    })
  );
});

async function handleShareTarget(request) {
  try {
    const formData = await request.formData();
    const file = formData.get('receipt');
    if (!file || !(file instanceof File)) {
      return Response.redirect('./index.html?share-target=error', 303);
    }
    const mediaCache = await caches.open(CACHE_MEDIA);
    const response = new Response(file, {
      headers: {
        'Content-Type': file.type || 'application/octet-stream',
        'Content-Length': file.size,
        'X-File-Name': encodeURIComponent(file.name || 'shared-file')
      }
    });
    await mediaCache.put('shared-receipt', response);
    return Response.redirect('./index.html?share-target=1', 303);
  } catch (err) {
    console.error('ShareTarget error:', err);
    return Response.redirect('./index.html?share-target=error', 303);
  }
}

self.addEventListener('message', event => {
  if (event.data && event.data.type === 'SKIP_WAITING') {
    self.skipWaiting();
  }
});