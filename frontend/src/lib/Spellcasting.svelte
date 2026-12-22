<!-- Save DC, attack bonus and slots of the classes that cast spells. All of it is calculated. -->
<script lang="ts">
	import { ABILITIES, type Ability, type Sheet } from './api';
	import { ORDINALS } from './spells';
	import Val from './Val.svelte';

	let { sheet }: { sheet: Sheet | null } = $props();

	const abilityName = (key: Ability) => ABILITIES.find((a) => a.key === key)?.label ?? key;
</script>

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

<style>
	.slots {
		display: flex;
		flex-wrap: wrap;
		gap: 1rem;
	}
</style>
