// Keeps the app itself in the browser, so it starts without a connection (ADR 18). The characters are
// kept apart from it, in the cache of lib/offline.svelte.ts, which this worker never touches.
import { version } from '$app/env';
import { assets, immutable } from '$app/manifest';

const worker = self as unknown as ServiceWorkerGlobalScope;
const APP = `app-${version}`;
/** The code, the static files, and the page every path of the app starts from. */
const ASSETS = [...immutable, ...assets, { path: '/' }].map(
	({ path }) => new URL(path, worker.location.href).pathname
);

worker.addEventListener('install', (event) => {
	event.waitUntil(caches.open(APP).then((cache) => cache.addAll(ASSETS)));
});

worker.addEventListener('activate', (event) => {
	event.waitUntil(
		caches
			.keys()
			.then((keys) =>
				Promise.all(
					keys
						.filter((key) => key.startsWith('app-') && key !== APP)
						.map((key) => caches.delete(key))
				)
			)
	);
});

/** The kept page, when the server does not answer. */
async function app(answer?: Response): Promise<Response> {
	return (await caches.match('/', { cacheName: APP })) ?? answer ?? Response.error();
}

worker.addEventListener('fetch', (event) => {
	const url = new URL(event.request.url);
	if (event.request.method !== 'GET' || url.origin !== worker.location.origin) {
		return;
	}
	if (url.pathname !== '/' && ASSETS.includes(url.pathname)) {
		event.respondWith(caches.match(url.pathname).then((kept) => kept ?? fetch(event.request)));
	} else if (
		event.request.mode === 'navigate' &&
		!/^\/(api|oauth2|login|logout)\//.test(url.pathname)
	) {
		// The server first, so a new version shows at once; the API and the login are never answered from here.
		event.respondWith(
			fetch(event.request)
				.then((answer) => ([502, 503, 504].includes(answer.status) ? app(answer) : answer))
				.catch(() => app())
		);
	}
});
