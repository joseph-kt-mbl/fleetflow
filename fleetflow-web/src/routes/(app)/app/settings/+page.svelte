<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { goto } from '$app/navigation';
	import { toast } from 'svelte-sonner';
	import { getTenant, updateTenant } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		ROLE_DESCRIPTION,
		ROLE_LABEL,
		TENANT_STATUS_LABEL,
		TENANT_STATUS_TONE,
		can
	} from '#lib/contract';
	import { formatDate } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';

	const queryClient = useQueryClient();

	const canRead = $derived(can(session.role, 'tenant:update') || can(session.role, 'membership:manage'));
	const canUpdate = $derived(can(session.role, 'tenant:update'));

	const tenant = createQuery(() => ({
		queryKey: qk.tenant,
		queryFn: getTenant,
		enabled: canRead
	}));

	let name = $state('');
	let contactEmail = $state('');
	let contactPhone = $state('');
	let loaded = $state(false);
	let fieldErrors = $state<Record<string, string>>({});
	let serverError = $state<unknown>(null);

	$effect(() => {
		if (tenant.data && !loaded) {
			name = tenant.data.name;
			contactEmail = tenant.data.contactEmail ?? '';
			contactPhone = tenant.data.contactPhone ?? '';
			loaded = true;
		}
	});

	const save = createMutation(() => ({
		mutationFn: () =>
			updateTenant({
				name: name.trim(),
				contactEmail: contactEmail.trim() || null,
				contactPhone: contactPhone.trim() || null
			}),
		onSuccess: () => {
			toast.success('Workspace updated');
			loaded = false;
			queryClient.invalidateQueries({ queryKey: qk.tenant });
			queryClient.invalidateQueries({ queryKey: ['tenant'] });
		},
		onError: (err) => (serverError = err)
	}));

	function runSave() {
		serverError = null;
		const next: Record<string, string> = {};
		if (!name.trim()) next.name = 'Enter the workspace name.';
		if (contactEmail.trim() && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(contactEmail.trim())) {
			next.contactEmail = 'Enter a valid email address.';
		}
		fieldErrors = next;
		if (Object.keys(next).length) return;
		save.mutate();
	}

	let signOutAllOpen = $state(false);
	let signingOutAll = $state(false);

	async function signOutEverywhere() {
		signingOutAll = true;
		try {
			await session.signOutEverywhere();
			await goto('/login?signed-out=1', { replace: true });
		} finally {
			signingOutAll = false;
		}
	}
</script>

<svelte:head>
	<title>Settings · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Settings"
	eyebrow="Workspace"
	description="Company details, your account, and the sessions that can reach this workspace."
