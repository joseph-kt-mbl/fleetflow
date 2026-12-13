<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { api, ApiError } from '#lib/api';
	import type { LoginResponse } from '#lib/contract';
	import { authHome } from '#lib/auth';
	import { session } from '#lib/session.svelte';
	import AuthHeading from '#lib/components/auth/AuthHeading.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Spinner from '#lib/components/ui/Spinner.svelte';

	type Details = { email: string; name: string };

	let details = $state<Details | null>(null);
	let loading = $state(true);
	let submitting = $state(false);
	let error = $state<unknown>(null);
	let fieldErrors = $state<Record<string, string>>({});

	let companyName = $state('');
	let contactEmail = $state('');
	let contactPhone = $state('');
	let ownerName = $state('');

	onMount(async () => {
		try {
			const result = await api.get<Details>('/auth/oauth/registration-details');
			details = result;
			ownerName = result.name ?? '';
			contactEmail = result.email ?? '';
		} catch (err) {
			error = err;
		} finally {
			loading = false;
		}
	});

	async function submit(event: SubmitEvent) {
		event.preventDefault();
		error = null;
		fieldErrors = {};
		if (!companyName.trim()) fieldErrors.companyName = 'Enter the company name.';
		if (!ownerName.trim()) fieldErrors.ownerName = 'Enter the owner name.';
		if (Object.keys(fieldErrors).length) return;
		submitting = true;
		try {
			const response = await api.post<LoginResponse>('/auth/oauth/register-company', {
				companyName: companyName.trim(),
				contactEmail: contactEmail.trim() || null,
				contactPhone: contactPhone.trim() || null,
				ownerName: ownerName.trim()
			});
			await session.accept(response);
			await goto(authHome(response), { replace: true });
		} catch (err) {
			error = err;
		} finally {
			submitting = false;
		}
	}
</script>

<svelte:head>
	<title>Finish creating your company · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

{#if loading}
	<div class="mb-6 flex size-12 items-center justify-center rounded-xl bg-brand-50 text-brand-600 ring-1 ring-brand-100">
		<Spinner size={22} />
	</div>
	<AuthHeading title="Finishing Google sign-up" description="Reading the verified Google account…" />
{:else if error instanceof ApiError && error.status === 401}
	<div class="mb-6 flex size-12 items-center justify-center rounded-xl bg-warning-50 text-warning-600 ring-1 ring-warning-100">
		<Icon name="clock" size={22} />
	</div>
	<AuthHeading title="That Google session expired" description="Start the Google sign-up again to continue." />
	<Alert tone="warning">
		The pending Google registration is no longer available. This is normal if you waited more than a few minutes.
	</Alert>
	<div class="mt-6 space-y-3">
		<a href="/oauth2/authorization/google?intent=register" data-sveltekit-reload class="btn btn-primary btn-lg w-full">
			Continue with Google
		</a>
		<Button href="/login" variant="secondary" class="w-full">Back to sign in</Button>
	</div>
{:else}
	<AuthHeading
		title="Name your company"
		description="Your Google email is verified. Add the company details to create the workspace."
	/>
	{#if details}
		<Alert tone="success" title={`Signed in with Google as ${details.email}`}>
			No password is needed for this account. You can add one later from the security settings.
		</Alert>
	{/if}

	<form class="mt-5 space-y-4" onsubmit={submit} novalidate>
		<Field label="Company name" error={fieldErrors.companyName} htmlFor="oauth-company">
			<Input id="oauth-company" bind:value={companyName} placeholder="Northline Logistics" disabled={submitting} />
		</Field>
		<Field label="Your name" error={fieldErrors.ownerName} htmlFor="oauth-owner">
			<Input id="oauth-owner" bind:value={ownerName} autocomplete="name" disabled={submitting} />
		</Field>
		<div class="grid gap-4 sm:grid-cols-2">
			<Field label="Company email" hint="Optional" htmlFor="oauth-email">
				<Input id="oauth-email" type="email" bind:value={contactEmail} disabled={submitting} />
			</Field>
			<Field label="Company phone" hint="Optional" htmlFor="oauth-phone">
				<Input id="oauth-phone" type="tel" bind:value={contactPhone} placeholder="+31 20 000 0000" disabled={submitting} />
			</Field>
		</div>
		{#if error}<ErrorState {error} />{/if}
		<Button type="submit" class="w-full" size="lg" loading={submitting} disabled={submitting}>
			Create workspace
		</Button>
	</form>
{/if}
