<script lang="ts">
	import type { Snippet } from 'svelte';
	import { cn } from '#lib/utils';
	import type { Tone } from '#lib/contract';

	let {
		tone = 'neutral',
		label,
		dot = true,
		class: klass = '',
		children
	}: {
		tone?: Tone;
		label?: string;
		dot?: boolean;
		class?: string;
		children?: Snippet;
	} = $props();

	const tones: Record<Tone, string> = {
		neutral: 'bg-navy-100 text-navy-700',
		brand: 'bg-brand-100 text-brand-800',
		indigo: 'bg-indigo-100 text-indigo-700',
		success: 'bg-success-100 text-success-700',
		warning: 'bg-warning-100 text-warning-700',
		danger: 'bg-danger-100 text-danger-700',
		dark: 'bg-navy-900 text-white'
	};
	const dots: Record<Tone, string> = {
		neutral: 'bg-navy-400',
		brand: 'bg-brand-600',
		indigo: 'bg-indigo-600',
		success: 'bg-success-600',
		warning: 'bg-warning-600',
		danger: 'bg-danger-600',
		dark: 'bg-white'
	};
</script>

<span class={cn('pill', tones[tone], klass)}>
	{#if dot}<span class="size-1.5 rounded-full {dots[tone]}" aria-hidden="true"></span>{/if}
	{#if label}{label}{/if}
	{@render children?.()}
</span>
