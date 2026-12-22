<script lang="ts">
	import { resolve } from '$app/paths';
	import { FullError, LoggedOutError, OfflineError, RefusedError } from './api';
	import { FileError } from './backup';

	/** What a request threw, or null while all is well. */
	let { error }: { error: unknown } = $props();
</script>

{#if error}
	<p class="problems" role="alert">
		{#if error instanceof OfflineError}
			The server is not reachable. Try again in a moment.
		{:else if error instanceof LoggedOutError}
			You are logged out.
			<!-- In a new tab, so that nothing entered here is lost. -->
			<!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- a server route, not a page -->
			<a href="/oauth2/authorization/discord" target="_blank">Log in again in a new tab</a>, then
			try again here.
		{:else if error instanceof FullError}
			Your account is full. Delete a character you no longer need
			<a href={resolve('/')} target="_blank">in a new tab</a>, then try again here.
		{:else if error instanceof FileError}
			This file does not hold characters saved by this app. Nothing was added.
		{:else if error instanceof RefusedError}
			The server does not accept these entries. Check the numbers, such as a quantity or a roll.
		{:else}
			That did not work. Try again in a moment.
		{/if}
	</p>
{/if}
