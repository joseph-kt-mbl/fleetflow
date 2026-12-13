<script lang="ts">
	import type { Snippet } from 'svelte';

	let {
		title,
		description,
		children
	}: { title: string; description?: string; children?: Snippet } = $props();
</script>

<div class="mb-7">
	<h1 class="text-[26px] leading-tight font-semibold tracking-[-0.02em] text-navy-950">{title}</h1>
	{#if description}<p class="mt-2 text-[13.5px] leading-relaxed text-navy-500">{description}</p>{/if}
	{@render children?.()}
</div>
