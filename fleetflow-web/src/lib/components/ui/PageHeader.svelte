<script lang="ts">
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';

	let {
		title,
		description,
		actions,
		back,
		eyebrow,
		children
	}: {
		title: string;
		description?: string;
		actions?: Snippet;
		back?: { href: string; label: string };
		eyebrow?: string;
		children?: Snippet;
	} = $props();
</script>

<div class="mb-6">
	{#if back}
		<a
			href={back.href}
			class="mb-3 inline-flex items-center gap-1.5 text-[13px] font-medium text-navy-500 transition-colors hover:text-brand-700"
		>
			<Icon name="chevronLeft" size={15} />
			{back.label}
		</a>
	{/if}
	<div class="flex flex-wrap items-end justify-between gap-4">
		<div class="min-w-0">
			{#if eyebrow}
				<p class="mb-1 text-[11px] font-semibold tracking-[0.09em] text-brand-700 uppercase">
					{eyebrow}
				</p>
			{/if}
			<h1 class="text-2xl font-semibold text-navy-900">{title}</h1>
			{#if description}<p class="mt-1.5 max-w-2xl text-sm text-navy-500">{description}</p>{/if}
		</div>
		{#if actions}<div class="flex flex-wrap items-center gap-2">{@render actions()}</div>{/if}
	</div>
	{#if children}<div class="mt-4">{@render children()}</div>{/if}
</div>
