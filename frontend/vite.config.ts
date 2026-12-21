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
			adapter: adapter({ fallback: 'index.html' })
		})
	],
	// Development only: the Spring Boot API runs on its own port.
	server: { proxy: { '/api': 'http://localhost:8081' } }
});
