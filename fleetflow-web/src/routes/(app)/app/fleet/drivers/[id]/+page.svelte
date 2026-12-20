<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { page } from '$app/state';
	import { toast } from 'svelte-sonner';
	import { getDriver, getDriverAssignments, updateDriver } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		ASSIGNMENT_STATUS_LABEL,
		ASSIGNMENT_STATUS_TONE,
		DRIVER_STATUS_LABEL,
		DRIVER_STATUS_TONE,
		can,
		type DriverStatus
	} from '#lib/contract';
	import { daysUntil, formatDate, formatDateOnly, formatDateTime } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Avatar from '#lib/components/ui/Avatar.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import FleetTabs from '#lib/components/app/FleetTabs.svelte';

	const id = $derived(page.params.id ?? '');
	let selectedStatus = $state<DriverStatus | ''>('');
	let pageIndex = $state(0);
	const pageSize = 20;
	const queryClient = useQueryClient();

	const driver = createQuery(() => ({
		queryKey: qk.driver(id),
		queryFn: () => getDriver(id),
		enabled: Boolean(id)
	}));

	const history = createQuery(() => ({
		queryKey: qk.driverHistory(id, pageIndex),
		queryFn: () => getDriverAssignments(id, { page: pageIndex, size: pageSize }),
		enabled: Boolean(id) && can(session.role, 'dispatch:read')
	}));

	const canEdit = $derived(can(session.role, 'driver:update'));
	const expiryDays = $derived(driver.data ? daysUntil(driver.data.licenseExpiry) : null);
	const currentStatus = $derived(selectedStatus || driver.data?.status || 'ACTIVE');

	const saveStatus = createMutation(() => ({
		mutationFn: () => updateDriver(id, { status: currentStatus as DriverStatus }),
		onSuccess: (updated) => {
			toast.success(`Driver is now ${DRIVER_STATUS_LABEL[updated.status].toLowerCase()}`);
			queryClient.invalidateQueries({ queryKey: ['driver', id] });
			queryClient.invalidateQueries({ queryKey: ['drivers'] });
			queryClient.invalidateQueries({ queryKey: ['analytics'] });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not update the driver')
	}));
</script>

<svelte:head>
	<title>{driver.data ? `${driver.data.firstName} ${driver.data.lastName}` : 'Driver'} · FleetFlow</title>
</svelte:head>

{#if driver.isPending}
	<Skeleton rows={8} />
{:else if driver.isError}
	<PageHeader title="Driver" back={{ href: '/app/fleet/drivers', label: 'Fleet' }} />
	<ErrorState error={driver.error} retry={() => driver.refetch()} />
{:else if driver.data}
	{@const d = driver.data}
	<PageHeader
		title={`${d.firstName} ${d.lastName}`}
		eyebrow="Driver"
		description={d.email ?? d.phone ?? 'No contact details on file'}
		back={{ href: '/app/fleet/drivers', label: 'Fleet' }}
	>
		<Badge tone={DRIVER_STATUS_TONE[d.status]} label={DRIVER_STATUS_LABEL[d.status]} />
		<Button variant="secondary" size="sm" onclick={() => { driver.refetch(); history.refetch(); }} loading={driver.isFetching}>
			<Icon name="refresh" size={14} /> Refresh
		</Button>
	</PageHeader>

	<FleetTabs />

	{#if d.provisionalLicense}
		<div class="mb-4">
			<Alert tone="warning" title="This is a placeholder licence">
				The licence number was generated automatically when the driver login was created. Replace it with the real
				licence from Fleet → Drivers → Edit before relying on it.
			</Alert>
		</div>
	{:else if expiryDays != null && expiryDays < 0}
		<div class="mb-4">
			<Alert tone="danger" title="The licence has expired">
				Dispatch will not offer this driver until a valid expiry date is recorded.
			</Alert>
		</div>
	{:else if expiryDays != null && expiryDays <= 30}
		<div class="mb-4">
			<Alert tone="warning" title="Licence expires soon">
				{expiryDays === 0 ? 'The licence expires today.' : `The licence expires in ${expiryDays} day${expiryDays === 1 ? '' : 's'}.`}
			</Alert>
		</div>
	{/if}

	<div class="grid gap-5 lg:grid-cols-3">
		<div class="space-y-5 lg:col-span-2">
			<Card>
				<div class="flex items-center gap-4">
					<Avatar name={`${d.firstName} ${d.lastName}`} size="lg" />
					<div>
						<p class="text-base font-semibold text-navy-900">{d.firstName} {d.lastName}</p>
						<p class="text-[12.5px] text-navy-500">{DRIVER_STATUS_LABEL[d.status]} · joined {formatDate(d.createdAt)}</p>
					</div>
				</div>
				<dl class="mt-5 grid gap-4 border-t border-navy-100 pt-4 text-[12.5px] sm:grid-cols-2">
					<div>
						<dt class="text-navy-500">Email</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{d.email ?? '—'}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Phone</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{d.phone ?? '—'}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Licence number</dt>
						<dd class="mono mt-0.5 flex items-center gap-1.5 font-medium text-navy-900">
							{d.licenseNumber}
							{#if d.provisionalLicense}<Badge tone="warning" label="Placeholder" />{/if}
						</dd>
					</div>
					<div>
						<dt class="text-navy-500">Licence expiry</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{formatDateOnly(d.licenseExpiry)}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Linked user account</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{d.userId ? 'Linked' : 'Not linked'}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Driver id</dt>
						<dd class="mono mt-0.5 text-[11px] text-navy-400">{d.id}</dd>
					</div>
				</dl>
			</Card>

			<Card title="Assignment history" description="Recent work assigned to this driver" padded={false}>
				{#if !can(session.role, 'dispatch:read')}
					<div class="p-5"><p class="text-[13px] text-navy-500">Your role cannot read dispatch history.</p></div>
				{:else if history.isPending}
					<div class="p-5"><Skeleton rows={4} /></div>
				{:else if history.isError}
					<div class="p-5"><ErrorState error={history.error} retry={() => history.refetch()} /></div>
				{:else if (history.data?.content.length ?? 0) === 0}
					<EmptyState compact icon="route" title="No assignments yet" description="This driver has not been dispatched." />
				{:else}
					<div class="table-wrap">
						<table class="table">
							<thead>
								<tr>
									<th>Shipment</th>
									<th>Window</th>
									<th>Status</th>
									<th>Assigned</th>
								</tr>
							</thead>
							<tbody>
								{#each history.data?.content ?? [] as item (item.id)}
									<tr>
										<td class="mono text-[12px]">{item.shipmentReference}</td>
										<td class="whitespace-nowrap text-[12.5px] text-navy-600">
											{formatDateTime(item.plannedStart)} → {formatDateTime(item.plannedEnd)}
										</td>
										<td><Badge tone={ASSIGNMENT_STATUS_TONE[item.status]} label={ASSIGNMENT_STATUS_LABEL[item.status]} /></td>
										<td class="whitespace-nowrap text-[12px] text-navy-500">{formatDate(item.assignedAt)}</td>
									</tr>
								{/each}
							</tbody>
						</table>
					</div>
					{#if history.data && history.data.totalPages > 1}
						<div class="flex items-center justify-between border-t border-navy-200 px-4 py-3 text-[12px] text-navy-500">
							<span>Page {history.data.page + 1} of {history.data.totalPages}</span>
							<div class="flex gap-2">
								<Button variant="secondary" size="sm" disabled={pageIndex === 0} onclick={() => (pageIndex -= 1)}>
									<Icon name="chevronLeft" size={13} /> Previous
								</Button>
								<Button variant="secondary" size="sm" disabled={pageIndex + 1 >= history.data.totalPages} onclick={() => (pageIndex += 1)}>
									Next <Icon name="chevronRight" size={13} />
								</Button>
							</div>
						</div>
					{/if}
				{/if}
			</Card>
		</div>

		<div class="space-y-5">
			<Card title="Availability" description="Dispatch only offers ACTIVE drivers">
				{#if !canEdit}
					<p class="text-[12.5px] text-navy-500">Your role can read drivers but not change their status.</p>
				{:else}
					<div class="space-y-3">
						<Select
							bind:value={selectedStatus}
							options={Object.entries(DRIVER_STATUS_LABEL).map(([value, label]) => ({ value, label }))}
							placeholder={`Currently ${DRIVER_STATUS_LABEL[d.status].toLowerCase()}`}
							disabled={saveStatus.isPending}
						/>
						<Button
							class="w-full"
							loading={saveStatus.isPending}
							disabled={saveStatus.isPending || !selectedStatus || selectedStatus === d.status}
							onclick={() => saveStatus.mutate()}
						>
							<Icon name="check" size={14} /> Update status
						</Button>
						<p class="text-[11.5px] leading-relaxed text-navy-400">
							Inactivating a driver does not cancel planned assignments automatically. Reassign them from the dispatch
							queue.
						</p>
					</div>
				{/if}
			</Card>

			<Card title="At a glance">
				<div class="space-y-3 text-[12.5px]">
					<div class="flex items-center justify-between">
						<span class="text-navy-500">Status</span>
						<Badge tone={DRIVER_STATUS_TONE[d.status]} label={DRIVER_STATUS_LABEL[d.status]} />
					</div>
					<div class="flex items-center justify-between">
						<span class="text-navy-500">Total assignments</span>
						<span class="font-semibold text-navy-900">{history.data?.totalElements ?? '—'}</span>
					</div>
					<div class="flex items-center justify-between">
						<span class="text-navy-500">Licence</span>
						<span class={expiryDays != null && expiryDays < 0 ? 'font-semibold text-danger-600' : 'font-semibold text-navy-900'}>
							{expiryDays != null && expiryDays < 0 ? 'Expired' : `${expiryDays ?? '—'}d left`}
						</span>
					</div>
				</div>
				<Button href="/app/dispatch" variant="secondary" size="sm" class="mt-4 w-full">
					<Icon name="route" size={14} /> Open dispatch
				</Button>
			</Card>
		</div>
	</div>
{/if}
