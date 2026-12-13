<script lang="ts">
	import { cn } from '#lib/utils';

	let {
		value = $bindable(''),
		items,
		class: klass = '',
		ariaLabel = 'Tabs',
		onchange
	}: {
		value?: string;
		items: { value: string; label: string; count?: number }[];
		class?: string;
		ariaLabel?: string;
		onchange?: (value: string) => void;
	} = $props();
</script>

<div class={cn('scrollbar-thin -mb-px flex gap-1 overflow-x-auto border-b border-navy-200', klass)} role="tablist" aria-label={ariaLabel}>
	{#each items as item (item.value)}
		<button
			type="button"
			role="tab"
			aria-selected={value === item.value}
			class={cn(
				'relative flex shrink-0 items-center gap-1.5 border-b-2 px-3 py-2.5 text-[13px] font-medium transition-colors',
				value === item.value
					? 'border-brand-600 text-brand-700'
					: 'border-transparent text-navy-500 hover:border-navy-300 hover:text-navy-800'
			)}
			onclick={() => {
				value = item.value;
				onchange?.(item.value);
			}}
		>
			{item.label}
			{#if item.count !== undefined}
				<span
					class={cn(
						'rounded-full px-1.5 py-0.5 text-[10.5px] font-semibold tabular-nums',
						value === item.value ? 'bg-brand-100 text-brand-800' : 'bg-navy-100 text-navy-500'
					)}
				>
					{item.count}
				</span>
			{/if}
		</button>
	{/each}
</div>
