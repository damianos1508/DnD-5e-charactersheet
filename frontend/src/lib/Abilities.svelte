<!-- What is rolled most: the ability modifiers with their saving throws, and the skills. -->
<script lang="ts">
	import { ABILITIES, SKILLS, type CharacterDocument, type Sheet } from './api';
	import { toggle } from './format';
	import Val from './Val.svelte';

	let { doc = $bindable(), sheet }: { doc: CharacterDocument; sheet: Sheet | null } = $props();
</script>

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

<style>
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
	.save {
		display: flex;
		align-items: center;
		gap: 0.3rem;
	}
	.save > :global(.val) {
		min-width: 2rem;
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
	@media (min-width: 768px) {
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
	}
</style>
