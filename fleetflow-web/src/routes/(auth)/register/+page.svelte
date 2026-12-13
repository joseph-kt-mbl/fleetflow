<script lang="ts">
	import { goto } from '$app/navigation';
	import { onDestroy } from 'svelte';
	import { api } from '#lib/api';
	import { authHome, confirmProblem, passwordProblem, validEmail } from '#lib/auth';
	import type { LoginResponse } from '#lib/contract';
	import { session } from '#lib/session.svelte';
	import AuthHeading from '#lib/components/auth/AuthHeading.svelte';
	import GoogleButton from '#lib/components/auth/GoogleButton.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Input from '#lib/components/ui/Input.svelte';

	type Pending = { status: string; message: string; tenantId: string; email: string };

	let companyName = $state('');
	let contactEmail = $state('');
	let contactPhone = $state('');
	let ownerName = $state('');
	let ownerEmail = $state('');
	let password = $state('');
	let confirm = $state('');
	let show = $state(false);
	let acceptTerms = $state(false);
	let loading = $state(false);
	let error = $state<unknown>(null);
	let pending = $state<Pending | null>(null);
	let fieldErrors = $state<Record<string, string>>({});
	let info = $state('');

	let cooldown = $state(0);
	let timer: ReturnType<typeof setInterval> | null = null;
	function startCooldown(seconds = 60) {
		cooldown = seconds;
		if (timer) clearInterval(timer);
		timer = setInterval(() => {
			cooldown = Math.max(0, cooldown - 1);
			if (cooldown === 0 && timer) {
				clearInterval(timer);
				timer = null;
			}
		}, 1000);
	}
	onDestroy(() => {
		if (timer) clearInterval(timer);
	});

	function validate() {
		const errors: Record<string, string> = {};
		if (!companyName.trim()) errors.companyName = 'Enter the company name.';
		if (contactEmail && !validEmail(contactEmail)) errors.contactEmail = 'Enter a valid email or leave it empty.';
		if (!ownerName.trim()) errors.ownerName = 'Enter the owner name.';
		if (!validEmail(ownerEmail)) errors.ownerEmail = 'Enter a valid owner email.';
		const p = passwordProblem(password);
		if (p) errors.password = p;
		const c = confirmProblem(password, confirm);
		if (c) errors.confirm = c;
		if (!acceptTerms) errors.terms = 'Please confirm you can create this workspace.';
		fieldErrors = errors;
		return Object.keys(errors).length === 0;
	}

	async function submit(event: SubmitEvent) {
		event.preventDefault();
		error = null;
		info = '';
		if (!validate()) return;
		loading = true;
		try {
			const result = await api.post<LoginResponse | Pending>('/auth/register-company', {
				companyName: companyName.trim(),
				contactEmail: contactEmail.trim() || null,
				contactPhone: contactPhone.trim() || null,
				ownerName: ownerName.trim(),
				ownerEmail: ownerEmail.trim(),
				password
			});
			if ('accessToken' in result) {
				await session.accept(result);
				await goto(authHome(result));
			} else {
				pending = result;
			}
		} catch (err) {
			error = err;
		} finally {
			loading = false;
		}
	}

	async function resend() {
		if (!pending || cooldown > 0) return;
		info = '';
		try {
			await api.post('/auth/resend-verification', { email: pending.email });
			info = 'A new verification email is on its way.';
			startCooldown();
		} catch (err) {
			error = err;
		}
	}
</script>

<svelte:head>
	<title>Create a company · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

