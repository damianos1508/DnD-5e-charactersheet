<script lang="ts">
	import '@fontsource-variable/cinzel';
	import '../app.css';
	import { page } from '$app/state';
	import type { LayoutProps } from './$types';

	let { children }: LayoutProps = $props();
</script>

<!-- A jump in the history from one character to another would keep the page, with the first one still in it. -->
{#key page.params.id}
	{@render children()}
{/key}
