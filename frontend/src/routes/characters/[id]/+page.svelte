<script lang="ts">
	import { beforeNavigate } from '$app/navigation';
	import { tick } from 'svelte';
	import { MediaQuery } from 'svelte/reactivity';
	import type { Attachment } from 'svelte/attachments';
	import { resolve } from '$app/paths';
	import {
		ABILITIES,
		EQUIPMENT,
		OPERATIONS,
		SKILLS,
		TARGETS,
		calculate,
		LoggedOutError,
		OfflineError,
		saveCharacter,
		type CharacterDocument,
		type Ability,
		type Sheet
	} from '#lib/api.js';
	import { explanation } from '#lib/explanation.svelte.js';
	import { copy, keep } from '#lib/offline.svelte.js';
	import { parseNumbers, toggle } from '#lib/format.js';
	import D20 from '#lib/D20.svelte';
	import DeathSaves from '#lib/DeathSaves.svelte';
	import FeatureList from '#lib/FeatureList.svelte';
	import RefInput from '#lib/RefInput.svelte';
	import SpellList from '#lib/SpellList.svelte';
	import { ORDINALS } from '#lib/spells.js';
	import Val from '#lib/Val.svelte';
	import type { PageProps } from './$types';

	let { data }: PageProps = $props();

	// The page is created anew for every character, so the initial values are all it needs.
	// svelte-ignore state_referenced_locally
	const id = data.id;
	// svelte-ignore state_referenced_locally
	const doc = $state(data.document);

	// Offline, the sheet is read only and shows the values of the copy this browser kept (ADR 18).
	// svelte-ignore state_referenced_locally
	let readOnly = $state(data.offline);
	// svelte-ignore state_referenced_locally
	let sheet = $state<Sheet | null>(data.copy?.calculation.sheet ?? null);
	// svelte-ignore state_referenced_locally
	let problems = $state<string[]>(data.copy?.calculation.problems ?? []);
	let status = $state<'saved' | 'saving' | 'failed' | 'loggedOut'>('saved');
	// A draft opens where its missing entries belong.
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
	const abilityName = (key: Ability) => ABILITIES.find((a) => a.key === key)?.label ?? key;

	// Recalculate and save a moment after the player stops typing.
	let saved = JSON.stringify(doc);
	let calculation = 0;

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
		if (json === saved || readOnly) {
			return;
		}
		const before = saved;
		saved = json;
		status = 'saving';
		try {
			await saveCharacter(id, json);
			status = 'saved';
		} catch (error) {
			saved = before;
			status = error instanceof LoggedOutError ? 'loggedOut' : 'failed';
		}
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

	/** Hit points never drop below 0, and current ones never rise above the maximum (unknown in a draft). */
	function clamped(input: HTMLInputElement, maximum = Infinity): number {
		const typed = Number.isNaN(input.valueAsNumber) ? 0 : input.valueAsNumber;
		const value = Math.min(Math.max(typed, 0), maximum);
		input.value = String(value); // also when the stored value stays the same, so the field shows it
		return value;
	}

	/** Empty inputs remove the entry: the server takes no gaps in its maps. */
	function setEntry(
		map: Partial<Record<Ability, number>>,
		key: Ability,
		value: number | null | undefined
	) {
		if (
			value == null ||
			Number.isNaN(value) ||
			(map === doc.abilityScoreIncreases && value === 0)
		) {
			delete map[key];
		} else {
			map[key] = value;
		}
	}

	function lines(text: string): string[] {
		return text
			.split('\n')
			.map((line) => line.trim())
			.filter((line) => line !== '');
	}
</script>

<svelte:head>
	<title>{doc.name || 'Character'} · D&D 5e Character Sheet</title>
</svelte:head>
<svelte:window onpagehide={() => void save()} ononline={() => (readOnly = false)} />

