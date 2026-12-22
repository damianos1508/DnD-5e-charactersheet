<!-- What the classes, race and background give the character so far. A tap on a feature shows its text. -->
<script lang="ts">
	import { featureSources, type CharacterDocument } from './api';
	import { gainedFeatures } from './features';
	import { plainText, sourceNotes } from './format';

	let { character, readOnly }: { character: CharacterDocument; readOnly: boolean } = $props();

	const sources = $derived.by(() => {
		void readOnly; // back online: asks again for what is missing
		return featureSources(character);
	});
</script>

{#each sources as source, i (`${i} ${source.name}`)}
	<!-- Derived, so that a level up, which asks for the same details, does not close what is open. -->
	{const asked = $derived(source.details)}
	<h3>{source.name}</h3>
	{#await asked}
		<p class="muted">Loading…</p>
	{:then details}
		{#if details === null}
			<p class="muted">Not in the rules content. Write its features into your notes.</p>
		{:else}
			{#each sourceNotes(details.attribution) as note (note)}<p class="muted">{note}</p>{/each}
			{#each gainedFeatures(details, source.level) as feature, j (`${j} ${feature.name}`)}
				<details>
					<summary>
						{feature.name}
						{#if feature.level}<small>level {feature.level}</small>{/if}
					</summary>
					<p class="text">{plainText(feature.description)}</p>
				</details>
			{:else}
				<p class="muted">No features to list.</p>
			{/each}
		{/if}
	{:catch}
		<p class="muted">Its features are not available right now.</p>
	{/await}
{:else}
	<p class="muted">Choose a race and a class to see their features.</p>
{/each}
{#if character.feats.length > 0}
	<h3>Feats</h3>
	{#each character.feats as feat, i (i)}<p class="feat">{feat}</p>{/each}
{/if}

<style>
	h3 {
		margin-top: 0.75rem;
	}
	/* Names the player made up can be long. */
	h3,
	.feat {
		overflow-wrap: anywhere;
	}
	p {
		margin: 0.25rem 0;
	}
	details,
	.feat {
		border-bottom: 1px solid var(--rule-soft);
	}
	summary {
		cursor: pointer;
		padding: 0.5rem 0;
	}
	.feat {
		margin: 0;
		padding: 0.5rem 0;
	}
	small {
		margin-left: 0.4rem;
		color: var(--muted);
	}
	.text {
		white-space: pre-line;
		margin: 0 0 0.5rem 1rem;
		max-width: 60ch;
		overflow-wrap: anywhere;
	}
</style>
