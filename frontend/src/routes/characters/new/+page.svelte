<!--
	Guided creation: race, class, abilities, background, equipment, in the order of the Player's Handbook.
	Nothing is stored until the last step; then the sheet opens for free editing.
-->
<script lang="ts">
	import { goto } from '$app/navigation';
	import { resolve } from '$app/paths';
	import { tick } from 'svelte';
	import { leftOver, POINT_BUY_BUDGET, pointBuyCost, STANDARD_ARRAY } from '#lib/abilities.js';
	import {
		ABILITIES,
		calculate,
		createCharacter,
		getBackground,
		getClass,
		getRace,
		type Ability,
		type Background,
		type ContentRef,
		type InventoryLine
	} from '#lib/api.js';
	import ContentInfo from '#lib/ContentInfo.svelte';
	import D20 from '#lib/D20.svelte';
	import Failure from '#lib/Failure.svelte';
	import { parseNumbers, plainText, signed } from '#lib/format.js';
	import { proficienciesFrom } from '#lib/proficiencies.js';
	import RefInput from '#lib/RefInput.svelte';

	const STEPS = ['Race', 'Class', 'Abilities', 'Background', 'Equipment'];
	type Method = 'standard' | 'pointBuy' | 'rolled';

	let step = $state(0);
	let heading = $state<HTMLHeadingElement>();
	let name = $state('');
	let race = $state<ContentRef | null>(null);
	let characterClass = $state<ContentRef | null>(null);
	let subclass = $state<ContentRef | null>(null);
	let method = $state<Method>('standard');
	let rolls = $state('');
	let scores = $state<Partial<Record<Ability, number>>>({});
	let increases = $state<Partial<Record<Ability, number | null>>>({}); // the ones the race leaves to the player
	let background = $state<ContentRef | null>(null);
	let armor = $state<ContentRef | null>(null);
	let shield = $state(false);
	let inventory = $state<InventoryLine[]>([]);
	let error = $state.raw<unknown>(null);
	let creating = $state(false); // a double click must not create two characters

	// Only hints: without the server they are missing, as an await that fails would replace the whole page.
	const raceInfo = $derived(race ? getRace(race.name).catch(() => null) : null);
	const classInfo = $derived(
		characterClass ? getClass(characterClass.name).catch(() => null) : null
	);
	const backgroundInfo = $derived(
		background ? getBackground(background.name).catch(() => null) : null
	);
	const pool = $derived(method === 'standard' ? STANDARD_ARRAY : parseNumbers(rolls));
	const assigned = $derived(ABILITIES.flatMap((a) => scores[a.key] ?? []));
	const spent = $derived(pointBuyCost(ABILITIES.map((a) => scores[a.key] ?? 8)));

	async function go(to: number) {
		step = to;
		await tick();
		heading?.focus(); // screen readers hear the new step instead of staying on the button
	}

	function chooseRace(next: ContentRef | null) {
		race = next;
		increases = {}; // they belong to the race before
	}

	function chooseMethod(next: Method) {
		method = next;
		scores = next === 'pointBuy' ? Object.fromEntries(ABILITIES.map((a) => [a.key, 8])) : {};
	}

	/** The pool values this ability can still take: its own, and what the others left. */
	function options(ability: Ability): number[] {
		const others = ABILITIES.flatMap((a) => (a.key === ability ? [] : (scores[a.key] ?? [])));
		return [...new Set(leftOver(pool, others))].sort((a, b) => b - a);
	}

	function assign(ability: Ability, text: string) {
		scores[ability] = text === '' ? undefined : Number(text);
	}

	const backgroundEquipment = (b: Background | null) =>
		b?.benefits.find((benefit) => benefit.name === 'Equipment')?.description;

	async function finish() {
		creating = true;
		try {
			error = null;
			// Not classInfo, which stays null if the server was away when the class was picked.
			const details = characterClass ? await getClass(characterClass.name) : null;
			const { equipment, otherWeapons } = proficienciesFrom(details?.proficiencies ?? '');
			const character = {
				name: name.trim(),
				race,
				background,
				classes: characterClass ? [{ characterClass, subclass, level: 1, hitPointRolls: [] }] : [],
				abilityScores: scores,
				abilityScoreIncreases: Object.fromEntries(
					Object.entries(increases).filter(([, increase]) => increase)
				),
				savingThrowProficiencies: details?.savingThrows ?? [],
				equipmentProficiencies: equipment,
				otherWeapons,
				armor,
				shield,
				inventory
			};
			// A new character starts unhurt.
			const { sheet } = await calculate(JSON.stringify(character));
			const { id } = await createCharacter({
				...character,
				currentHitPoints: sheet?.hitPointMaximum.total ?? 0
			});
			await goto(resolve('/characters/[id]', { id }));
		} catch (cause) {
			error = cause;
		} finally {
			creating = false;
		}
	}
