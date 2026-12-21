import adapter from '@sveltejs/adapter-static';
import { sveltekit } from '@sveltejs/kit/vite';
import { defineConfig } from 'vite';

export default defineConfig({
	plugins: [
		sveltekit({
			compilerOptions: {
				// Force runes mode for the project, except for libraries. Can be removed in svelte 6.
				runes: ({ filename }) =>
					filename.split(/[/\\]/).includes('node_modules') ? undefined : true
			},
			// SPA: unknown paths are served index.html, then the client-side router takes over.
			adapter: adapter({ fallback: 'index.html' }),
			// The page runs and shows only files of its own (ADR 19). SvelteKit adds the hash of the one
			// script it writes into the page, and the policy goes into index.html as a meta tag.
			csp: {
				mode: 'hash',
				directives: {
					'default-src': ['self'],
					'script-src': ['self'],
					// Only the inline style that hides SvelteKit's announcer of page changes for screen readers. Its
					// hash changes only if SvelteKit changes that style; the CSP then blocks it, and the console says so.
					'style-src-attr': [
						'unsafe-hashes',
						'sha256-S8qMpvofolR8Mpjy4kQvEm7m1q8clzU4dfDH0AmvZjo='
					],
					'object-src': ['none'],
					'base-uri': ['self'],
					'form-action': ['self']
				}
			}
		})
	],
	// Development only: the Spring Boot API runs on its own port. The login paths go there too, so
	// Discord sends the player back to this port and the session cookie belongs to it.
	server: {
		proxy: Object.fromEntries(
			// Not the short form, which rewrites the Host header and so the address Discord returns to.
			['/api', '/oauth2', '/login/oauth2', '/logout'].map((path) => [
				path,
				{ target: 'http://localhost:8081' }
			])
		)
	}
});
