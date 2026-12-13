<script lang="ts">
	import { onMount } from 'svelte';
	import { page } from '$app/state';
	import { api } from '#lib/api';
	import AuthHeading from '#lib/components/auth/AuthHeading.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Spinner from '#lib/components/ui/Spinner.svelte';

	let phase = $state<'working' | 'done' | 'error'>('working');
	let error = $state<unknown>(null);
	let token = $state('');

	onMount(() => {
		token = page.url.searchParams.get('token') ?? '';
		if (!token) {
			phase = 'error';
			error = new Error('This verification link is missing its token.');
			return;
		}
		(async () => {
			try {
				await api.post('/auth/verify-email', { token });
				phase = 'done';
			} catch (err) {
				error = err;
				phase = 'error';
			}
		})();
	});
</script>

<svelte:head>
	<title>Verify your email · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

{#if phase === 'working'}
	<div class="mb-6 flex size-12 items-center justify-center rounded-xl bg-brand-50 text-brand-600 ring-1 ring-brand-100">
		<Spinner size={22} />
	</div>
	<AuthHeading title="Verifying your email" description="This only takes a moment." />
	<div class="card p-5">
		<div class="flex items-center gap-3 text-[13px] text-navy-500">
			<Spinner size={16} />
			Confirming the one-time verification token…
		</div>
	</div>
{:else if phase === 'done'}
	<div class="mb-6 flex size-12 items-center justify-center rounded-xl bg-success-50 text-success-600 ring-1 ring-success-100">
		<Icon name="checkCircle" size={24} />
	</div>
	<AuthHeading title="Email verified" description="Your account is active. Sign in to open your workspace." />
	<Alert tone="success">
		If you created a company during registration, the workspace is now verified and ready for your team.
	</Alert>
	<div class="mt-6 space-y-3">
		<Button href="/login" class="w-full" size="lg">Continue to sign in</Button>
		<Button href="/" variant="secondary" class="w-full">Back to the website</Button>
	</div>
{:else}
	<div class="mb-6 flex size-12 items-center justify-center rounded-xl bg-danger-50 text-danger-600 ring-1 ring-danger-100">
		<Icon name="alertTriangle" size={22} />
	</div>
	<AuthHeading title="That link did not work" description="It may have expired or already been used." />
	<ErrorState {error} />
	<div class="mt-6 space-y-3">
		<Button href="/login" class="w-full">Go to sign in</Button>
		<Button href="/register" variant="secondary" class="w-full">Create a workspace</Button>
	</div>
{/if}
