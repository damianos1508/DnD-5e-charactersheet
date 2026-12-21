<!-- Death saves: three successes stabilise, three failures kill. -->
<script lang="ts">
	let { successes = $bindable(), failures = $bindable() }: { successes: number; failures: number } =
		$props();
</script>

<div>
	<h3>Death saves</h3>
	<p class="track">
		Successes
		<span>
			{#each [1, 2, 3] as n (n)}
				<input
					type="checkbox"
					aria-label="Success {n}"
					checked={successes >= n}
					onchange={() => (successes = successes >= n ? n - 1 : n)}
				/>
			{/each}
		</span>
	</p>
	<p class="track">
		Failures
		<span>
			{#each [1, 2, 3] as n (n)}
				<input
					type="checkbox"
					aria-label="Failure {n}"
					checked={failures >= n}
					onchange={() => (failures = failures >= n ? n - 1 : n)}
				/>
			{/each}
		</span>
	</p>
</div>

<style>
	.track {
		display: flex;
		justify-content: space-between;
		align-items: center;
	}
	.track span {
		display: flex;
		gap: 0.4rem;
	}
</style>
