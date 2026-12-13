<script lang="ts">
	import MarketingHeader from '#lib/components/marketing/MarketingHeader.svelte';
	import MarketingFooter from '#lib/components/marketing/MarketingFooter.svelte';
	import type { LayoutProps } from './$types';

	let { children }: LayoutProps = $props();
</script>

<div class="flex min-h-dvh flex-col bg-white">
	<MarketingHeader />
	<main id="main" class="flex-1">{@render children()}</main>
	<MarketingFooter />
</div>
