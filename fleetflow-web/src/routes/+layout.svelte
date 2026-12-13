<script lang="ts">
	import '@fontsource-variable/inter';
	import './layout.css';
	import favicon from '#lib/assets/favicon.svg';
	import { QueryClientProvider } from '@tanstack/svelte-query';
	import { Toaster } from 'svelte-sonner';
	import { queryClient } from '#lib/queries';
	import type { LayoutProps } from './$types';

	let { children }: LayoutProps = $props();
</script>

<svelte:head>
	<link rel="icon" href={favicon} />
	<meta name="theme-color" content="#0b1220" />
	<meta name="color-scheme" content="light" />
	<meta
		name="description"
		content="FleetFlow is the operations workspace for dispatch, fleet, delivery tracking and billing."
	/>
</svelte:head>

<QueryClientProvider client={queryClient}>
	{@render children()}
</QueryClientProvider>

<Toaster position="top-right" richColors closeButton duration={4000} />
