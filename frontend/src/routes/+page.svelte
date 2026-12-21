<script lang="ts">
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import {
		createCharacter,
		deleteCharacter,
		listCharacters,
		type CharacterSummary
	} from '#lib/api.js';
	import D20 from '#lib/D20.svelte';

	let characters = $state<CharacterSummary[]>([]);
	let error = $state('');

	async function attempt(action: () => Promise<void>) {
		try {
			error = '';
			await action();
		} catch {
			error = 'The server is not reachable. Try again in a moment.';
		}
	}

	void attempt(async () => {
		characters = await listCharacters();
	});

	function create() {
		void attempt(async () => {
			const { id } = await createCharacter('New character');
			await goto(resolve('/characters/[id]', { id }));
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
</script>

<svelte:head>
	<title>D&D 5e Character Sheet</title>
</svelte:head>

<main class="list">
	<h1 class="brand"><D20 size={44} /> Character Sheet</h1>
	<h2>Your characters</h2>
	{#if error}<p class="problems" role="alert">{error}</p>{/if}
	<ul>
		{#each characters as character (character.id)}
			<li>
				<a href={resolve('/characters/[id]', { id: character.id })}>
					{character.name || 'Unnamed'}
				</a>
				<button
					type="button"
					class="remove"
					aria-label="Delete {character.name}"
					onclick={() => remove(character)}
				>
					×
				</button>
			</li>
		{:else}
			<li class="muted">No characters yet.</li>
		{/each}
	</ul>
	<button type="button" class="primary" onclick={create}>New character</button>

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
	}
	li a:hover {
		text-decoration: underline;
	}
	li.muted {
		padding: 0.75rem 0.25rem;
	}
	footer {
		margin-top: 3rem;
		font-size: 0.8rem;
		color: var(--muted);
	}
</style>
