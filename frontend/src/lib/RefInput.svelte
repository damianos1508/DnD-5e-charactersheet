<!-- Picks content by name. shortcut: plain text without search, M3 part 3 adds autocomplete here. -->
<script lang="ts">
	import type { ContentRef } from './api';

	let { label, value = $bindable() }: { label: string; value: ContentRef | null } = $props();

	function change(event: Event & { currentTarget: HTMLInputElement }) {
		const name = event.currentTarget.value.trim();
		value = name ? { name, source: null } : null;
	}
</script>

<label class="field">
	<span>{label}</span>
	<input value={value?.name ?? ''} onchange={change} />
	{#if value?.source}<small class="source">from {value.source}</small>{/if}
</label>
