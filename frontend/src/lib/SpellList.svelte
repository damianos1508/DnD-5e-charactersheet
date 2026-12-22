<!-- The spells of a character by level. A tap on one shows its casting time, range and duration, and its effect. -->
<script lang="ts">
	import { tick } from 'svelte';
	import { SvelteMap } from 'svelte/reactivity';
	import { getSpell, type ContentRef, type Spell } from './api';
	import ContentInfo from './ContentInfo.svelte';
	import RefInput from './RefInput.svelte';
	import { byLevel } from './spells';

	let { spells = $bindable(), readOnly }: { spells: ContentRef[]; readOnly: boolean } = $props();

	const details = new SvelteMap<string, Spell | null>();
	let adding = $state<ContentRef | null>(null);

	$effect(() => {
		void readOnly; // back online: asks again for what is missing
		for (const { name } of spells) {
			getSpell(name).then(
				(spell) => details.set(name, spell),
				() => undefined // stays under "Level not loaded"
			);
		}
	});

	async function add(spell: ContentRef | null) {
		const name = spell?.name.toLowerCase();
		if (spell && !spells.some((known) => known.name.toLowerCase() === name)) {
			spells.push(spell);
		}
		adding = spell;
		await tick();
		adding = null; // empties the field for the next one
	}
</script>

{#each byLevel(spells, details) as group (group.heading)}
	<h3>{group.heading}</h3>
	{#each group.spells as spell (spell)}
		<div class="spell">
			<details>
				<summary>
					{spell.name}
					{#if details.get(spell.name)?.concentration}<small>concentration</small>{/if}
					{#if details.get(spell.name)?.ritual}<small>ritual</small>{/if}
				</summary>
				<ContentInfo type="SPELL" name={spell.name} />
			</details>
			{#if !readOnly}
				<button
					type="button"
					class="remove"
					aria-label="Remove {spell.name}"
					onclick={() => (spells = spells.filter((other) => other !== spell))}
				>
					×
				</button>
			{/if}
		</div>
	{/each}
{/each}
{#if !readOnly}
	<RefInput
		label="Add a spell"
		type="SPELL"
		bind:value={() => adding, (spell) => void add(spell)}
	/>
{/if}

<style>
	h3 {
		margin-top: 0.75rem;
	}
	.spell {
		display: flex;
		align-items: start;
		border-bottom: 1px solid var(--rule-soft);
	}
	details {
		flex: 1;
		min-width: 0;
	}
	summary {
		cursor: pointer;
		padding: 0.5rem 0;
		overflow-wrap: anywhere;
	}
	small {
		margin-left: 0.4rem;
		color: var(--muted);
	}
</style>
