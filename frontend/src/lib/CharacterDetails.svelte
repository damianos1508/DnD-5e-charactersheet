<!-- What is entered once or with a level up: notes, race, classes, base scores, proficiencies, background, modifiers. -->
<script lang="ts">
	import {
		ABILITIES,
		EQUIPMENT,
		OPERATIONS,
		TARGETS,
		type Ability,
		type CharacterDocument
	} from './api';
	import { clamped, parseNumbers, toggle } from './format';
	import RefInput from './RefInput.svelte';

	let { doc = $bindable() }: { doc: CharacterDocument } = $props();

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
					() => doc.abilityScores[ability.key], (v) => setEntry(doc.abilityScores, ability.key, v)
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
	<p class="muted">For what the rules content does not cover, such as a Ring of Protection.</p>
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

<style>
	.row {
		padding: 0.5rem 0;
		border-bottom: 1px solid var(--rule-soft);
	}
	.check {
		margin-left: 0.75rem;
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
	.equipment {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: 0.25rem 0.75rem;
	}
</style>
