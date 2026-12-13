<script lang="ts">
	import Icon from './Icon.svelte';
	import { cn } from '#lib/utils';

	let {
		value = $bindable(''),
		placeholder = 'Search…',
		class: klass = '',
		ariaLabel = 'Search'
	}: { value?: string; placeholder?: string; class?: string; ariaLabel?: string } = $props();
</script>

<div class={cn('relative', klass)}>
	<span class="pointer-events-none absolute top-1/2 left-3 -translate-y-1/2 text-navy-400">
		<Icon name="search" size={16} />
	</span>
	<input
		bind:value
		type="search"
		{placeholder}
		aria-label={ariaLabel}
		class="input pl-9"
	/>
</div>
