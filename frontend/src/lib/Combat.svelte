<!-- What a fight needs: the attacks first, then armor, speed, hit dice and death saves. -->
<script lang="ts">
	import { ABILITIES, type CharacterDocument, type Sheet } from './api';
	import DeathSaves from './DeathSaves.svelte';
	import RefInput from './RefInput.svelte';
	import Val from './Val.svelte';

	let { doc = $bindable(), sheet }: { doc: CharacterDocument; sheet: Sheet | null } = $props();
</script>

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

<style>
	.checks {
		display: flex;
		gap: 1.5rem;
		margin-top: 0.5rem;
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
</style>