>
	{#if session.workspaces.length > 1}
		<Button href="/select-workspace" variant="secondary" size="sm">
			<Icon name="layers" size={14} /> Switch workspace
		</Button>
	{/if}
</PageHeader>

<div class="grid gap-5 lg:grid-cols-3">
	<div class="space-y-5 lg:col-span-2">
		<Card title="Company details" description="Shown on records and used for workspace correspondence">
			{#if !canRead}
				<Alert tone="neutral" icon="lock">
					Your role cannot read company settings. Ask a company admin if something needs to change.
				</Alert>
			{:else if tenant.isPending}
				<Skeleton rows={4} />
			{:else if tenant.isError}
				<ErrorState error={tenant.error} retry={() => tenant.refetch()} />
			{:else if tenant.data}
				{@const t = tenant.data}
				<div class="mb-4 flex flex-wrap items-center gap-2">
					<Badge tone={TENANT_STATUS_TONE[t.status]} label={TENANT_STATUS_LABEL[t.status]} />
					<span class="text-[11.5px] text-navy-400">Workspace since {formatDate(t.createdAt)}</span>
				</div>
				{#if canUpdate}
					<div class="space-y-4">
						<Field label="Company name" required error={fieldErrors.name} htmlFor="tenant-name">
							<Input id="tenant-name" bind:value={name} disabled={save.isPending} />
						</Field>
						<div class="grid gap-4 sm:grid-cols-2">
							<Field label="Contact email" hint="Optional" error={fieldErrors.contactEmail} htmlFor="tenant-email">
								<Input id="tenant-email" type="email" bind:value={contactEmail} disabled={save.isPending} placeholder="ops@company.com" />
							</Field>
							<Field label="Contact phone" hint="Optional" htmlFor="tenant-phone">
								<Input id="tenant-phone" type="tel" bind:value={contactPhone} disabled={save.isPending} />
							</Field>
						</div>
						{#if serverError}<ErrorState error={serverError} />{/if}
						<div class="flex items-center gap-2 border-t border-navy-100 pt-4">
							<Button onclick={runSave} loading={save.isPending} disabled={save.isPending}>
								<Icon name="check" size={14} /> Save changes
							</Button>
							<Button
								variant="ghost"
								disabled={save.isPending}
								onclick={() => {
									loaded = false;
									serverError = null;
									fieldErrors = {};
								}}
							>
								Reset
							</Button>
						</div>
					</div>
				{:else}
					<dl class="grid gap-4 text-[12.5px] sm:grid-cols-2">
						<div>
							<dt class="text-navy-500">Company name</dt>
							<dd class="mt-0.5 font-medium text-navy-900">{t.name}</dd>
						</div>
						<div>
							<dt class="text-navy-500">Contact email</dt>
							<dd class="mt-0.5 font-medium text-navy-900">{t.contactEmail ?? '—'}</dd>
						</div>
						<div>
							<dt class="text-navy-500">Contact phone</dt>
							<dd class="mt-0.5 font-medium text-navy-900">{t.contactPhone ?? '—'}</dd>
						</div>
						<div>
							<dt class="text-navy-500">Workspace id</dt>
							<dd class="mono mt-0.5 text-[11px] text-navy-400">{t.id}</dd>
						</div>
					</dl>
					<p class="mt-4 text-[11.5px] text-navy-400">Your role can read these details but not change them.</p>
				{/if}
			{/if}
		</Card>

		<Card title="Sessions" description="Revoke every active session, including this one">
			<div class="flex flex-wrap items-center justify-between gap-4">
				<div>
					<p class="text-[13px] font-medium text-navy-900">Sign out of all devices</p>
					<p class="mt-0.5 max-w-md text-[11.5px] leading-relaxed text-navy-500">
						Use this if a device was lost or you shared your password. Every refresh token for your account is
						revoked; you will need to sign in again.
					</p>
				</div>
				<Button variant="danger-soft" size="sm" onclick={() => (signOutAllOpen = true)}>
					<Icon name="logout" size={14} /> Sign out everywhere
				</Button>
			</div>
		</Card>
	</div>

	<div class="space-y-5">
		<Card title="Your account">
			<dl class="space-y-3 text-[12.5px]">
				<div class="flex items-center justify-between gap-3">
					<dt class="text-navy-500">Name</dt>
					<dd class="truncate font-medium text-navy-900">{session.me?.name || '—'}</dd>
				</div>
				<div class="flex items-center justify-between gap-3">
					<dt class="text-navy-500">Email</dt>
					<dd class="truncate font-medium text-navy-900">{session.email || '—'}</dd>
				</div>
				<div class="flex items-center justify-between gap-3">
					<dt class="text-navy-500">Role</dt>
					<dd>{#if session.role}<Badge tone="brand" label={ROLE_LABEL[session.role]} dot={false} />{/if}</dd>
				</div>
			</dl>
			{#if session.role}
				<p class="mt-3 border-t border-navy-100 pt-3 text-[11.5px] leading-relaxed text-navy-500">
					{ROLE_DESCRIPTION[session.role]}
				</p>
			{/if}
			{#if can(session.role, 'membership:manage')}
				<Button href="/app/team" variant="secondary" size="sm" class="mt-4 w-full">
					<Icon name="users" size={14} /> Manage team
				</Button>
			{/if}
		</Card>

		<Card title="Workspace access">
			<div class="space-y-3">
				{#each session.workspaces as workspace (workspace.tenantId)}
					<div class="flex items-center justify-between gap-3 rounded-lg border px-3 py-2.5 {workspace.tenantId === session.tenantId ? 'border-brand-200 bg-brand-50' : 'border-navy-200'}">
						<div class="min-w-0">
							<p class="truncate text-[12.5px] font-medium text-navy-900">{workspace.tenantName}</p>
							<p class="text-[11px] text-navy-400">{ROLE_LABEL[workspace.role]}</p>
						</div>
						{#if workspace.tenantId === session.tenantId}
							<Badge tone="brand" label="Current" dot={false} />
						{:else}
							<Button
								variant="ghost"
								size="sm"
								onclick={async () => {
									await session.selectWorkspace(workspace.tenantId);
									await goto('/app/dashboard');
								}}
							>
								Switch
							</Button>
						{/if}
					</div>
				{/each}
				{#if session.workspaces.length === 0}
					<p class="text-[12px] text-navy-500">No workspace memberships were returned for this session.</p>
				{/if}
			</div>
		</Card>

		<Alert tone="neutral" icon="info">
			Account name and password changes are handled by email verification and password reset flows. Use the sign-in
			page if you need to reset your password.
		</Alert>
	</div>
</div>

<Modal bind:open={signOutAllOpen} title="Sign out everywhere?" size="sm">
	<Alert tone="warning">
		Every session for your account is revoked immediately. This browser is signed out too.
	</Alert>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (signOutAllOpen = false)}>Cancel</Button>
		<Button variant="danger" loading={signingOutAll} disabled={signingOutAll} onclick={signOutEverywhere}>
			Sign out everywhere
		</Button>
	{/snippet}
</Modal>
