<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { api } from '#lib/api';
	import { confirmProblem, passwordProblem } from '#lib/auth';
	import AuthHeading from '#lib/components/auth/AuthHeading.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Input from '#lib/components/ui/Input.svelte';

	let token = $state('');
	let password = $state('');
	let confirm = $state('');
	let show = $state(false);
	let error = $state<unknown>(null);
	let fieldErrors = $state<{ password?: string; confirm?: string }>({});
	let loading = $state(false);

	onMount(() => {
		token = page.url.searchParams.get('token') ?? '';
	});

	async function submit(event: SubmitEvent) {
		event.preventDefault();
		error = null;
		fieldErrors = {};
		if (!token) {
			error = new Error('This reset link is missing its token. Request a new link.');
			return;
		}
		const p = passwordProblem(password);
		if (p) fieldErrors.password = p;
		const c = confirmProblem(password, confirm);
		if (c) fieldErrors.confirm = c;
		if (Object.keys(fieldErrors).length) return;
		loading = true;
		try {
			await api.post('/auth/reset-password', { token, newPassword: password });
			await goto('/login?reset=1', { replace: true });
		} catch (err) {
			error = err;
		} finally {
			loading = false;
		}
	}
</script>

<svelte:head>
	<title>Choose a new password · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

<AuthHeading
	title="Choose a new password"
	description="Set a strong password for your FleetFlow account. All other sessions are revoked when the reset succeeds."
/>

{#if !token}
	<Alert tone="warning" title="This link is incomplete">
		Open the reset link from your email again, or request a new one.
	</Alert>
	<div class="mt-5">
		<Button href="/forgot-password" class="w-full">Request a new link</Button>
	</div>
{:else}
	<form class="space-y-4" onsubmit={submit} novalidate>
		<Field label="New password" hint="At least 10 characters" error={fieldErrors.password} htmlFor="reset-password">
			<div class="relative">
				<Input
					id="reset-password"
					type={show ? 'text' : 'password'}
					autocomplete="new-password"
					bind:value={password}
					disabled={loading}
					class="pr-10"
				/>
				<button
					type="button"
					class="absolute top-1/2 right-2 -translate-y-1/2 rounded p-1.5 text-navy-400 hover:text-navy-700"
					onclick={() => (show = !show)}
					aria-label={show ? 'Hide password' : 'Show password'}
				>
					<Icon name={show ? 'eyeOff' : 'eye'} size={16} />
				</button>
			</div>
		</Field>
		<Field label="Confirm new password" error={fieldErrors.confirm} htmlFor="reset-confirm">
			<Input
				id="reset-confirm"
				type={show ? 'text' : 'password'}
				autocomplete="new-password"
				bind:value={confirm}
				disabled={loading}
			/>
		</Field>
		{#if error}<ErrorState {error} />{/if}
		<Button type="submit" class="w-full" size="lg" loading={loading} disabled={loading}>
			Update password
		</Button>
	</form>
	<div class="mt-6">
		<Alert tone="neutral" icon="key">
			Reset links are single-use. If this one has expired, request a fresh link from the sign-in page.
		</Alert>
	</div>
{/if}
