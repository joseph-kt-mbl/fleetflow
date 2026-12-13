<script lang="ts">
	import { initials } from '#lib/utils';

	let {
		name,
		size = 'md'
	}: { name: string | null | undefined; size?: 'xs' | 'sm' | 'md' | 'lg' } = $props();

	const sizes = {
		xs: 'size-6 text-[10px]',
		sm: 'size-8 text-[11px]',
		md: 'size-9 text-xs',
		lg: 'size-11 text-sm'
	};
</script>

<span
	class="inline-flex shrink-0 items-center justify-center rounded-full bg-brand-100 font-semibold text-brand-800 ring-1 ring-brand-200 {sizes[size]}"
	title={name ?? undefined}
>
	{initials(name)}
</span>
