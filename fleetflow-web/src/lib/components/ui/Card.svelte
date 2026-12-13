<script lang="ts">
	import type { Snippet } from 'svelte';
	import { cn } from '#lib/utils';

	let {
		title,
		description,
		actions,
		padded = true,
		class: klass = '',
		children
	}: {
		title?: string;
		description?: string;
		actions?: Snippet;
		padded?: boolean;
		class?: string;
		children?: Snippet;
	} = $props();
</script>

<section class={cn('card', klass)}>
	{#if title || description || actions}
		<header class="flex flex-wrap items-start justify-between gap-3 border-b border-navy-200 px-5 py-4">
			<div>
				{#if title}<h2 class="text-[15px] font-semibold text-navy-900">{title}</h2>{/if}
				{#if description}<p class="mt-0.5 text-[13px] text-navy-500">{description}</p>{/if}
			</div>
			{#if actions}<div class="flex items-center gap-2">{@render actions()}</div>{/if}
		</header>
	{/if}
	<div class={padded ? 'p-5' : ''}>
		{@render children?.()}
	</div>
</section>
