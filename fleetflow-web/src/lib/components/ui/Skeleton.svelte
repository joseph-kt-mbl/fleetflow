<script lang="ts">
	let {
		rows = 3,
		class: klass = ''
	}: { rows?: number; class?: string } = $props();
</script>

<div class="space-y-2 {klass}" aria-hidden="true">
	{#each Array(rows) as _, i (i)}
		<div class="h-4 animate-pulse rounded bg-navy-100" style="width: {90 - i * 8}%"></div>
	{/each}
</div>
