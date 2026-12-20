<script lang="ts">
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { session } from '#lib/session.svelte';
	import { authHome, safeNext, validEmail } from '#lib/auth';
	import AuthHeading from '#lib/components/auth/AuthHeading.svelte';
	import GoogleButton from '#lib/components/auth/GoogleButton.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Input from '#lib/components/ui/Input.svelte';

	let email = $state('');
	let password = $state('');
	let show = $state(false);
	let error = $state<unknown>(null);
	let fieldErrors = $state<{ email?: string; password?: string }>({});
	let loading = $state(false);

	async function submit(event: SubmitEvent) {
		event.preventDefault();
		error = null;
		fieldErrors = {};
		if (!validEmail(email)) fieldErrors.email = 'Enter a valid email address.';
		if (!password) fieldErrors.password = 'Enter your password.';
		if (Object.keys(fieldErrors).length) return;

		loading = true;
		try {
			const response = await session.signIn(email.trim(), password);
			await goto(safeNext(page.url.searchParams.get('next')) ?? authHome(response));
		} catch (err) {
			error = err;
		} finally {
			loading = false;
		}
	}
</script>

<svelte:head>
	<title>Sign in · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

<AuthHeading title="Welcome back" description="Sign in to your company workspace." />

{#if page.url.searchParams.get('expired')}
	<div class="mb-5">
		<Alert tone="warning" title="Session ended">
			Your session expired or was signed out elsewhere. Sign in again to continue.
		</Alert>
	</div>
{/if}

{#if page.url.searchParams.get('oauth') === 'unlinked'}
	<div class="mb-5">
		<Alert tone="warning" title="Google account not linked">
			That Google account is not linked to your FleetFlow account. Sign in with your email and password, then
			connect Google from Settings. If you don't have an account yet, create a company workspace from the register page.
		</Alert>
	</div>
{:else if page.url.searchParams.get('oauth') === 'inactive'}
	<div class="mb-5">
		<Alert tone="danger" title="Account unavailable">
			The FleetFlow account linked to that Google account is suspended or inactive. Contact your company
			administrator.
		</Alert>
	</div>
{:else if page.url.searchParams.get('oauth') === 'email_conflict'}
	<div class="mb-5">
		<Alert tone="danger" title="Google email belongs to another account">
			That Google email is the sign-in email for a different FleetFlow account. Google sign-in was blocked.
			Contact your administrator, or sign in with that account's email and password.
		</Alert>
	</div>
{:else if page.url.searchParams.get('oauth') === 'failed'}
	<div class="mb-5">
		<Alert tone="danger" title="Google sign-in failed">
			Google did not return a verified email address. Try again or sign in with email and password.
		</Alert>
	</div>
{/if}

<GoogleButton intent="login" />

<div class="my-5 flex items-center gap-3">
	<span class="h-px flex-1 bg-navy-200"></span>
	<span class="text-[11px] font-medium tracking-wide text-navy-400 uppercase">or with email</span>
	<span class="h-px flex-1 bg-navy-200"></span>
</div>

<form class="space-y-4" onsubmit={submit} novalidate>
	<Field label="Work email" error={fieldErrors.email} htmlFor="login-email">
		<Input
			id="login-email"
			type="email"
			autocomplete="email"
			placeholder="you@company.com"
			bind:value={email}
			disabled={loading}
		/>
	</Field>
	<Field label="Password" error={fieldErrors.password} htmlFor="login-password">
		<div class="relative">
			<Input
				id="login-password"
				type={show ? 'text' : 'password'}
				autocomplete="current-password"
				placeholder="Your password"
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

	{#if error}
		<ErrorState {error} />
	{/if}

	<div class="flex items-center justify-between">
		<a href="/forgot-password" class="text-[12.5px] font-medium text-brand-700 hover:underline">Forgot password?</a>
		<span class="text-[11.5px] text-navy-400">Sessions expire after 30 days</span>
	</div>

	<Button type="submit" class="w-full" size="lg" loading={loading} disabled={loading}>
		Sign in
	</Button>
</form>

<div class="mt-6 rounded-lg border border-navy-200 bg-navy-50 px-4 py-3 text-[12.5px] leading-relaxed text-navy-500">
	New to FleetFlow?
	<a href="/register" class="font-medium text-brand-700 hover:underline">Create a company workspace</a>.
	If you were invited, open the link from your invitation email.
</div>

<div class="mt-5">
	<Alert tone="neutral" icon="shield">
		Sign-in attempts are rate limited (10 per minute per IP). Repeated failures return a retry timer instead of
		revealing whether an email exists.
	</Alert>
</div>