{#if pending}
	<div class="mb-6 flex size-12 items-center justify-center rounded-xl bg-brand-50 text-brand-600 ring-1 ring-brand-100">
		<Icon name="mail" size={22} />
	</div>
	<AuthHeading
		title="Check your email"
		description="Your workspace is ready, but it stays unverified until the owner opens the verification link."
	/>
	<Alert tone="brand" title={`Verification sent to ${pending.email}`}>
		Open the link in that email to activate <span class="font-semibold">{companyName}</span>. If it does not
		arrive, check spam and resend below.
	</Alert>
	{#if info}<div class="mt-4"><Alert tone="success">{info}</Alert></div>{/if}
	{#if error}<div class="mt-4"><ErrorState {error} /></div>{/if}
	<div class="mt-6 space-y-3">
		<Button class="w-full" onclick={resend} disabled={cooldown > 0}>
			{cooldown > 0 ? `Resend in ${cooldown}s` : 'Resend verification email'}
		</Button>
		<Button href="/login" variant="secondary" class="w-full">Back to sign in</Button>
	</div>
{:else}
	<AuthHeading
		title="Create your workspace"
		description="Start with your real company. FleetFlow does not inject demo shipments or fake vehicles."
	/>

	<GoogleButton intent="register" />

	<div class="my-5 flex items-center gap-3">
		<span class="h-px flex-1 bg-navy-200"></span>
		<span class="text-[11px] font-medium tracking-wide text-navy-400 uppercase">or with email</span>
		<span class="h-px flex-1 bg-navy-200"></span>
	</div>

	<form class="space-y-4" onsubmit={submit} novalidate>
		<div class="grid gap-4 sm:grid-cols-2">
			<Field label="Company name" error={fieldErrors.companyName} htmlFor="company-name" class="sm:col-span-2">
				<Input id="company-name" bind:value={companyName} placeholder="Northline Logistics" disabled={loading} />
			</Field>
			<Field label="Company email" hint="Optional" error={fieldErrors.contactEmail} htmlFor="company-email">
				<Input id="company-email" type="email" autocomplete="email" bind:value={contactEmail} placeholder="ops@northline.com" disabled={loading} />
			</Field>
			<Field label="Company phone" hint="Optional" htmlFor="company-phone">
				<Input id="company-phone" type="tel" autocomplete="tel" bind:value={contactPhone} placeholder="+31 20 000 0000" disabled={loading} />
			</Field>
		</div>

		<div class="divider"></div>

		<Field label="Your name" error={fieldErrors.ownerName} htmlFor="owner-name">
			<Input id="owner-name" autocomplete="name" bind:value={ownerName} placeholder="Sam de Vries" disabled={loading} />
		</Field>
		<Field label="Your email" hint="You will own this workspace" error={fieldErrors.ownerEmail} htmlFor="owner-email">
			<Input id="owner-email" type="email" autocomplete="email" bind:value={ownerEmail} placeholder="sam@northline.com" disabled={loading} />
		</Field>
		<div class="grid gap-4 sm:grid-cols-2">
			<Field label="Password" hint="At least 10 characters" error={fieldErrors.password} htmlFor="register-password">
				<Input
					id="register-password"
					type={show ? 'text' : 'password'}
					autocomplete="new-password"
					bind:value={password}
					disabled={loading}
				/>
			</Field>
			<Field label="Confirm password" error={fieldErrors.confirm} htmlFor="register-confirm">
				<Input
					id="register-confirm"
					type={show ? 'text' : 'password'}
					autocomplete="new-password"
					bind:value={confirm}
					disabled={loading}
				/>
			</Field>
		</div>
		<label class="flex items-start gap-2 text-[12px] leading-relaxed text-navy-500">
			<input type="checkbox" bind:checked={acceptTerms} class="mt-0.5 size-4 rounded border-navy-300 text-brand-600" />
			<span>
				I understand this creates a real company workspace and I am responsible for the data entered.
				{#if fieldErrors.terms}<span class="block font-medium text-danger-600">{fieldErrors.terms}</span>{/if}
			</span>
		</label>
		<Button type="button" variant="ghost" size="sm" class="px-0" onclick={() => (show = !show)}>
			<Icon name={show ? 'eyeOff' : 'eye'} size={14} />
			{show ? 'Hide passwords' : 'Show passwords'}
		</Button>

		{#if error}<ErrorState {error} />{/if}

		<Button type="submit" class="w-full" size="lg" loading={loading} disabled={loading}>
			Create workspace
		</Button>
	</form>

	<p class="mt-6 text-center text-[12.5px] text-navy-500">
		Already have a workspace?
		<a href="/login" class="font-medium text-brand-700 hover:underline">Sign in</a>
	</p>
{/if}
