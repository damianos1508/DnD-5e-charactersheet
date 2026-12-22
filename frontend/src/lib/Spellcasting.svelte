<!-- Save DC and attack bonus of the classes that cast spells, and their slots to tick off. -->
<script lang="ts">
	import { ABILITIES, type Ability, type CharacterDocument, type Sheet } from './api';
	import { ORDINALS } from './spells';
	import Ticks from './Ticks.svelte';
	import Val from './Val.svelte';

	let { doc = $bindable(), sheet }: { doc: CharacterDocument; sheet: Sheet | null } = $props();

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
					<Ticks
						label="Used {ORDINALS[level]} level slot"
						count={slots}
						bind:value={
							() => doc.usedSpellSlots[level + 1] ?? 0,
							(used) => (doc.usedSpellSlots[level + 1] = used)
						}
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
				<Ticks
					label="Used pact magic slot"
					count={sheet.pactMagic.slots}
					bind:value={doc.usedPactSlots}
				/>
			</span>
		{/if}
	</div>
	{#if sheet?.pactMagic || sheet?.spellSlots.some((slots) => slots > 0)}
		<p class="muted">
			Tick a slot when you use it. A long rest frees all of them{sheet.pactMagic
				? ', a short rest only those of pact magic'
				: ''}.
		</p>
		<div class="row">
			{#if sheet.pactMagic}
				<button type="button" onclick={() => (doc.usedPactSlots = 0)}>Short rest</button>
			{/if}
			<button
				type="button"
				onclick={() => {
					doc.usedSpellSlots = {};
					doc.usedPactSlots = 0;
				}}
			>
				Long rest
			</button>
		</div>
	{/if}
</div>

<style>
	.slots {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(13rem, 1fr));
		gap: 0.6rem 1rem;
	}
	.slots > span {
		display: grid;
		grid-template-columns: 4rem 2.5rem auto;
		justify-content: start;
		align-items: center;
		gap: 0.5rem;
	}
</style>