</script>

<svelte:head>
	<title>New character · D&D 5e Character Sheet</title>
</svelte:head>

<main class="wizard">
	<header>
		<a href={resolve('/')} class="home" aria-label="All characters"><D20 size={30} /></a>
		<h1>New character</h1>
	</header>

	<ol class="steps">
		{#each STEPS as title, i (title)}
			<li>
				<button
					type="button"
					aria-current={i === step ? 'step' : undefined}
					onclick={() => void go(i)}
				>
					{i + 1}. {title}
				</button>
			</li>
		{/each}
	</ol>

	<section class="card" aria-labelledby="step-title">
		<h2 id="step-title" tabindex="-1" bind:this={heading}>{STEPS[step]}</h2>

		{#if step === 0}
			<label class="field"><span>Name</span><input bind:value={name} /></label>
			<RefInput label="Race" type="RACE" bind:value={() => race, chooseRace} />
			<ContentInfo
				type="RACE"
				name={race?.name}
				onpick={(picked: string) => chooseRace({ name: picked, source: race?.source ?? null })}
			/>
		{:else if step === 1}
			<RefInput label="Class" type="CLASS" bind:value={characterClass} />
			<RefInput
				label="Subclass"
				type="SUBCLASS"
				forClass={characterClass?.name}
				bind:value={subclass}
			/>
			<p class="muted">
				You start at level 1 with its saving throws and its armor and weapon proficiencies. Pick a
				subclass only if your class takes it at level 1, such as a cleric's domain. Tick its skills
				on the sheet afterwards.
			</p>
			<ContentInfo type="CLASS" name={characterClass?.name} />
		{:else if step === 2}
			<fieldset>
				<legend>Method</legend>
				<label>
					<input
						type="radio"
						name="method"
						checked={method === 'standard'}
						onchange={() => chooseMethod('standard')}
					/> Standard array
				</label>
				<label>
					<input
						type="radio"
						name="method"
						checked={method === 'pointBuy'}
						onchange={() => chooseMethod('pointBuy')}
					/> Point buy
				</label>
				<label>
					<input
						type="radio"
						name="method"
						checked={method === 'rolled'}
						onchange={() => chooseMethod('rolled')}
					/> Rolled
				</label>
			</fieldset>

			{#if method === 'rolled'}
				<label class="field">
					<span>Your six rolls, each 4d6 without the lowest die</span>
					<input
						bind:value={rolls}
						oninput={() => (scores = {})}
						placeholder="15 13 12 11 9 8"
						inputmode="numeric"
					/>
				</label>
				{#if rolls && pool.length !== 6}<p class="problems">
						Enter six numbers, you have {pool.length}.
					</p>{/if}
			{/if}

			{#if method === 'pointBuy'}
				{#if spent === null}
					<p class="problems">Point buy allows scores from 8 to 15.</p>
				{:else if spent > POINT_BUY_BUDGET}
					<p class="problems">{spent} points spent, only {POINT_BUY_BUDGET} are allowed.</p>
				{:else}
					<p>{POINT_BUY_BUDGET - spent} of {POINT_BUY_BUDGET} points left</p>
				{/if}
			{:else if pool.length}
				<p>Still to assign: {leftOver(pool, assigned).join(', ') || 'nothing'}</p>
			{/if}

			{#await raceInfo then found}
				{#if found?.chosenIncreases}
					<p>{found.name}: {found.chosenIncreases} Enter what you choose beside the score.</p>
				{/if}
			{/await}

			<div class="abilities">
				{#each ABILITIES as ability (ability.key)}
					<div class="ability">
						<span id="score-{ability.key}">{ability.label}</span>
						{#if method === 'pointBuy'}
							<input
								type="number"
								min="8"
								max="15"
								aria-labelledby="score-{ability.key}"
								bind:value={scores[ability.key]}
							/>
						{:else}
							<select
								aria-labelledby="score-{ability.key}"
								value={scores[ability.key] ?? ''}
								onchange={(event) => assign(ability.key, event.currentTarget.value)}
							>
								<option value="">–</option>
								{#each options(ability.key) as score (score)}
									<option value={score}>{score}</option>
								{/each}
							</select>
						{/if}
						<span class="increases">
							{#await raceInfo then found}
								{#if found?.abilityIncreases[ability.key]}
									<small class="muted">
										{signed(found.abilityIncreases[ability.key] ?? 0)}
										race
									</small>
								{/if}
								{#if found?.chosenIncreases}
									<label>
										+
										<input
											type="number"
											min="0"
											max="3"
											aria-label="{ability.label} chosen increase"
											bind:value={increases[ability.key]}
										/>
									</label>
								{/if}
							{/await}
						</span>
					</div>
				{/each}
			</div>
		{:else if step === 3}
			<RefInput label="Background" type="BACKGROUND" bind:value={background} />
			<ContentInfo type="BACKGROUND" name={background?.name} />
		{:else}
			{#await classInfo then found}
				{#if found?.equipment}
					<details open>
						<summary>Starting equipment of the {found.characterClass.name}</summary>
						<p class="text">{plainText(found.equipment)}</p>
					</details>
				{/if}
			{/await}
			{#await backgroundInfo then found}
				{#if backgroundEquipment(found)}
					<details open>
						<summary>Equipment of the {found?.name}</summary>
						<p class="text">{backgroundEquipment(found)}</p>
					</details>
				{/if}
			{/await}

			<div class="row">
				<RefInput label="Armor worn" type="ITEM" bind:value={armor} />
				<label><input type="checkbox" bind:checked={shield} /> Shield</label>
			</div>
			<ContentInfo type="ITEM" name={armor?.name} />
			{#each inventory as line, i (line)}
				<div class="row">
					<RefInput label="Item" type="ITEM" bind:value={line.item} />
					<label class="field narrow">
						<span>Quantity</span><input type="number" min="1" bind:value={line.quantity} />
					</label>
					<button
						type="button"
						class="remove"
						aria-label="Remove item"
						onclick={() => inventory.splice(i, 1)}
					>
						×
					</button>
				</div>
				<ContentInfo type="ITEM" name={line.item?.name} />
			{/each}
			<button
				type="button"
				onclick={() => inventory.push({ item: null, weight: null, quantity: 1, attuned: false })}
			>
				Add item
			</button>
		{/if}
	</section>

	<Failure {error} />

	<nav class="pager" aria-label="Steps">
		<button type="button" disabled={step === 0} onclick={() => void go(step - 1)}>Back</button>
		{#if step < STEPS.length - 1}
			<button type="button" class="primary" onclick={() => void go(step + 1)}>Next</button>
		{:else}
			<button type="button" class="primary" disabled={creating} onclick={() => void finish()}>
				Create character
			</button>
		{/if}
	</nav>
</main>

<style>
	.wizard {
		max-width: 44rem;
		margin: 0 auto;
		padding: 1rem;
	}
	header {
		display: flex;
		align-items: center;
		gap: 0.5rem;
	}
	header h1 {
		margin: 0;
	}
	.home {
		display: flex;
		padding: 0.25rem;
	}
	.steps {
		display: flex;
		flex-wrap: wrap;
		gap: 0.25rem 1rem;
		list-style: none;
		padding: 0;
		margin: 1rem 0 1.5rem;
	}
	.steps button {
		border: 0;
		border-bottom: 2px solid transparent;
		padding: 0.3rem 0;
		font-family: var(--display);
		font-size: 0.8rem;
		color: var(--muted);
	}
	.steps button[aria-current='step'] {
		color: var(--accent);
		border-bottom-color: var(--accent);
	}
	section {
		display: grid;
		gap: 0.75rem;
	}
	h2:focus {
		outline: none;
	}
	fieldset {
		display: flex;
		flex-wrap: wrap;
		gap: 0.5rem 1.25rem;
		border: 0;
		padding: 0;
		margin: 0;
	}
	fieldset label,
	.row > label:not(.field) {
		display: flex;
		align-items: center;
		gap: 0.4rem;
	}
	legend {
		font-family: var(--display);
		font-size: 0.8rem;
		color: var(--muted);
		margin-bottom: 0.4rem;
	}
	.abilities {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(17rem, 1fr));
		gap: 0.5rem 1.5rem;
	}
	.ability {
		display: grid;
		grid-template-columns: 6.5rem 4.5rem auto;
		align-items: center;
		gap: 0.5rem;
	}
	.ability small,
	.increases label {
		white-space: nowrap;
	}
	.increases {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: 0.25rem 0.75rem;
	}
	.increases input {
		width: 2.5rem;
	}
	.text {
		white-space: pre-line;
		margin: 0.25rem 0 0.5rem 1rem;
	}
	summary {
		cursor: pointer;
		color: var(--muted);
	}
	p {
		margin: 0;
	}
	.pager {
		display: flex;
		justify-content: space-between;
		margin-top: 1.5rem;
	}
</style>
