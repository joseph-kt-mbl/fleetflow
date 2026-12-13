<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { Tone } from '#lib/contract';
	import Icon from './Icon.svelte';

	let {
		tone = 'brand',
		title,
		icon,
		children
	}: {
		tone?: Tone;
		title?: string;
		icon?: string;
		children?: Snippet;
	} = $props();

	const styles: Record<Tone, { box: string; icon: string }> = {
		neutral: { box: 'border-navy-200 bg-navy-50 text-navy-700', icon: 'text-navy-500' },
		brand: { box: 'border-brand-100 bg-brand-50 text-brand-900', icon: 'text-brand-600' },
		indigo: { box: 'border-indigo-100 bg-indigo-50 text-indigo-900', icon: 'text-indigo-600' },
		success: { box: 'border-success-100 bg-success-50 text-success-700', icon: 'text-success-600' },
		warning: { box: 'border-warning-100 bg-warning-50 text-warning-700', icon: 'text-warning-600' },
		danger: { box: 'border-danger-100 bg-danger-50 text-danger-700', icon: 'text-danger-600' },
		dark: { box: 'border-navy-800 bg-navy-900 text-white', icon: 'text-brand-300' }
	};
	const s = $derived(styles[tone]);
</script>

<div class="flex items-start gap-3 rounded-lg border px-4 py-3 text-[13px] {s.box}">
	<Icon name={icon ?? (tone === 'danger' ? 'alertTriangle' : tone === 'success' ? 'checkCircle' : 'info')} size={17} class="mt-0.5 shrink-0 {s.icon}" />
	<div class="min-w-0 leading-relaxed">
		{#if title}<p class="font-semibold">{title}</p>{/if}
		{@render children?.()}
	</div>
</div>
