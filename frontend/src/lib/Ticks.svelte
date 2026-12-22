<!-- Circles that fill from the left; a tick on a full one empties it and those after it. -->
<script lang="ts">
	let {
		label,
		count,
		value = $bindable()
	}: { label: string; count: number; value: number } = $props();
</script>

<span>
	{#each { length: count }, i (i)}
		<input
			type="checkbox"
			aria-label="{label} {i + 1}"
			checked={value > i}
			onchange={() => (value = value > i ? i : i + 1)}
		/>
	{/each}
</span>

<style>
	span {
		display: flex;
		gap: 0.4rem;
	}
</style>
