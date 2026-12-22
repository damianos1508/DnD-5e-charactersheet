<!-- Death saves: three successes stabilise, three failures kill. -->
<script lang="ts">
	let { successes = $bindable(), failures = $bindable() }: { successes: number; failures: number } =
		$props();
</script>

<div>
	<h3>Death saves</h3>
	<div class="tracks">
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
	.track span {
		display: flex;
		gap: 0.4rem;
	}
</style>
