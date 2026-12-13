<script lang="ts">
	import { api } from '#lib/api';
	import { validEmail } from '#lib/auth';
	import AuthHeading from '#lib/components/auth/AuthHeading.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Input from '#lib/components/ui/Input.svelte';

	let email = $state('');
	let error = $state<unknown>(null);
	let fieldError = $state('');
	let loading = $state(false);
	let sent = $state(false);

	async function submit(event: SubmitEvent) {
		event.preventDefault();
		error = null;
		fieldError = '';
		if (!validEmail(email)) {
			fieldError = 'Enter a valid email address.';
			return;
		}
		loading = true;
		try {
			await api.post('/auth/forgot-password', { email: email.trim() });
			sent = true;
		} catch (err) {
			error = err;
		} finally {
			loading = false;
		}
	}
</script>

<svelte:head>
	<title>Reset your password · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

{#if sent}
	<div class="mb-6 flex size-12 items-center justify-center rounded-xl bg-brand-50 text-brand-600 ring-1 ring-brand-100">
		<Icon name="mail" size={22} />
	</div>
	<AuthHeading
		title="Check your inbox"
		description="If an account exists for that address, a password reset link is on its way."
	/>
	<Alert tone="brand">
		The link expires in 30 minutes and can be used once. Check your spam folder if it does not arrive within a
		few minutes.
	</Alert>
	<div class="mt-6 space-y-3">
		<Button href="/login" class="w-full">Back to sign in</Button>
		<Button variant="secondary" class="w-full" onclick={() => (sent = false)}>Use a different email</Button>
	</div>
{:else}
	<AuthHeading
		title="Forgot your password?"
		description="Enter the email on your FleetFlow account and we will send a one-time reset link."
	/>
	<form class="space-y-4" onsubmit={submit} novalidate>
		<Field label="Email" error={fieldError} htmlFor="forgot-email">
			<Input
				id="forgot-email"
				type="email"
				autocomplete="email"
				placeholder="you@company.com"
				bind:value={email}
				disabled={loading}
			/>
		</Field>
		{#if error}<ErrorState {error} />{/if}
		<Button type="submit" class="w-full" size="lg" loading={loading} disabled={loading}>
			Send reset link
		</Button>
	</form>
	<p class="mt-6 text-center text-[12.5px] text-navy-500">
		Remembered it?
		<a href="/login" class="font-medium text-brand-700 hover:underline">Back to sign in</a>
	</p>
	<div class="mt-6">
		<Alert tone="neutral" icon="shield">
			Reset requests are rate limited (5 per minute). The response never reveals whether an email is registered.
		</Alert>
	</div>
{/if}
