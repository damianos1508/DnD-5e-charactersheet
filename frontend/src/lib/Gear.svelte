<!-- Coins, what the character can carry, and the inventory. -->
<script lang="ts">
	import type { CharacterDocument, Sheet } from './api';
	import RefInput from './RefInput.svelte';
	import Val from './Val.svelte';

	let { doc = $bindable(), sheet }: { doc: CharacterDocument; sheet: Sheet | null } = $props();
</script>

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
		onclick={() => doc.inventory.push({ item: null, weight: null, quantity: 1, attuned: false })}
	>
		Add item
	</button>
</div>

<style>
	.items .row {
		grid-template-columns: minmax(0, 1fr) 2.75rem 2.25rem 3.25rem 1.75rem;
	}
	.coins {
		padding: 0.5rem 0;
		border-bottom: 1px solid var(--rule-soft);
		display: grid;
		grid-template-columns: repeat(5, 1fr);
	}
	@media (min-width: 768px) {
		.items .row {
			grid-template-columns: minmax(0, 1fr) 4rem 3rem 3.5rem 1.75rem;
		}
	}
</style>
