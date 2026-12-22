<!-- Death saves: three successes stabilise, three failures kill. -->
<script lang="ts">
	import Ticks from './Ticks.svelte';

	let { successes = $bindable(), failures = $bindable() }: { successes: number; failures: number } =
		$props();
</script>

<div>
	<h3>Death saves</h3>
	<div class="tracks">
		<p class="track">
			Successes <Ticks label="Success" count={3} bind:value={successes} />
		</p>
		<p class="track">
			Failures <Ticks label="Failure" count={3} bind:value={failures} />
		</p>
	</div>
</div>

<style>
	.tracks {
		display: flex;
		flex-wrap: wrap;
		gap: 0 1.5rem;
	}
	.track {
		display: flex;
		align-items: center;
		gap: 0.6rem;
		margin: 0.5rem 0;
	}
</style>
