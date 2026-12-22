<script lang="ts">
	import { beforeNavigate } from '$app/navigation';
	import { tick } from 'svelte';
	import { MediaQuery } from 'svelte/reactivity';
	import type { Attachment } from 'svelte/attachments';
	import { resolve } from '$app/paths';
	import {
		ABILITIES,
		calculate,
		ChangedElsewhereError,
		getCharacter,
		LoggedOutError,
		OfflineError,
		saveCharacter,
		type CharacterDocument,
		type Sheet,
		type StoredCharacter
	} from '#lib/api.js';
	import { explanation } from '#lib/explanation.svelte.js';
	import { copy, isOffline, keep } from '#lib/offline.svelte.js';
	import { clamped } from '#lib/format.js';
	import Abilities from '#lib/Abilities.svelte';
	import CharacterDetails from '#lib/CharacterDetails.svelte';
	import Combat from '#lib/Combat.svelte';
	import D20 from '#lib/D20.svelte';
	import FeatureList from '#lib/FeatureList.svelte';
	import Gear from '#lib/Gear.svelte';
	import SpellList from '#lib/SpellList.svelte';
	import Spellcasting from '#lib/Spellcasting.svelte';
	import Val from '#lib/Val.svelte';
	import type { PageProps } from './$types';

	let { data }: PageProps = $props();

	// The page is created anew for every character, so the initial values are all it needs.
	// svelte-ignore state_referenced_locally
	const id = data.id;
	// svelte-ignore state_referenced_locally
	let doc = $state(data.document);

	// Offline, the sheet is read only and shows the values of the copy this browser kept (ADR 18).
	// svelte-ignore state_referenced_locally
	let readOnly = $state(data.offline);
	// svelte-ignore state_referenced_locally
	let sheet = $state<Sheet | null>(data.copy?.calculation.sheet ?? null);
	// svelte-ignore state_referenced_locally
	let problems = $state<string[]>(data.copy?.calculation.problems ?? []);
	let status = $state<'saved' | 'saving' | 'failed' | 'loggedOut' | 'changedElsewhere'>('saved');
	// A draft opens where its missing entries belong.
	// svelte-ignore state_referenced_locally
	let tab = $state(
		doc.race && doc.classes.length > 0 && Object.keys(doc.abilityScores).length === ABILITIES.length
			? 'abilities'
			: 'character'
	);
	let showWarnings = $state(false);
	const warnings = $derived(
		(sheet?.warnings ?? []).map((text) => ({ text, row: rowWithoutWeight(text) }))
	);

	const TABS = [
		{ key: 'abilities', label: 'Abilities' },
		{ key: 'combat', label: 'Combat' },
		{ key: 'features', label: 'Features' },
		{ key: 'spells', label: 'Spells' },
		{ key: 'gear', label: 'Gear' },
		{ key: 'character', label: 'Character' }
	];
	// With enough room the abilities, and then combat too, stay in view beside the tabs (ADR 23).
	const twoColumns = new MediaQuery('min-width: 768px');
	const threeColumns = new MediaQuery('min-width: 1200px');
	const tabs = $derived(TABS.slice(threeColumns.current ? 2 : twoColumns.current ? 1 : 0));
	const current = $derived(tabs.some(({ key }) => key === tab) ? tab : tabs[0].key);
	let headerHeight = $state(0);

	function section(key: string) {
		const pinned = !tabs.some((t) => t.key === key);
		return { pinned, shown: pinned || key === current };
	}

	const totalLevel = $derived(doc.classes.reduce((sum, c) => sum + c.level, 0));

	// Recalculate and save a moment after the player stops typing.
	// svelte-ignore state_referenced_locally
	let saved = JSON.stringify(doc);
	let calculation = 0;
	// svelte-ignore state_referenced_locally
	let version = data.version;
	let saves = 0;
	const openSheet = String(Math.random()); // tells this sheet from the same one open elsewhere

	$effect(() => {
		const json = JSON.stringify(doc);
		if (readOnly) {
			return; // runs again once back online, and then saves what is not saved yet
		}
		const timer = setTimeout(() => {
			void recalculate(json);
			void save();
		}, 400);
		return () => clearTimeout(timer);
	});
	// Before, not after leaving: the next page may already load the list.
	beforeNavigate(() => void save());

	async function recalculate(json: string) {
		const current = ++calculation;
		try {
			const result = await calculate(json);
			if (current === calculation) {
				({ sheet, problems } = result);
				const document = JSON.parse(json) as CharacterDocument;
				void keep({
					id,
					name: doc.name,
					updatedAt: new Date().toISOString(),
					document,
					calculation: result
				});
			}
		} catch (error) {
			if (current === calculation && error instanceof OfflineError) {
				const kept = await copy(id); // keeps the values shown, or else those of the copy
				if (sheet === null && kept) {
					({ sheet, problems } = kept.calculation);
					await tick(); // the values bring controls of their own, which the lock must reach too
				}
				readOnly = true;
			} else if (current === calculation) {
				sheet = null;
				problems = ['The server could not calculate the sheet.'];
			}
		}
	}

	async function downloadPdf() {
		await save(); // the PDF is made from the stored character
		if (status === 'saved') {
			window.location.href = `/api/characters/${id}/pdf`;
		}
	}

	async function save() {
		const json = JSON.stringify(doc);
		if (json === saved || readOnly || status === 'changedElsewhere') {
			return;
		}
		const current = ++saves;
		saved = json;
		status = 'saving';
		try {
			const now = await saveCharacter(id, json, version, openSheet);
			if (current === saves) {
				version = now;
				status = 'saved';
			}
		} catch (error) {
			if (current === saves) {
				notSaved(error);
			}
		}
	}

	function notSaved(error: unknown) {
		saved = ''; // so the next change tries again
		status =
			error instanceof LoggedOutError
				? 'loggedOut'
				: error instanceof ChangedElsewhereError
					? 'changedElsewhere'
					: 'failed';
	}

	function show(other: StoredCharacter) {
		({ document: doc, version } = other);
		saved = JSON.stringify(doc);
		status = 'saved';
	}

	/** Shows what was saved elsewhere meanwhile, unless something here is not saved yet (ADR 27). */
	async function refresh() {
		const before = saved;
		const untouched = () => saved === before && JSON.stringify(doc) === before;
		if (document.hidden || readOnly || status === 'saving' || !untouched()) {
			return;
		}
		const other = await getCharacter(id).catch(() => null);
		if (other && other.version !== version && !isOffline() && untouched()) {
			show(other);
		}
	}

	/** The player's answer after a change elsewhere: go on with this version of the character, or with the other. */
	async function decide(keepThis: boolean) {
		try {
			const other = await getCharacter(id);
			if (isOffline()) {
				return;
			}
			if (other && !keepThis) {
				show(other);
				return;
			}
			version = other?.version ?? version;
			status = 'saving';
			await save();
		} catch (error) {
			notSaved(error);
		}
	}

	function reconnect() {
		readOnly = false;
		void refresh();
	}

	type Control = HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement | HTMLButtonElement;

	/** The inventory row without a weight that a warning names, or -1. */
	function rowWithoutWeight(warning: string): number {
		return doc.inventory.findIndex(
			(line) =>
				line.weight == null &&
				!!line.item?.name.trim() &&
				warning.startsWith(`${line.item.name.trim()} has no weight`)
		);
	}

	async function enterWeight(row: number) {
		tab = 'gear';
		await tick();
		document.getElementById(`weight-${row}`)?.focus();
	}

	/** Read only: disables every control but Retry and the derived values, which still explain themselves. */
	function lock(locked: boolean): Attachment<HTMLElement> {
		return (node) => {
			const controls = locked
				? [
						...node.querySelectorAll<Control>(
							'input, select, textarea, button:not(.val, .retry, .warnings)'
						)
					]
				: [];
			const disabled = controls.filter((control) => !control.disabled);
			disabled.forEach((control) => (control.disabled = true));
			return () => disabled.forEach((control) => (control.disabled = false));
		};
	}
