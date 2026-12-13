<script lang="ts">
	import { page } from '$app/state';
	import { cn } from '#lib/utils';

	const isVehicles = $derived(page.url.pathname.includes('/vehicles'));
</script>

<div class="mb-5 flex gap-1 border-b border-navy-200">
	<a
		href="/app/fleet/vehicles"
		class={cn(
			'-mb-px border-b-2 px-3 py-2 text-[12.5px] font-medium transition-colors',
			isVehicles
				? 'border-brand-600 text-navy-900'
				: 'border-transparent text-navy-500 hover:text-navy-800'
		)}
	>
		Vehicles
	</a>
	<a
		href="/app/fleet/drivers"
		class={cn(
			'-mb-px border-b-2 px-3 py-2 text-[12.5px] font-medium transition-colors',
			!isVehicles
				? 'border-brand-600 text-navy-900'
				: 'border-transparent text-navy-500 hover:text-navy-800'
		)}
	>
		Drivers
	</a>
</div>
