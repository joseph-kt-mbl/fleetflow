<script lang="ts">
	import Spinner from '#lib/components/ui/Spinner.svelte';
	import Logo from '#lib/components/Logo.svelte';

	let { label = 'Loading workspace…' }: { label?: string } = $props();
</script>

<div class="flex min-h-dvh flex-col items-center justify-center gap-5 bg-navy-50">
	<Logo />
	<div class="flex items-center gap-2.5 text-[13px] font-medium text-navy-500">
		<Spinner size={16} />
		{label}
	</div>
</div>
