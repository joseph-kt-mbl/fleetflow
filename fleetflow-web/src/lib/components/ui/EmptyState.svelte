<script lang="ts">
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';

	let {
		title,
		description,
		icon = 'package',
		action,
		compact = false
	}: {
		title: string;
		description?: string;
		icon?: string;
		action?: Snippet;
		compact?: boolean;
	} = $props();
</script>

<div class="flex flex-col items-center justify-center text-center {compact ? 'px-4 py-8' : 'px-6 py-16'}">
	<div class="mb-4 flex size-12 items-center justify-center rounded-xl bg-brand-50 text-brand-600 ring-1 ring-brand-100">
		<Icon name={icon} size={22} />
	</div>
	<h3 class="text-sm font-semibold text-navy-900">{title}</h3>
	{#if description}<p class="mt-1.5 max-w-sm text-[13px] leading-relaxed text-navy-500">{description}</p>{/if}
	{#if action}<div class="mt-5">{@render action()}</div>{/if}
</div>
