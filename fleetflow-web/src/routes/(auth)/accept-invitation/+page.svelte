<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { acceptInvitation, declineInvitation } from '#lib/data';
	import { authHome, confirmProblem, passwordProblem } from '#lib/auth';
	import { session } from '#lib/session.svelte';
	import AuthHeading from '#lib/components/auth/AuthHeading.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Input from '#lib/components/ui/Input.svelte';

	let token = $state('');
	let name = $state('');
	let password = $state('');
	let confirm = $state('');
	let show = $state(false);
	let loading = $state(false);
	let error = $state<unknown>(null);
	let fieldErrors = $state<Record<string, string>>({});
	let declined = $state(false);

	onMount(() => {
		token = page.url.searchParams.get('token') ?? '';
	});

	async function submit(event: SubmitEvent) {
		event.preventDefault();
		error = null;
		fieldErrors = {};
		if (!token) return;
		if (!name.trim()) fieldErrors.name = 'Enter your full name.';
		const p = passwordProblem(password);
		if (p) fieldErrors.password = p;
		const c = confirmProblem(password, confirm);
		if (c) fieldErrors.confirm = c;
		if (Object.keys(fieldErrors).length) return;
		loading = true;
		try {
			const response = await acceptInvitation({ token, name: name.trim(), password });
			await session.accept(response);
			await goto(authHome(response), { replace: true });
		} catch (err) {
			error = err;
		} finally {
			loading = false;
		}
	}

	async function decline() {
		if (!token) return;
		error = null;
		try {
			await declineInvitation(token);
			declined = true;
		} catch (err) {
			error = err;
		}
	}
</script>

<svelte:head>
	<title>Join your team on FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

{#if declined}
	<AuthHeading title="Invitation declined" description="No account was created and the invitation is closed." />
	<Alert tone="neutral">
		If this was a mistake, ask a workspace owner or admin to send a new invitation.
	</Alert>
	<div class="mt-6">
		<Button href="/" class="w-full">Back to the website</Button>
	</div>
{:else}
	<AuthHeading
		title="Join your team"
		description="You have been invited to a FleetFlow workspace. Create your account to accept."
	/>

	{#if !token}
		<Alert tone="warning" title="This invitation link is incomplete">
			Open the link from your invitation again, or ask an admin to resend it.
		</Alert>
		<div class="mt-5"><Button href="/login" class="w-full">Go to sign in</Button></div>
	{:else}
		<form class="space-y-4" onsubmit={submit} novalidate>
			<Field label="Full name" error={fieldErrors.name} htmlFor="invite-name">
				<Input id="invite-name" autocomplete="name" bind:value={name} disabled={loading} placeholder="Alex Meijer" />
			</Field>
			<Field label="Password" hint="At least 10 characters" error={fieldErrors.password} htmlFor="invite-password">
				<Input
					id="invite-password"
					type={show ? 'text' : 'password'}
					autocomplete="new-password"
					bind:value={password}
					disabled={loading}
				/>
			</Field>
			<Field label="Confirm password" error={fieldErrors.confirm} htmlFor="invite-confirm">
				<Input
					id="invite-confirm"
					type={show ? 'text' : 'password'}
					autocomplete="new-password"
					bind:value={confirm}
					disabled={loading}
				/>
			</Field>
			<Button type="button" variant="ghost" size="sm" class="px-0" onclick={() => (show = !show)}>
				<Icon name={show ? 'eyeOff' : 'eye'} size={14} />
				{show ? 'Hide passwords' : 'Show passwords'}
			</Button>
			{#if error}<ErrorState {error} />{/if}
			<Button type="submit" class="w-full" size="lg" loading={loading} disabled={loading}>
				Accept invitation
			</Button>
		</form>
		<div class="mt-4 text-center">
			<button type="button" class="text-[12.5px] font-medium text-navy-500 hover:text-danger-700" onclick={decline}>
				Decline this invitation
			</button>
		</div>
		<p class="mt-6 text-center text-[12.5px] text-navy-500">
			Already have an account?
			<a href="/login" class="font-medium text-brand-700 hover:underline">Sign in</a>
		</p>
	{/if}
{/if}
