<!-- The app's own logo: a twenty-sided die as a line drawing. Never the D&D logo, a trademark of Wizards of the Coast. -->
<script lang="ts">
	let { size = 24 }: { size?: number } = $props();
</script>

<svg
	width={size}
	height={size}
	viewBox="0 0 24 24"
	fill="none"
	stroke="currentColor"
	stroke-width="1.3"
	stroke-linejoin="round"
	aria-hidden="true"
>
	<path d="M12 2 20.66 7v10L12 22l-8.66-5V7z" />
	<path d="M12 6.5l4.76 8.25H7.24z" />
	<path
		d="M12 6.5 3.34 7M12 6.5V2M12 6.5 20.66 7M16.76 14.75 20.66 7M16.76 14.75 20.66 17M16.76 14.75 12 22M7.24 14.75 12 22M7.24 14.75 3.34 17M7.24 14.75 3.34 7"
	/>
</svg>
