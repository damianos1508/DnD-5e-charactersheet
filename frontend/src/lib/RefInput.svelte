<!--
	Picks content by name, with suggestions from the server and their source.
	Follows the ARIA combobox pattern: arrow keys move through the list, Enter picks, Escape closes.
	A name that is not in the list stays allowed, for homebrew; it then has no source.
-->
<script lang="ts">
	import { searchContent, type ContentRef, type ContentType, type SearchHit } from './api';

	let {
		label,
		type,
		value = $bindable(),
		forClass = ''
	}: { label: string; type: ContentType; value: ContentRef | null; forClass?: string } = $props();

	const id = $props.id();
	let input = $state<HTMLInputElement>();
	let hits = $state<SearchHit[]>([]);
	let open = $state(false);
	let active = $state(-1);
	let timer: ReturnType<typeof setTimeout> | undefined;
	let request: AbortController | undefined;

	function search(query: string) {
		clearTimeout(timer);
		timer = setTimeout(() => {
			request?.abort();
			request = new AbortController();
			searchContent(type, query.trim(), request.signal, forClass).then(
				(found) => {
					hits = found;
					active = -1;
					open = document.activeElement === input;
				},
				() => undefined // aborted, or the server is away: typing still works without suggestions
			);
		}, 150);
	}

	function pick(hit: SearchHit) {
		value = { name: hit.name, source: hit.attribution.source };
		open = false;
	}

	function commit(text: string) {
		const name = text.trim();
		const hit = hits.find((h) => h.name.toLowerCase() === name.toLowerCase());
		if (hit) {
			pick(hit);
		} else {
			value = name ? { name, source: null } : null;
		}
	}

	function keydown(event: KeyboardEvent & { currentTarget: HTMLInputElement }) {
		if ((event.key === 'ArrowDown' || event.key === 'ArrowUp') && hits.length) {
			event.preventDefault();
			const step = event.key === 'ArrowDown' ? 1 : -1;
			active = open ? (active + step + hits.length) % hits.length : 0;
			open = true;
		} else if (event.key === 'Enter' && open && active >= 0) {
			event.preventDefault();
			pick(hits[active]);
		} else if (event.key === 'Escape' && open) {
			event.preventDefault();
			open = false;
		}
	}
</script>

<div class="field">
	<div class="anchor">
		<input
			bind:this={input}
			id="{id}-input"
			role="combobox"
			aria-expanded={open && hits.length > 0}
			aria-controls="{id}-list"
			aria-autocomplete="list"
			aria-activedescendant={open && active >= 0 ? `${id}-${active}` : undefined}
			autocomplete="off"
			spellcheck="false"
			value={value?.name ?? ''}
			oninput={(event) => search(event.currentTarget.value)}
			onfocus={(event) => search(event.currentTarget.value)}
			onblur={() => (open = false)}
			onchange={(event) => commit(event.currentTarget.value)}
			onkeydown={keydown}
		/>
		<ul id="{id}-list" role="listbox" aria-label={label} hidden={!open || !hits.length}>
			{#each hits as hit, i (hit.name)}
				<!-- The input keeps the focus and handles the keys, as the pattern asks. -->
				<!-- svelte-ignore a11y_click_events_have_key_events -->
				<li
					id="{id}-{i}"
					role="option"
					aria-selected={i === active}
					onpointerdown={(event) => event.preventDefault()}
					onclick={() => pick(hit)}
				>
					{hit.name} <small>{hit.attribution.source}</small>
				</li>
			{/each}
		</ul>
	</div>
	<span><label for="{id}-input">{label}</label></span>
	{#if value?.source}<small class="source">from {value.source}</small>{/if}
</div>

<style>
	.anchor {
		position: relative;
	}
	ul {
		position: absolute;
		z-index: 5;
		top: 100%;
		left: 0;
		min-width: max(100%, 12rem);
		max-height: 16rem;
		overflow-y: auto;
		margin: 0;
		padding: 0;
		list-style: none;
		background: var(--bg);
		border: 1px solid var(--rule);
	}
	li {
		display: flex;
		justify-content: space-between;
		gap: 1rem;
		padding: 0.4rem 0.5rem;
		cursor: pointer;
	}
	li:hover,
	li[aria-selected='true'] {
		background: var(--surface);
		color: var(--accent);
	}
	small {
		color: var(--muted);
	}
</style>