</script>

<svelte:head>
	<title>{doc.name || 'Character'} · D&D 5e Character Sheet</title>
</svelte:head>
<svelte:window onpagehide={() => void save()} ononline={reconnect} onfocus={refresh} />
<svelte:document onvisibilitychange={refresh} />

<header class="top" bind:offsetHeight={headerHeight} {@attach lock(readOnly)}>
	<div class="title">
		<a href={resolve('/')} class="home" aria-label="All characters"><D20 size={30} /></a>
		<input class="name" aria-label="Character name" placeholder="Name" bind:value={doc.name} />
		<span
			class={['status', { failed: (status !== 'saved' && status !== 'saving') || readOnly }]}
			role="status"
		>
			{#if readOnly}
				Offline, read only
				<button type="button" class="retry" onclick={reconnect}>Retry</button>
			{:else if status === 'loggedOut'}
				Not saved,
				<!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- a server route, not a page -->
				<a href="/oauth2/authorization/discord" data-sveltekit-reload>log in again</a>
			{:else if status === 'saved'}
				{data.guest ? 'Saved in browser' : 'Saved'}
			{:else}
				{status === 'saving' ? 'Saving…' : 'Not saved'}
			{/if}
		</span>
		{#if warnings.length > 0}
			<!-- A new key replays the animation, so a changed count catches the eye. -->
			{#key warnings.length}
				<button
					type="button"
					class="warnings"
					aria-expanded={showWarnings}
					aria-label="{warnings.length} {warnings.length === 1 ? 'warning' : 'warnings'}"
					onclick={() => (showWarnings = !showWarnings)}
				>
					<span aria-hidden="true">⚠</span>
					{warnings.length}
				</button>
			{/key}
		{/if}
		{#if data.pdf}
			<button
				class="pdf"
				disabled={!sheet}
				title={sheet ? 'Download as a filled PDF sheet' : 'Complete the character first'}
				onclick={downloadPdf}
			>
				PDF
			</button>
		{/if}
	</div>
	<div class="stats">
		<div class="stat">
			<span class="label">HP</span>
			<span class="hp">
				<input
					type="number"
					min="0"
					max={sheet?.hitPointMaximum.total}
					aria-label="Current hit points"
					value={doc.currentHitPoints}
					onchange={(e) =>
						(doc.currentHitPoints = clamped(e.currentTarget, sheet?.hitPointMaximum.total))}
				/>
				<span class="muted">/</span>
				<Val label="Hit point maximum" value={sheet?.hitPointMaximum} />
			</span>
			<label class="temp">
				temp <input
					type="number"
					min="0"
					value={doc.temporaryHitPoints}
					onchange={(e) => (doc.temporaryHitPoints = clamped(e.currentTarget))}
				/>
			</label>
		</div>
		<div class="stat">
			<span class="label">AC</span><Val big label="Armor class" value={sheet?.armorClass} />
		</div>
		<div class="stat">
			<span class="label">Init</span><Val big sign label="Initiative" value={sheet?.initiative} />
		</div>
		<div class="stat">
			<span class="label">Prof</span>
			<Val
				big
				sign
				label="Proficiency bonus"
				value={sheet?.proficiencyBonus}
				why="by total level {totalLevel}"
			/>
		</div>
	</div>
	{#if status === 'changedElsewhere'}
		<div class="problems elsewhere" role="alert">
			This character was changed in another tab or on another device. What you entered here since
			then is not saved. Which version do you want to keep?
			<div class="row">
				<button type="button" onclick={() => decide(true)}>This one</button>
				<button type="button" onclick={() => decide(false)}>The other one</button>
			</div>
		</div>
	{/if}
</header>

{#if problems.length > 0 || (showWarnings && warnings.length > 0)}
	<div class="notices" aria-live="polite">
		{#if problems.length > 0}
			<div class="problems">
				<strong>Not complete yet</strong>
				<ul>
					{#each problems as problem, i (i)}<li>{problem}</li>{/each}
				</ul>
			</div>
		{/if}
		{#if showWarnings}
			{#each warnings as warning, i (i)}
				<p class="warning">
					{warning.text}
					{#if warning.row >= 0}
						<button type="button" class="jump" onclick={() => enterWeight(warning.row)}>
							Enter weight
						</button>
					{/if}
				</p>
			{/each}
		{/if}
	</div>
{/if}

<div class="layout" style:--header="{headerHeight}px">
	<nav class="tabs" aria-label="Sheet sections">
		{#each tabs as t (t.key)}
			<button
				type="button"
				aria-pressed={current === t.key}
				onclick={() => {
					tab = t.key;
					scrollTo(0, 0);
				}}
			>
				{t.label}
			</button>
		{/each}
	</nav>
	<main class="sections" {@attach lock(readOnly)}>
		<section class={section('abilities')} aria-label="Abilities">
			<Abilities bind:doc {sheet} />
		</section>

		<section class={section('combat')} aria-label="Combat">
			<Combat bind:doc {sheet} />
		</section>

		<section class={section('features')} aria-label="Features">
			<div class="card">
				<h2>Features</h2>
				<FeatureList character={doc} {readOnly} />
			</div>
		</section>

		<section class={section('spells')} aria-label="Spells">
			<Spellcasting bind:doc {sheet} />
			<div class="card">
				<h2>Spells</h2>
				<SpellList bind:spells={doc.spells} {readOnly} />
			</div>
		</section>

		<section class={section('gear')} aria-label="Gear">
			<Gear bind:doc {sheet} />
		</section>

		<section class={section('character')} aria-label="Character">
			<CharacterDetails bind:doc />
		</section>
	</main>
</div>

<div id="explanation" popover>
	<strong>{explanation.label}</strong>
	<p>{explanation.text}</p>
</div>

<style>
	:global(:root) {
		--tabs-height: calc(3rem + env(safe-area-inset-bottom));
		scroll-padding-block: 9rem var(--tabs-height); /* keeps what has the focus clear of the bars */
	}
	/* One row where both parts fit, otherwise two. */
	.top {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: 0.5rem 1rem;
		position: sticky;
		top: 0;
		z-index: 1;
		background: var(--bg);
		border-bottom: 1px solid var(--rule);
		padding: 0.5rem 0.75rem;
	}
	.title {
		flex: 999 1 19rem;
		min-width: 0;
		display: flex;
		align-items: center;
		gap: 0.5rem;
	}
	.home {
		display: flex;
		padding: 0.25rem;
	}
	.name {
		flex: 1;
		width: 10rem;
		min-width: 0;
		font-family: var(--display);
		font-size: 1.25rem;
	}
	.status {
		flex: none;
		font-size: 0.8rem;
		color: var(--muted);
	}
	.pdf {
		flex: none;
		padding: 0.2rem 0.5rem;
		font-size: 0.8rem;
	}
	.status.failed {
		color: var(--danger);
	}
	.warnings {
		flex: none;
		padding: 0.2rem 0.5rem;
		font-size: 0.8rem;
		color: var(--danger);
		border-color: var(--danger);
		animation: catch-eye 0.6s ease-out 2;
	}
	@keyframes catch-eye {
		50% {
			background: var(--danger);
			color: var(--bg);
		}
	}
	@media (prefers-reduced-motion: reduce) {
		.warnings {
			animation: none;
		}
	}
	.jump {
		margin-left: 0.5rem;
		padding: 0.1rem 0.4rem;
		font-size: 0.8rem;
	}
	.stats {
		flex: 1 1 30rem;
		display: grid;
		grid-template-columns: 1.6fr 1fr 1fr 1fr;
		gap: 0.5rem;
		text-align: center;
	}
	/* As on the printed sheet: the value in a square box, its name underneath. */
	.stat {
		display: grid;
		justify-items: center;
		align-content: space-between;
		border: 1px solid var(--rule);
		padding: 0.3rem 0.25rem 0.2rem;
	}
	.stat > .label {
		order: 2;
	}
	.stat:first-child {
		grid-template-columns: auto auto;
		column-gap: 0.5rem;
		align-items: center;
	}
	.hp {
		grid-column: 1 / -1;
		display: flex;
		align-items: center;
		gap: 0.25rem;
	}
	.hp input {
		width: 3.5rem;
		text-align: center;
		font-size: 1.2rem;
	}
	.temp {
		order: 2;
		font-size: 0.75rem;
		color: var(--muted);
	}
	.temp input {
		width: 3rem;
		padding: 0.1rem;
	}
	.elsewhere {
		flex: 1 1 100%;
		margin: 0;
	}
	.elsewhere .row {
		margin-top: 0.5rem;
	}
	.notices {
		padding: 0.5rem 0.75rem 0;
	}
	.layout {
		padding: 0.75rem 0.75rem 5rem;
	}
	section:not(.shown) {
		display: none;
	}
	section {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: 0.75rem;
		align-content: start;
	}
	.tabs {
		position: fixed;
		inset: auto 0 0;
		height: var(--tabs-height);
		display: grid;
		grid-auto-flow: column;
		z-index: 1;
		background: var(--bg);
		border-top: 1px solid var(--rule);
		padding-bottom: env(safe-area-inset-bottom);
	}
	.tabs button {
		border: 0;
		border-top: 2px solid transparent;
		padding: 0;
		font-family: var(--display);
		font-size: 0.72rem;
	}
	.tabs button[aria-pressed='true'] {
		color: var(--accent);
		border-top-color: var(--accent);
	}
	#explanation {
		/* Above the tabs, so a tap on a tab still switches. */
		inset: auto 0 var(--tabs-height);
		margin: 0;
		width: 100%;
		max-width: none;
		border: 0;
		border-top: 1px solid var(--accent);
		background: var(--surface);
		color: var(--text);
		padding: 1rem;
	}
	#explanation p {
		margin: 0.25rem 0 0;
		font-size: 1.1rem;
	}
	@media (min-width: 768px) {
		.title {
			min-width: min-content;
		}
		.layout {
			display: grid;
			grid-template-columns: 22rem minmax(0, 1fr);
			grid-template-rows: auto 1fr;
			gap: 0 0.75rem;
			align-items: start;
			padding: 0 0.75rem 1rem;
		}
		.sections {
			display: contents;
		}
		section {
			grid-area: 2 / -2;
			padding-top: 0.75rem;
			grid-template-columns: repeat(auto-fit, minmax(min(100%, 20rem), 1fr));
			align-items: start;
		}
		/* Stays in view, whatever the tabs show; scrolls on its own if the window is too low for it. */
		.pinned {
			grid-area: 1 / 1 / -1;
			grid-template-columns: minmax(0, 1fr);
			position: sticky;
			top: var(--header);
			max-height: calc(100dvh - var(--header));
			overflow-y: auto;
		}
		.tabs {
			position: sticky;
			inset: var(--header) auto auto;
			grid-area: 1 / -2;
			height: 2.75rem;
			border: 0;
			border-bottom: 1px solid var(--rule);
		}
		.tabs button {
			border: 0;
			border-bottom: 2px solid transparent;
			font-size: 0.85rem;
		}
		.tabs button[aria-pressed='true'] {
			border-bottom-color: var(--accent);
		}
		:global(:root) {
			--tabs-height: 0px;
		}
	}
	@media (min-width: 1200px) {
		.layout {
			grid-template-columns: 22rem repeat(2, minmax(0, 1fr));
		}
		.pinned[aria-label='Combat'] {
			grid-column: 2;
		}
	}
</style>
