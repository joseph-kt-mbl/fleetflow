<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { session } from '#lib/session.svelte';
	import FullScreenLoader from '#lib/components/app/FullScreenLoader.svelte';
	import Sidebar from '#lib/components/app/Sidebar.svelte';
	import Topbar from '#lib/components/app/Topbar.svelte';
	import type { LayoutProps } from './$types';

	let { children }: LayoutProps = $props();
	let checking = $state(true);
	let sidebarOpen = $state(false);

	onMount(() => {
		let cancelled = false;
		(async () => {
			await session.init();
			if (cancelled) return;
			if (!session.loggedIn) {
				const next = page.url.pathname + page.url.search;
				await goto(`/login?next=${encodeURIComponent(next)}`, { replace: true });
				return;
			}
			if (session.platformAdmin) {
				await goto('/platform/tenants', { replace: true });
				return;
			}
			if (!session.tenantId) {
				await goto('/select-workspace', { replace: true });
				return;
			}
			checking = false;
		})();

		const onExpired = () => {
			goto('/login?expired=1', { replace: true });
		};
		window.addEventListener('ff:session-expired', onExpired);
		return () => {
			cancelled = true;
			window.removeEventListener('ff:session-expired', onExpired);
		};
	});

	async function signOut() {
		await session.signOut();
		await goto('/login', { replace: true });
	}
</script>

<svelte:head>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

{#if checking}
	<FullScreenLoader label="Loading your workspace…" />
{:else}
	<div class="min-h-dvh bg-navy-50">
		<Sidebar bind:open={sidebarOpen} onsignout={signOut} />
		<div class="flex min-h-dvh flex-col lg:pl-[262px]">
			<Topbar onmenu={() => (sidebarOpen = true)} onsignout={signOut} />
			<main id="main" class="mx-auto w-full max-w-[1440px] flex-1 px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
				{@render children()}
			</main>
			<footer class="mx-auto w-full max-w-[1440px] px-4 pb-6 text-[11px] text-navy-400 sm:px-6 lg:px-8">
				FleetFlow · tenant {session.tenantId?.slice(0, 8)} · data scoped to your signed workspace
			</footer>
		</div>
	</div>
{/if}
