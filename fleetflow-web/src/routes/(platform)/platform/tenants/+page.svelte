<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { toast } from 'svelte-sonner';
	import {
		getPlatformTenants,
		reactivateTenant,
		suspendTenant
	} from '#lib/data';
	import { qk } from '#lib/queries';
	import { formatDate } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import StatusPill from '#lib/components/ui/StatusPill.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Pagination from '#lib/components/ui/Pagination.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';

	let page = $state(0);
	const size = 20;

	const queryClient = useQueryClient();

	const tenants = createQuery(() => ({
		queryKey: qk.tenants(page),
		queryFn: () => getPlatformTenants({ page, size })
	}));

	const suspend = createMutation(() => ({
		mutationFn: suspendTenant,
		onSuccess: () => {
			toast.success('Tenant suspended');
			queryClient.invalidateQueries({ queryKey: ['platform', 'tenants'] });
			confirmOpen = false;
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not suspend tenant')
	}));

	const reactivate = createMutation(() => ({
		mutationFn: reactivateTenant,
		onSuccess: () => {
			toast.success('Tenant reactivated');
			queryClient.invalidateQueries({ queryKey: ['platform', 'tenants'] });
			confirmOpen = false;
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not reactivate tenant')
	}));

	let confirmTarget = $state<import('#lib/contract').PlatformTenant | null>(null);
	let confirmOpen = $state(false);
	const isSuspending = $derived(confirmTarget?.status === 'ACTIVE' || confirmTarget?.status === 'UNVERIFIED');

	$effect(() => {
		if (!confirmOpen) confirmTarget = null;
	});

	function ask(tenant: import('#lib/contract').PlatformTenant) {
		confirmTarget = tenant;
		confirmOpen = true;
	}
	const activeCount = $derived(tenants.data?.content.filter((t) => t.status === 'ACTIVE').length ?? 0);
	const suspendedCount = $derived(tenants.data?.content.filter((t) => t.status === 'SUSPENDED').length ?? 0);
</script>

<svelte:head>
	<title>Tenants · FleetFlow platform</title>
</svelte:head>

<PageHeader
	title="Tenants"
	eyebrow="Platform administration"
	description="Operational metadata only. Platform tokens carry no tenant claim and cannot reach tenant business data."
>
	<div class="flex flex-wrap items-center gap-2">
		<Badge tone="success" label={`${activeCount} active on this page`} />
		<Badge tone="danger" label={`${suspendedCount} suspended on this page`} />
		<Button variant="secondary" size="sm" onclick={() => tenants.refetch()} loading={tenants.isFetching}>
			<Icon name="refresh" size={14} /> Refresh
		</Button>
	</div>
</PageHeader>

<div class="mb-5">
	<Alert tone="neutral" icon="shield">
		This console can suspend or reactivate a workspace. It never exposes tenants' customers, shipments, invoices
		or people. Suspension takes effect on the workspace's very next request.
	</Alert>
</div>

<Card padded={false}>
	{#if tenants.isPending}
		<div class="p-6"><Skeleton rows={6} /></div>
	{:else if tenants.isError}
		<div class="p-5"><ErrorState error={tenants.error} retry={() => tenants.refetch()} /></div>
	{:else if tenants.data && tenants.data.content.length > 0}
		<div class="table-wrap">
			<table class="table">
				<thead>
					<tr>
						<th>Workspace</th>
						<th>Status</th>
						<th>Tenant id</th>
						<th>Created</th>
						<th class="text-right">Action</th>
					</tr>
				</thead>
				<tbody>
					{#each tenants.data.content as tenant (tenant.id)}
						<tr>
							<td>
								<div class="flex items-center gap-2.5">
									<span class="flex size-8 shrink-0 items-center justify-center rounded-lg bg-navy-900 text-[11px] font-semibold text-white">
										{tenant.name.slice(0, 2).toUpperCase()}
									</span>
									<span class="font-semibold text-navy-900">{tenant.name}</span>
								</div>
							</td>
							<td><StatusPill kind="tenant" value={tenant.status} /></td>
							<td class="mono text-[11.5px] text-navy-400">{tenant.id.slice(0, 8)}…</td>
							<td class="text-[12.5px] text-navy-500">{formatDate(tenant.createdAt)}</td>
							<td class="text-right">
								<Button
									variant={tenant.status === 'SUSPENDED' ? 'secondary' : 'danger-soft'}
									size="sm"
									onclick={() => ask(tenant)}
								>
									<Icon name={tenant.status === 'SUSPENDED' ? 'refresh' : 'ban'} size={14} />
									{tenant.status === 'SUSPENDED' ? 'Reactivate' : 'Suspend'}
								</Button>
							</td>
						</tr>
					{/each}
				</tbody>
			</table>
		</div>
		<Pagination
			page={tenants.data.page}
			totalPages={tenants.data.totalPages}
			totalElements={tenants.data.totalElements}
			{size}
			onchange={(p) => (page = p)}
		/>
	{:else}
		<EmptyState
			icon="building"
			title="No tenants yet"
			description="Companies appear here after they create a workspace through the public registration flow."
		/>
	{/if}
</Card>

<Modal
	bind:open={confirmOpen}
	title={isSuspending ? 'Suspend this workspace?' : 'Reactivate this workspace?'}
	description={confirmTarget?.name}
	size="sm"
>
	{#if confirmTarget}
		{#if isSuspending}
			<Alert tone="warning" title="Access stops immediately">
				Every member of <span class="font-semibold">{confirmTarget.name}</span> will be blocked on their next
				request. Data is retained and access returns when you reactivate.
			</Alert>
		{:else}
			<Alert tone="success" title="Access resumes immediately">
				Members of <span class="font-semibold">{confirmTarget.name}</span> can use their workspace again as
				soon as the tenant is active.
			</Alert>
		{/if}
	{/if}
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (confirmOpen = false)}>Cancel</Button>
		<Button
			variant={isSuspending ? 'danger' : 'primary'}
			loading={suspend.isPending || reactivate.isPending}
			disabled={suspend.isPending || reactivate.isPending}
			onclick={() => {
				if (!confirmTarget) return;
				if (isSuspending) suspend.mutate(confirmTarget.id);
				else reactivate.mutate(confirmTarget.id);
			}}
		>
			{isSuspending ? 'Suspend workspace' : 'Reactivate workspace'}
		</Button>
	{/snippet}
</Modal>
