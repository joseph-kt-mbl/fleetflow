<script lang="ts">
	import { formatDateTime } from '#lib/utils';
	import type { Tone } from '#lib/contract';

	let {
		entries
	}: {
		entries: { title: string; at?: string | null; note?: string | null; tone?: Tone }[];
	} = $props();

	const dot: Record<Tone, string> = {
		neutral: 'bg-navy-300 ring-navy-100',
		brand: 'bg-brand-500 ring-brand-100',
		indigo: 'bg-indigo-500 ring-indigo-100',
		success: 'bg-success-600 ring-success-100',
		warning: 'bg-warning-500 ring-warning-100',
		danger: 'bg-danger-600 ring-danger-100',
		dark: 'bg-navy-900 ring-navy-200'
	};
</script>

<ol class="relative space-y-4">
	{#each entries as entry, i (i)}
		<li class="relative flex gap-3">
			<div class="flex flex-col items-center">
				<span class="mt-1.5 size-2.5 shrink-0 rounded-full ring-4 {dot[entry.tone ?? 'brand']}"></span>
				{#if i < entries.length - 1}<span class="mt-1 w-px flex-1 bg-navy-200"></span>{/if}
			</div>
			<div class="min-w-0 pb-1">
				<p class="text-[13px] font-medium text-navy-800">{entry.title}</p>
				{#if entry.at}<p class="mt-0.5 text-[11.5px] text-navy-400">{formatDateTime(entry.at)}</p>{/if}
				{#if entry.note}<p class="mt-1 text-[12.5px] leading-relaxed text-navy-500">{entry.note}</p>{/if}
			</div>
		</li>
	{/each}
</ol>
