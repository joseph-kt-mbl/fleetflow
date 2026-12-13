<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { api } from '#lib/api';
	import type { LoginResponse } from '#lib/contract';
	import { authHome } from '#lib/auth';
	import { session } from '#lib/session.svelte';
	import AuthHeading from '#lib/components/auth/AuthHeading.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Spinner from '#lib/components/ui/Spinner.svelte';

	let phase = $state<'working' | 'error'>('working');
	let error = $state<unknown>(null);

	onMount(() => {
		const code = page.url.searchParams.get('code');
		if (!code) {
			phase = 'error';
			error = new Error('The sign-in response did not include a code.');
			return;
		}
		(async () => {
			try {
				const response = await api.post<LoginResponse>('/auth/oauth/exchange', { code });
				await session.accept(response);
				await goto(authHome(response), { replace: true });
			} catch (err) {
				error = err;
				phase = 'error';
			}
		})();
	});
</script>

<svelte:head>
	<title>Signing you in · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

{#if phase === 'working'}
	<div class="mb-6 flex size-12 items-center justify-center rounded-xl bg-brand-50 text-brand-600 ring-1 ring-brand-100">
		<Spinner size={22} />
	</div>
	<AuthHeading title="Signing you in" description="Exchanging the one-time Google code for a workspace token." />
	<div class="card p-5">
		<div class="flex items-center gap-3 text-[13px] text-navy-500">
			<Spinner size={16} /> Finishing authentication…
		</div>
	</div>
{:else}
	<div class="mb-6 flex size-12 items-center justify-center rounded-xl bg-danger-50 text-danger-600 ring-1 ring-danger-100">
		<Icon name="alertTriangle" size={22} />
	</div>
	<AuthHeading title="Google sign-in failed" description="The code may have expired or already been used." />
	<ErrorState {error} />
	<div class="mt-6 space-y-3">
		<Button href="/login" class="w-full">Try again with Google</Button>
		<Button href="/login" variant="secondary" class="w-full">Sign in with email instead</Button>
	</div>
{/if}
