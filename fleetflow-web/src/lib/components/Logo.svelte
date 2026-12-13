<script lang="ts">
	let {
		href = '/',
		dark = false,
		compact = false
	}: { href?: string; dark?: boolean; compact?: boolean } = $props();
</script>

<a {href} class="inline-flex items-center gap-2.5" aria-label="FleetFlow home">
	<span
		class="relative flex size-8 shrink-0 items-center justify-center rounded-lg {dark
			? 'bg-brand-500/15 ring-1 ring-brand-400/30'
			: 'bg-navy-900'}"
	>
		<svg viewBox="0 0 24 24" width="19" height="19" fill="none" aria-hidden="true">
			<path
				d="M6 18V9.5c0-1.4 1.1-2.5 2.5-2.5H13c1.7 0 3 1.3 3 3s-1.3 3-3 3H9.5"
				stroke={dark ? '#93c5fd' : '#ffffff'}
				stroke-width="2"
				stroke-linecap="round"
			/>
			<circle cx="17.5" cy="6" r="2" fill={dark ? '#60a5fa' : '#3b82f6'} />
			<circle cx="6" cy="18.5" r="1.5" fill={dark ? '#60a5fa' : '#3b82f6'} />
		</svg>
	</span>
	{#if !compact}
		<span class="text-[17px] font-semibold tracking-tight {dark ? 'text-white' : 'text-navy-900'}">
			Fleet<span class="text-brand-500">Flow</span>
		</span>
	{/if}
</a>
