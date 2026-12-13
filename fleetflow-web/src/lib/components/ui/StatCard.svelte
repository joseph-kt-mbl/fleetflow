<script lang="ts">
	import type { Tone } from '#lib/contract';
	import Icon from './Icon.svelte';
	import { cn } from '#lib/utils';

	let {
		label,
		value,
		hint,
		icon,
		tone = 'brand'
	}: { label: string; value: string | number; hint?: string; icon?: string; tone?: Tone } = $props();

	const tones: Record<Tone, string> = {
		neutral: 'text-navy-500 bg-navy-100',
		brand: 'text-brand-700 bg-brand-50',
		indigo: 'text-indigo-600 bg-indigo-50',
		success: 'text-success-600 bg-success-50',
		warning: 'text-warning-600 bg-warning-50',
		danger: 'text-danger-600 bg-danger-50',
		dark: 'text-white bg-navy-900'
	};
</script>

<div class="card p-4">
	<div class="flex items-start justify-between gap-3">
		<div class="min-w-0">
			<p class="text-[12px] font-medium text-navy-500">{label}</p>
			<p class="mt-1.5 text-2xl font-semibold tracking-tight text-navy-900">{value}</p>
			{#if hint}<p class="mt-1 text-[11.5px] text-navy-400">{hint}</p>{/if}
		</div>
		{#if icon}
			<span class={cn('flex size-9 shrink-0 items-center justify-center rounded-lg', tones[tone])}>
				<Icon name={icon} size={17} />
			</span>
		{/if}
	</div>
</div>
