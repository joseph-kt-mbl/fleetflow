<script lang="ts">
	import Icon from './Icon.svelte';
	import { pageWindow, pluralize } from '#lib/utils';

	let {
		page,
		totalPages,
		totalElements,
		size,
		onchange
	}: {
		page: number;
		totalPages: number;
		totalElements: number;
		size: number;
		onchange: (page: number) => void;
	} = $props();

	const windowed = $derived(pageWindow(page, totalPages));
	const from = $derived(totalElements === 0 ? 0 : page * size + 1);
	const to = $derived(Math.min(totalElements, (page + 1) * size));
</script>

<div class="flex flex-wrap items-center justify-between gap-3 border-t border-navy-200 px-4 py-3">
	<p class="text-xs text-navy-500">
		{#if totalElements === 0}
			No results
		{:else}
			Showing <span class="font-semibold text-navy-700">{from}–{to}</span> of
			<span class="font-semibold text-navy-700">{pluralize(totalElements, 'result')}</span>
		{/if}
	</p>
	{#if totalPages > 1}
		<nav class="flex items-center gap-1" aria-label="Pagination">
			<button
				type="button"
				class="flex size-8 items-center justify-center rounded-md border border-navy-200 bg-white text-navy-600 transition-colors hover:bg-navy-50 disabled:opacity-40"
				disabled={page === 0}
				onclick={() => onchange(page - 1)}
				aria-label="Previous page"
			>
				<Icon name="chevronLeft" size={15} />
			</button>
			{#each windowed as item, i (i)}
				{#if item === 'gap'}
					<span class="px-1 text-xs text-navy-400">…</span>
				{:else}
					<button
						type="button"
						class="size-8 rounded-md border text-xs font-semibold transition-colors {item === page
							? 'border-brand-600 bg-brand-600 text-white'
							: 'border-navy-200 bg-white text-navy-600 hover:bg-navy-50'}"
						onclick={() => onchange(item)}
						aria-current={item === page ? 'page' : undefined}
					>
						{item + 1}
					</button>
				{/if}
			{/each}
			<button
				type="button"
				class="flex size-8 items-center justify-center rounded-md border border-navy-200 bg-white text-navy-600 transition-colors hover:bg-navy-50 disabled:opacity-40"
				disabled={page >= totalPages - 1}
				onclick={() => onchange(page + 1)}
				aria-label="Next page"
			>
				<Icon name="chevronRight" size={15} />
			</button>
		</nav>
	{/if}
</div>
