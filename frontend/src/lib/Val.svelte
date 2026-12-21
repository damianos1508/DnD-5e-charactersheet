<!-- A derived value. Tapping it opens the explanation bar of the page (id "explanation"). -->
<script lang="ts">
	import type { Value } from './api';
	import { explanation } from './explanation.svelte';
	import { explain, signed } from './format';

	let {
		label,
		value,
		why = '',
		sign = false,
		unit = '',
		big = false
	}: {
		label: string;
		/** A value with parts, or a plain number explained by {@link why}. Missing while the sheet is incomplete. */
		value: Value | number | null | undefined;
		why?: string;
		sign?: boolean;
		unit?: string;
		big?: boolean;
	} = $props();

	const total = $derived(value == null ? null : typeof value === 'number' ? value : value.total);
	const shown = $derived(
		total === null ? '–' : (sign ? signed(total) : String(total)) + (unit ? ` ${unit}` : '')
	);
	const flag = $derived(
		typeof value === 'object' && value !== null && value.advantage !== value.disadvantage
			? value.advantage
				? 'adv'
				: 'dis'
			: ''
	);

	function open() {
		explanation.label = label;
		explanation.text = typeof value === 'number' ? `${shown}: ${why}` : value ? explain(value) : '';
	}
</script>

<button
	type="button"
	class={['val', { big }]}
	popovertarget="explanation"
	popovertargetaction="show"
	disabled={total === null}
	aria-label="{label} {shown}"
	onclick={open}
>
	{shown}{#if flag}<small class="flag">{flag}</small>{/if}
</button>
