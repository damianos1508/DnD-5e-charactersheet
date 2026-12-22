<script lang="ts">
	import { resolve } from '$app/paths';
	import { page } from '$app/state';
	import {
		deleteCharacter,
		listCharacters,
		logout,
		me,
		type CharacterSummary,
		type Me
	} from '#lib/api.js';
	import { addCharacters, charactersAsText } from '#lib/backup.js';
	import D20 from '#lib/D20.svelte';
	import Failure from '#lib/Failure.svelte';
	import { isOffline } from '#lib/offline.svelte.js';

	let characters = $state<CharacterSummary[]>([]);
	let who = $state<Me | null>(null);
	let error = $state.raw<unknown>(null);
	let backupError = $state.raw<unknown>(null);
	let picker = $state<HTMLInputElement>();
	let adding = $state(false); // one file at a time
	let added = $state(0);

	async function attempt(
		action: () => Promise<void>,
		report = (cause: unknown) => {
			error = cause;
		}
	) {
		try {
			report(null);
			await action();
		} catch (cause) {
			report(cause);
		}
	}
	/** Shown beside the buttons of the backup, which a long list pushes far down. */
	const besideBackup = (cause: unknown) => {
		backupError = cause;
	};

	const offline = $derived(isOffline());

	function load() {
		void attempt(async () => {
			who = await me();
			characters = await listCharacters();
		});
	}
	load();

	function leave() {
		void attempt(async () => {
			await logout();
			window.location.reload(); // forgets who was logged in
		});
	}

	function remove(character: CharacterSummary) {
		if (!confirm(`Delete ${character.name || 'this character'}? This cannot be undone.`)) {
			return;
		}
		void attempt(async () => {
			await deleteCharacter(character.id);
			characters = characters.filter((c) => c.id !== character.id);
		});
	}

	function saveToFile() {
		void attempt(async () => {
			const link = document.createElement('a');
			link.href = URL.createObjectURL(
				new Blob([await charactersAsText()], { type: 'application/json' })
			);
			link.download = `characters-${new Date().toLocaleDateString('sv')}.json`; // Swedish: 2026-12-31
			link.click();
		}, besideBackup);
	}

	function loadFromFile(input: HTMLInputElement) {
		const file = input.files?.[0];
		if (!file) {
			return;
		}
		adding = true;
		added = 0;
		void attempt(async () => {
			added = await addCharacters(await file.text());
			characters = await listCharacters();
		}, besideBackup).finally(() => {
			adding = false;
			input.value = ''; // or choosing the same file again would do nothing
		});
	}
</script>

<svelte:head>
	<title>D&D 5e Character Sheet</title>
</svelte:head>
<svelte:window ononline={load} />

<main class="list">
	<h1 class="brand"><D20 size={44} /> Character Sheet</h1>
	{#if page.url.searchParams.get('login') === 'failed'}
		<p class="problems" role="alert">The login with Discord did not work or was cancelled.</p>
	{/if}
	{#if offline}
		<p class="account" role="status">
			Offline: these are the copies kept in this browser, to read only.
			<button type="button" onclick={load}>Try again</button>
		</p>
	{:else if who?.loginEnabled}
		<p class="account">
			{#if who.name}
				Logged in as {who.name}.
				<button type="button" onclick={leave}>Log out</button>
			{:else}
				As a guest, your characters stay in this browser.
				<!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- a server route, not a page -->
				<a href="/oauth2/authorization/discord" data-sveltekit-reload>Log in with Discord</a>
				to keep them in your account, also on other devices.
			{/if}
		</p>
	{/if}
	<h2>Your characters</h2>
	<Failure {error} />
	<ul>
		{#each characters as character (character.id)}
			<li>
				<a href={resolve('/characters/[id]', { id: character.id })}>
					{character.name || 'Unnamed'}
				</a>
				{#if !offline}
					<button
						type="button"
						class="remove"
						aria-label="Delete {character.name}"
						onclick={() => remove(character)}
					>
						×
					</button>
				{/if}
			</li>
		{:else}
			<li class="muted">No characters yet.</li>
		{/each}
	</ul>
	{#if !offline}
		<a class="new" href={resolve('/characters/new')}>New character</a>
	{/if}

	<h2>Backup</h2>
	<p class="muted">
		Save all your characters to a file from time to time. Loading a file adds its characters to the
		list and changes none that are there.
	</p>
	<div class="row">
		{#if characters.length}
			<button type="button" onclick={saveToFile}>Save to a file</button>
		{/if}
		{#if !offline}
			<button type="button" disabled={adding} onclick={() => picker?.click()}>
				{adding ? 'Loading …' : 'Load from a file'}
			</button>
			<input
				bind:this={picker}
				type="file"
				accept=".json"
				aria-label="File with characters"
				hidden
				onchange={(event) => loadFromFile(event.currentTarget)}
			/>
		{/if}
	</div>
	<Failure error={backupError} />
	<p role="status">{added ? `Characters added: ${added}` : ''}</p>

	<footer>
		This work includes material taken from the System Reference Document 5.1 ("SRD 5.1") by Wizards
		of the Coast LLC and available at
		<a href="https://dnd.wizards.com/resources/systems-reference-document">dnd.wizards.com</a>. The
		SRD 5.1 is licensed under the
		<a href="https://creativecommons.org/licenses/by/4.0/legalcode">
			Creative Commons Attribution 4.0 International License
		</a>. Fetched through <a href="https://open5e.com">Open5e</a>.
	</footer>
</main>

<style>
	.list {
		max-width: 40rem;
		margin: 0 auto;
		padding: 1rem;
	}
	.brand {
		display: flex;
		align-items: center;
		gap: 0.75rem;
		margin: 0.5rem 0 2rem;
	}
	/* A ledger: one ruled line per character. */
	ul {
		list-style: none;
		padding: 0;
		margin: 0 0 1.5rem;
		border-top: 1px solid var(--rule-soft);
	}
	li {
		display: flex;
		align-items: center;
		justify-content: space-between;
		border-bottom: 1px solid var(--rule-soft);
	}
	li a {
		flex: 1;
		padding: 0.75rem 0.25rem;
		font-family: var(--display);
		font-size: 1.1rem;
		text-decoration: none;
		overflow-wrap: anywhere;
	}
	li a:hover {
		text-decoration: underline;
	}
	li.muted {
		padding: 0.75rem 0.25rem;
	}
	.row {
		margin-bottom: 0.75rem;
	}
	/* Looks like the primary button; it is a link because it only goes to the next page. */
	.new {
		display: inline-block;
		padding: 0.4rem 0.75rem;
		background: var(--accent);
		color: var(--bg);
		text-decoration: none;
	}
	h2:not(:first-of-type) {
		margin-top: 2.5rem;
	}
	.account {
		color: var(--muted);
	}
	footer {
		margin-top: 3rem;
		font-size: 0.8rem;
		color: var(--muted);
	}
</style>
