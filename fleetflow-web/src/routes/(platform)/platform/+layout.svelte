<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { session } from '#lib/session.svelte';
	import Logo from '#lib/components/Logo.svelte';
	import FullScreenLoader from '#lib/components/app/FullScreenLoader.svelte';
	import Avatar from '#lib/components/ui/Avatar.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import type { LayoutProps } from './$types';

	let { children }: LayoutProps = $props();
	let checking = $state(true);

	onMount(() => {
		(async () => {
			await session.init();
			if (!session.loggedIn) {
				await goto(`/login?next=${encodeURIComponent('/platform/tenants')}`, { replace: true });
				return;
			}
			if (!session.platformAdmin) {
				await goto('/app/dashboard', { replace: true });
				return;
			}
			checking = false;
		})();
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
	<FullScreenLoader label="Loading the platform console…" />
{:else}
	<div class="min-h-dvh bg-navy-50">
		<header class="border-b border-navy-800 bg-navy-950 text-white">
			<div class="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-4 sm:px-6">
				<div class="flex items-center gap-4">
					<Logo dark href="/platform/tenants" />
					<span class="hidden rounded-full border border-white/15 bg-white/8 px-2.5 py-1 text-[10.5px] font-semibold tracking-wide text-brand-200 uppercase sm:inline">
						Platform admin
					</span>
				</div>
				<div class="flex items-center gap-2">
					<Button href="/" variant="ghost" size="sm" class="text-navy-300 hover:bg-white/8 hover:text-white">
						<Icon name="globe" size={14} />
						<span class="hidden sm:inline">Website</span>
					</Button>
					<span class="hidden h-6 w-px bg-white/10 sm:block"></span>
					<div class="flex items-center gap-2">
						<Avatar name={session.userName || session.email} size="sm" />
						<span class="hidden text-[12px] font-medium text-navy-200 md:block">{session.email}</span>
					</div>
					<button
						type="button"
						class="rounded-md p-2 text-navy-400 hover:bg-white/10 hover:text-white"
						onclick={signOut}
						title="Sign out"
						aria-label="Sign out"
					>
						<Icon name="logout" size={16} />
					</button>
				</div>
			</div>
		</header>
		<main id="main" class="mx-auto w-full max-w-6xl px-4 py-8 sm:px-6">
			{@render children()}
		</main>
	</div>
{/if}
