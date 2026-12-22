<!-- The app has no address bar when installed, so an error page needs its own way back. -->
<script lang="ts">
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
	import D20 from '#lib/D20.svelte';
</script>

<svelte:head>
	<title>{page.status} · D&D 5e Character Sheet</title>
</svelte:head>

<main>
	<h1><D20 size={44} /> {page.status}</h1>
	<p>{page.error?.message}</p>
	<p><a href={resolve('/')}>All characters</a></p>
</main>

<style>
	main {
		max-width: 40rem;
		margin: 0 auto;
		padding: 1rem;
	}
	h1 {
		display: flex;
		align-items: center;
		gap: 0.75rem;
	}
</style>
