# 19. Content Security Policy and caching

Date: 2026-12-21. Status: accepted

## Context

M6 left two gaps: the app sends no Content Security Policy, and browsers keep no file of the frontend (ADR 17), because Spring Security marks every answer `no-store`. A CSP tells the browser where a page may load scripts, styles and images from; if an attacker ever got text of theirs run as code, it would not run. The frontend is a static SPA (ADR 4): its `index.html` holds one inline script that starts the app, and its content changes with every build.

## Decisions

**SvelteKit writes the CSP into `index.html` as a meta tag.** It adds the hash of its inline start script at each build, so the policy always fits. Scripts, styles, images, fonts and requests may come from the app's own origin only; plugins (`object-src`) are refused, and `<base>` and forms may only point to the app itself. Rejected: the CSP as a header from Spring Boot, which would cover every answer, but needs the hash handed from the frontend build to the backend, or inline scripts allowed altogether, which takes most of the protection away. In development, SvelteKit sends the same policy as a header and allows inline styles, which Vite needs.

**No inline styles and no `data:` images.** The one inline style, of the wrapper in `app.html`, moved to `app.css`; the favicon is a file in `static/` instead of being embedded by Vite. One exception remains, allowed by its hash: the inline style with which SvelteKit hides its announcer of page changes for screen readers.

**Being framed by other sites stays refused by Spring Security's `X-Frame-Options: DENY`.** A meta tag cannot carry `frame-ancestors`.

**Spring Boot lets browsers keep the built files under `/_app/immutable/` for a year** (`Cache-Control: public, max-age=31536000, immutable`). The build names these files by their content, so a new version never reuses a name. Everything else keeps `no-store`, so `index.html` and the service worker always come fresh, and a new version shows at once. Rejected: the header in Caddy, two lines, but only behind Caddy, and not checked by the tests.

## Consequences

- A script or style from another origin, an inline script or an inline style does not run. New third-party content, such as a font from a CDN, needs the policy changed in `vite.config.ts`.
- The policy covers the page; the JSON of the API needs none, because the browser never runs it.
- Browsers without the service worker load the program files once per version.
