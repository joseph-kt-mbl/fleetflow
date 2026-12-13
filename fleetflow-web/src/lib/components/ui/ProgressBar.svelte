<script lang="ts">
	import type { Tone } from '#lib/contract';

	let {
		value,
		tone = 'brand',
		label
	}: { value: number; tone?: Tone; label?: string } = $props();

	const colors: Record<Tone, string> = {
		neutral: 'bg-navy-400',
		brand: 'bg-brand-600',
		indigo: 'bg-indigo-500',
		success: 'bg-success-600',
		warning: 'bg-warning-500',
		danger: 'bg-danger-600',
		dark: 'bg-navy-900'
	};
	const width = $derived(Math.max(0, Math.min(100, value)));
</script>

<div>
	{#if label}
		<div class="mb-1 flex items-center justify-between text-[11.5px] text-navy-500">
			<span>{label}</span>
			<span class="font-semibold text-navy-700">{width}%</span>
		</div>
	{/if}
	<div class="h-1.5 w-full overflow-hidden rounded-full bg-navy-100" role="progressbar" aria-valuenow={width} aria-valuemin="0" aria-valuemax="100">
		<div class="h-full rounded-full {colors[tone]}" style="width: {width}%"></div>
	</div>
</div>
