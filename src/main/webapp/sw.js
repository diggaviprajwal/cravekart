/**
 * CraveKart Offline App Shell Service Worker
 */
var CACHE_NAME = 'cravekart-shell-v8';
var SHELL_ASSETS = [
  './css/style.css',
  './js/motion.js',
  './js/ui-kit.js',
  './js/app.js',
  './js/map-service.js',
  './js/i18n.js',
  './images/logo.svg',
  './manifest.json'
];

self.addEventListener('install', function (event) {
  event.waitUntil(
    caches.open(CACHE_NAME).then(function (cache) {
      return cache.addAll(SHELL_ASSETS).catch(function () {});
    })
  );
  self.skipWaiting();
});

self.addEventListener('activate', function (event) {
  event.waitUntil(
    caches.keys().then(function (keys) {
      return Promise.all(
        keys.filter(function (k) { return k !== CACHE_NAME; }).map(function (k) { return caches.delete(k); })
      );
    })
  );
  self.clients.claim();
});

self.addEventListener('fetch', function (event) {
  if (event.request.method !== 'GET') return;
  var url = event.request.url;
  if (url.indexOf('/css/') !== -1 || url.indexOf('/js/') !== -1 || url.indexOf('/images/') !== -1) {
    event.respondWith(
      caches.match(event.request).then(function (cached) {
        return cached || fetch(event.request).then(function (resp) {
          if (resp && resp.status === 200) {
            var copy = resp.clone();
            caches.open(CACHE_NAME).then(function (c) { c.put(event.request, copy); });
          }
          return resp;
        });
      })
    );
    return;
  }
  event.respondWith(
    fetch(event.request).catch(function () {
      if (self.navigator && self.navigator.onLine === false && event.request.mode === 'navigate') {
        return caches.match('./offline').then(function (m) {
          return m || new Response('Offline', { status: 503 });
        });
      }
      return caches.match(event.request).then(function (m) {
        return m || Response.error();
      });
    })
  );
});