<header class="top" bind:offsetHeight={headerHeight} {@attach lock(readOnly)}>
	<div class="title">
		<a href={resolve('/')} class="home" aria-label="All characters"><D20 size={30} /></a>
		<input class="name" aria-label="Character name" placeholder="Name" bind:value={doc.name} />
		<span
			class={['status', { failed: status === 'failed' || status === 'loggedOut' || readOnly }]}
			role="status"
		>
			{#if readOnly}
				Offline, read only
				<button type="button" class="retry" onclick={() => (readOnly = false)}>Retry</button>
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
			<div class="abilities">
				{#each ABILITIES as ability (ability.key)}
					<div class="card ability">
						<h3>{ability.label}</h3>
						<Val
							big
							sign
							label="{ability.label} modifier"
							value={sheet?.abilities[ability.key].modifier}
							why="({sheet?.abilities[ability.key].score.total} − 10) ÷ 2, rounded down"
						/>
						<span class="score">
							<Val label="{ability.label} score" value={sheet?.abilities[ability.key].score} />
						</span>
						<label class="save">
							<input
								type="checkbox"
								aria-label="{ability.label} saving throw proficiency"
								checked={doc.savingThrowProficiencies.includes(ability.key)}
								onchange={() => toggle(doc.savingThrowProficiencies, ability.key)}
							/>
							Save
							<Val
								sign
								label="{ability.label} saving throw"
								value={sheet?.abilities[ability.key].savingThrow}
							/>
						</label>
					</div>
				{/each}
			</div>

			<div class="card">
				<h2>Skills</h2>
				<p class="muted legend">Proficiency · Expertise</p>
				{#each SKILLS as skill (skill.key)}
					<div class="skill">
						<input
							type="checkbox"
							aria-label="{skill.label} proficiency"
							checked={doc.skillProficiencies.includes(skill.key)}
							onchange={() => toggle(doc.skillProficiencies, skill.key)}
						/>
						<input
							type="checkbox"
							aria-label="{skill.label} expertise"
							checked={doc.skillExpertise.includes(skill.key)}
							onchange={() => toggle(doc.skillExpertise, skill.key)}
						/>
						<span>{skill.label} <small class="muted">{skill.ability}</small></span>
						<Val sign label={skill.label} value={sheet?.skills[skill.key]} />
					</div>
				{/each}
				<div class="skill passive">
					<span>Passive Perception</span>
					<Val label="Passive Perception" value={sheet?.passivePerception} />
				</div>
			</div>
		</section>

		<section class={section('combat')} aria-label="Combat">
			<div class="card table attacks">
				<h2>Attacks</h2>
				{#each doc.attacks as attack, i (attack)}
					<div class="row">
						<label class="field"><span>Name</span><input bind:value={attack.name} /></label>
						<span class="field narrow">
							<span>Hit</span>
							<Val sign label="{attack.name} attack bonus" value={sheet?.attacks[i]?.attackBonus} />
						</span>
						<label class="field narrow ability-choice">
							<span>Ability</span>
							<select bind:value={attack.ability}>
								{#each ABILITIES as ability (ability.key)}<option value={ability.key}>
										{ability.short}
									</option>{/each}
							</select>
						</label>
						<label class="field narrow">
							<span>Prof.</span><input type="checkbox" bind:checked={attack.proficient} />
						</label>
						<label class="field">
							<span>Damage</span><input bind:value={attack.damage} placeholder="1d6 piercing" />
						</label>
						<span class="field narrow">
							<span>Bonus</span>
							<Val sign label="{attack.name} damage bonus" value={sheet?.attacks[i]?.damageBonus} />
						</span>
						<label class="field narrow" title="Add the ability modifier to the damage">
							<span>+ Mod.</span><input type="checkbox" bind:checked={attack.modifierOnDamage} />
						</label>
						<button
							type="button"
							class="remove"
							aria-label="Remove attack"
							onclick={() => doc.attacks.splice(i, 1)}
						>
							×
						</button>
					</div>
				{/each}
				<button
					type="button"
					onclick={() =>
						doc.attacks.push({
							name: '',
							ability: 'STRENGTH',
							proficient: true,
							damage: '',
							modifierOnDamage: true
						})}
				>
					Add attack
				</button>
			</div>

			<div class="card">
				<h2>Combat</h2>
				<RefInput label="Armor" type="ITEM" bind:value={doc.armor} />
				<div class="checks">
					<label><input type="checkbox" bind:checked={doc.shield} /> Shield</label>
					<label><input type="checkbox" bind:checked={doc.inspiration} /> Inspiration</label>
				</div>
				<p class="line">Speed <Val label="Speed" value={sheet?.speed} unit="ft" /></p>
				<p class="line">
					Hit dice
					<span>
						{Object.entries(sheet?.hitDice ?? {})
							.map(([die, count]) => `${count}d${die}`)
							.join(' + ') || '–'}
					</span>
				</p>
				<DeathSaves bind:successes={doc.deathSaveSuccesses} bind:failures={doc.deathSaveFailures} />
			</div>
		</section>

		<section class={section('features')} aria-label="Features">
			<div class="card">
				<h2>Features</h2>
				<FeatureList character={doc} {readOnly} />
			</div>
		</section>

		<section class={section('spells')} aria-label="Spells">
			<div class="card">
				<h2>Spellcasting</h2>
				{#each sheet?.spellcasting ?? [] as casting (casting.ability)}
					<p class="line">
						{abilityName(casting.ability)}
						<span>
							DC <Val
								label="Spell save DC ({abilityName(casting.ability)})"
								value={casting.spellSaveDc}
							/>
							Attack <Val
								sign
								label="Spell attack bonus ({abilityName(casting.ability)})"
								value={casting.spellAttackBonus}
							/>
						</span>
					</p>
				{:else}
					<p class="muted">No spellcasting class.</p>
				{/each}
				<div class="slots">
					{#each sheet?.spellSlots ?? [] as slots, level (level)}
						{#if slots > 0}
							<span>
								{ORDINALS[level]}
								<Val
									label="{ORDINALS[level]} level spell slots"
									value={slots}
									why="spell slots by the levels of your spellcasting classes (multiclass table)"
								/>
							</span>
						{/if}
					{/each}
					{#if sheet?.pactMagic}
						<span>
							Pact {ORDINALS[sheet.pactMagic.slotLevel - 1]}
							<Val
								label="Pact magic slots"
								value={sheet.pactMagic.slots}
								why="pact magic slots by warlock level, regained on a short rest"
							/>
						</span>
					{/if}
				</div>
			</div>
			<div class="card">
				<h2>Spells</h2>
				<SpellList bind:spells={doc.spells} {readOnly} />
			</div>
		</section>

		<section class={section('gear')} aria-label="Gear">
			<div class="card">
				<h2>Coins</h2>
				<div class="row coins">
					<label class="field narrow">
						<span>CP</span><input type="number" min="0" bind:value={doc.coins.copper} />
					</label>
					<label class="field narrow">
						<span>SP</span><input type="number" min="0" bind:value={doc.coins.silver} />
					</label>
					<label class="field narrow">
						<span>EP</span><input type="number" min="0" bind:value={doc.coins.electrum} />
					</label>
					<label class="field narrow">
						<span>GP</span><input type="number" min="0" bind:value={doc.coins.gold} />
					</label>
					<label class="field narrow">
						<span>PP</span><input type="number" min="0" bind:value={doc.coins.platinum} />
					</label>
				</div>
				<p class="line">
					Load
					<span>
						<Val
							label="Total load"
							value={sheet?.totalLoad}
							unit="lb"
							why="items × quantity, plus 1 lb per 50 coins"
						/>
						of
						<Val
							label="Carrying capacity"
							value={sheet?.carryingCapacity}
							unit="lb"
							why="15 × Strength score"
						/>
					</span>
				</p>
				<p class="line">
					Push, drag, lift
					<Val
						label="Push, drag, lift"
						value={sheet?.pushDragLiftLimit}
						unit="lb"
						why="30 × Strength score"
					/>
				</p>
			</div>

			<div class="card table items">
				<h2>Inventory</h2>
				{#each doc.inventory as line, i (line)}
					<div class="row">
						<RefInput label="Item" type="ITEM" bind:value={line.item} />
						<label class="field narrow">
							<span>lb each</span><input
								type="number"
								step="any"
								placeholder="auto"
								id="weight-{i}"
								bind:value={line.weight}
							/>
						</label>
						<label class="field narrow">
							<span>Qty</span><input type="number" min="0" bind:value={line.quantity} />
						</label>
						<label class="field narrow">
							<span>Attuned</span><input type="checkbox" bind:checked={line.attuned} />
						</label>
						<button
							type="button"
							class="remove"
							aria-label="Remove item"
							onclick={() => doc.inventory.splice(i, 1)}
						>
							×
						</button>
					</div>
				{/each}
				<button
					type="button"
					onclick={() =>
						doc.inventory.push({ item: null, weight: null, quantity: 1, attuned: false })}
				>
					Add item
				</button>
			</div>
		</section>

		<section class={section('character')} aria-label="Character">
			<div class="card">
				<h2>Notes</h2>
				<label class="field">
					<span>Notes</span><textarea rows="6" bind:value={doc.notes}></textarea>
				</label>
				<label class="field">
					<span>Feats, one per line</span>
					<textarea
						value={doc.feats.join('\n')}
						onchange={(e) => (doc.feats = lines(e.currentTarget.value))}></textarea>
				</label>
			</div>
			<div class="card">
				<h2>Character</h2>
				<RefInput label="Race" type="RACE" bind:value={doc.race} />
				{#each doc.classes as choice, i (choice)}
					<div class="row class">
						<RefInput
							label={i === 0 ? 'Starting class' : 'Class'}
							type="CLASS"
							bind:value={choice.characterClass}
						/>
						<RefInput
							label="Subclass"
							type="SUBCLASS"
							forClass={choice.characterClass?.name}
							bind:value={choice.subclass}
						/>
						<label class="field narrow">
							<span>Level</span><input type="number" min="1" max="20" bind:value={choice.level} />
						</label>
						<label class="field">
							<span>HP rolls</span>
							<input
								placeholder="average"
								value={choice.hitPointRolls.join(', ')}
								onchange={(e) => (choice.hitPointRolls = parseNumbers(e.currentTarget.value))}
							/>
						</label>
						<button
							type="button"
							class="remove"
							aria-label="Remove class"
							onclick={() => doc.classes.splice(i, 1)}
						>
							×
						</button>
					</div>
				{/each}
				<button
					type="button"
					onclick={() =>
						doc.classes.push({ characterClass: null, subclass: null, level: 1, hitPointRolls: [] })}
				>
					Add class
				</button>
				<label class="check">
					<input type="checkbox" bind:checked={doc.jackOfAllTrades} /> Jack of All Trades
				</label>
			</div>

			<div class="card">
				<h2>Ability scores</h2>
				<div class="scores">
					<span></span>
					{#each ABILITIES as ability (ability.key)}<h3>{ability.short}</h3>{/each}
					<span class="label">Base</span>
					{#each ABILITIES as ability (ability.key)}
						<input
							type="number"
							min="1"
							max="30"
							aria-label="{ability.label} base score"
							bind:value={
								() => doc.abilityScores[ability.key],
								(v) => setEntry(doc.abilityScores, ability.key, v)
							}
						/>
					{/each}
					<span class="label">Increase</span>
					{#each ABILITIES as ability (ability.key)}
						<input
							type="number"
							aria-label="{ability.label} chosen increase"
							bind:value={
								() => doc.abilityScoreIncreases[ability.key],
								(v) => setEntry(doc.abilityScoreIncreases, ability.key, v)
							}
						/>
					{/each}
				</div>
			</div>
			<div class="card">
				<h2>Proficiencies and languages</h2>
				<div class="equipment">
					{#each EQUIPMENT as proficiency (proficiency.key)}
						<label>
							<input
								type="checkbox"
								checked={doc.equipmentProficiencies.includes(proficiency.key)}
								onchange={() => toggle(doc.equipmentProficiencies, proficiency.key)}
							/>
							{proficiency.label}
						</label>
					{/each}
				</div>
				<label class="field">
					<span>Other weapons</span><input
						placeholder="such as rapiers, longswords"
						bind:value={doc.otherWeapons}
					/>
				</label>
				<label class="field">
					<span>Languages, one per line</span>
					<textarea
						value={doc.languages.join('\n')}
						onchange={(e) => (doc.languages = lines(e.currentTarget.value))}></textarea>
				</label>
				<label class="field">
					<span>Tools and other proficiencies, one per line</span>
					<textarea
						value={doc.tools.join('\n')}
						onchange={(e) => (doc.tools = lines(e.currentTarget.value))}></textarea>
				</label>
			</div>
			<div class="card">
				<h2>Background</h2>
				<RefInput label="Background" type="BACKGROUND" bind:value={doc.background} />
				<div class="row">
					<label class="field"><span>Player</span><input bind:value={doc.player} /></label>
					<label class="field"><span>Alignment</span><input bind:value={doc.alignment} /></label>
					<label class="field">
						<span>Experience points</span><input
							type="number"
							min="0"
							value={doc.experiencePoints}
							onchange={(e) => (doc.experiencePoints = clamped(e.currentTarget))}
						/>
					</label>
				</div>
				<div class="pairs">
					<label class="field">
						<span>Personality traits</span><textarea bind:value={doc.personalityTraits}></textarea>
					</label>
					<label class="field">
						<span>Ideals</span><textarea bind:value={doc.ideals}></textarea>
					</label>
					<label class="field">
						<span>Bonds</span><textarea bind:value={doc.bonds}></textarea>
					</label>
					<label class="field">
						<span>Flaws</span><textarea bind:value={doc.flaws}></textarea>
					</label>
				</div>
				<label class="field">
					<span>Appearance</span><textarea bind:value={doc.appearance}></textarea>
				</label>
				<label class="field">
					<span>Backstory</span><textarea rows="6" bind:value={doc.backstory}></textarea>
				</label>
			</div>
			<div class="card">
				<h2>Modifiers</h2>
				<p class="muted">
					For what the rules content does not cover, such as a Ring of Protection.
				</p>
				{#each doc.modifiers as modifier, i (modifier)}
					<div class="row">
						<label class="field"><span>Source</span><input bind:value={modifier.source} /></label>
						<label class="field">
							<span>Changes</span>
							<select bind:value={modifier.target}>
								{#each TARGETS as target (target.value)}<option value={target.value}>
										{target.label}
									</option>{/each}
							</select>
						</label>
						<label class="field narrow">
							<span>How</span>
							<select bind:value={modifier.operation}>
								{#each OPERATIONS as operation (operation)}<option value={operation}>
										{operation.toLowerCase()}
									</option>{/each}
							</select>
						</label>
						<label class="field narrow">
							<span>Value</span><input type="number" bind:value={modifier.value} />
						</label>
						<button
							type="button"
							class="remove"
							aria-label="Remove modifier"
							onclick={() => doc.modifiers.splice(i, 1)}
						>
							×
						</button>
					</div>
				{/each}
				<button
					type="button"
					onclick={() =>
						doc.modifiers.push({
							source: '',
							target: 'stat:ARMOR_CLASS',
							operation: 'ADD',
							value: 1
						})}
				>
					Add modifier
				</button>
			</div>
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
	.label {
		font-family: var(--display);
		font-size: 0.68rem;
		letter-spacing: 0.04em;
		color: var(--muted);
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
	.row {
		display: flex;
		flex-wrap: wrap;
		align-items: end;
		gap: 0.5rem;
		padding: 0.5rem 0;
		border-bottom: 1px solid var(--rule-soft);
	}
	.checks {
		display: flex;
		gap: 1.5rem;
		margin-top: 0.5rem;
	}
	.check {
		margin-left: 0.75rem;
	}
	/* One line per entry: the names of the columns stand above the first one only. */
	.table .row {
		display: grid;
		gap: 0 0.4rem;
		padding: 0;
		border: 0;
	}
	.table .row > :global(.field > span) {
		order: -1;
		margin: 0;
	}
	.table .row:not(:first-of-type) > :global(.field > span) {
		position: absolute;
		clip-path: inset(50%);
	}
	.table .row > :global(.field > .source) {
		display: none;
	}
	.table input[type='checkbox'] {
		margin: 0.45rem 0;
	}
	.items .row {
		grid-template-columns: minmax(0, 1fr) 2.75rem 2.25rem 3.25rem 1.75rem;
	}
	/* Two lines: to hit, then the damage with its bonus right after the dice. */
	.attacks .row {
		grid-template-columns: 3.5rem 2rem minmax(0, 1fr) 2.5rem 2.5rem;
		padding-bottom: 0.5rem;
	}
	.attacks .row > .field:first-child {
		grid-column: span 3;
	}
	.attacks :global(.val) {
		padding-block: 0.3rem; /* as high as the inputs beside it */
	}
	.attacks .ability-choice {
		grid-column: 1;
	}
	.attacks .remove {
		grid-area: 1 / -2;
	}
	.table .remove {
		min-width: 0;
		padding: 0.4rem 0;
	}
	.class > :global(.field:not(.narrow)) {
		flex-basis: 6rem;
	}
	.scores {
		display: grid;
		grid-template-columns: auto repeat(6, minmax(0, 1fr));
		align-items: center;
		gap: 0.25rem;
		text-align: center;
	}
	.scores input {
		width: 100%;
		text-align: center;
	}
	.pairs {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr));
		gap: 0 0.75rem;
	}
	.abilities {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(max(6.5rem, 26%), 1fr)); /* never 4 + 2 */
		gap: 0.5rem;
	}
	.ability {
		display: grid;
		justify-items: center;
		gap: 0.2rem;
		padding: 0.6rem 0.35rem 0.5rem;
	}
	.ability h3 {
		margin: 0;
		font-size: 0.75rem;
	}
	/* The score in a small box, as on the printed sheet. */
	.score {
		border: 1px solid var(--rule-soft);
		padding: 0 0.4rem;
	}
	.coins {
		display: grid;
		grid-template-columns: repeat(5, 1fr);
	}
	.save {
		display: flex;
		align-items: center;
		gap: 0.3rem;
	}
	.save > :global(.val) {
		min-width: 2rem;
	}
	.equipment {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: 0.25rem 0.75rem;
	}
	.skill {
		display: grid;
		grid-template-columns: auto auto 1fr auto;
		align-items: center;
		gap: 0.5rem;
		padding: 0.15rem 0;
	}
	.skill.passive {
		grid-template-columns: 1fr auto;
		margin-top: 0.5rem;
	}
	.legend {
		font-size: 0.75rem;
		margin: 0;
	}
	.line {
		display: flex;
		justify-content: space-between;
		align-items: center;
		gap: 0.5rem;
	}
	.slots {
		display: flex;
		flex-wrap: wrap;
		gap: 1rem;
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
		.table {
			grid-column: 1 / -1;
		}
		.items .row {
			grid-template-columns: minmax(0, 1fr) 4rem 3rem 3.5rem 1.75rem;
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
		.ability {
			grid-template-columns: auto auto;
			align-items: center;
			padding-block: 0.4rem;
		}
		.ability h3,
		.save {
			grid-column: 1 / -1;
		}
		.skill {
			padding: 0;
			line-height: 1.2;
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
