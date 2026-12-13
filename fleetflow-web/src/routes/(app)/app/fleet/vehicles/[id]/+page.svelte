<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { page } from '$app/state';
	import { toast } from 'svelte-sonner';
	import { getVehicle, getVehicleAssignments, updateVehicle } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		ASSIGNMENT_STATUS_LABEL,
		ASSIGNMENT_STATUS_TONE,
		VEHICLE_STATUS_LABEL,
		VEHICLE_STATUS_TONE,
		VEHICLE_TYPE_LABEL,
		can,
		type VehicleStatus
	} from '#lib/contract';
	import { formatDate, formatDateTime } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import FleetTabs from '#lib/components/app/FleetTabs.svelte';

	const id = $derived(page.params.id ?? '');
	let selectedStatus = $state<VehicleStatus | ''>('');
	let pageIndex = $state(0);
	const pageSize = 20;
	const queryClient = useQueryClient();

	const vehicle = createQuery(() => ({
		queryKey: qk.vehicle(id),
		queryFn: () => getVehicle(id),
		enabled: Boolean(id)
	}));

	const history = createQuery(() => ({
		queryKey: qk.vehicleHistory(id, pageIndex),
		queryFn: () => getVehicleAssignments(id, { page: pageIndex, size: pageSize }),
		enabled: Boolean(id) && can(session.role, 'dispatch:read')
	}));

	const canEdit = $derived(can(session.role, 'vehicle:update'));
	const currentStatus = $derived(selectedStatus || vehicle.data?.status || 'AVAILABLE');

	const saveStatus = createMutation(() => ({
		mutationFn: () => updateVehicle(id, { status: currentStatus as VehicleStatus }),
		onSuccess: (updated) => {
			toast.success(`Vehicle is now ${VEHICLE_STATUS_LABEL[updated.status].toLowerCase()}`);
			queryClient.invalidateQueries({ queryKey: ['vehicle', id] });
			queryClient.invalidateQueries({ queryKey: ['vehicles'] });
			queryClient.invalidateQueries({ queryKey: ['analytics'] });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not update the vehicle')
	}));
</script>

<svelte:head>
	<title>{vehicle.data?.registrationNumber ?? 'Vehicle'} · FleetFlow</title>
</svelte:head>

{#if vehicle.isPending}
	<Skeleton rows={8} />
{:else if vehicle.isError}
	<PageHeader title="Vehicle" back={{ href: '/app/fleet/vehicles', label: 'Fleet' }} />
	<ErrorState error={vehicle.error} retry={() => vehicle.refetch()} />
{:else if vehicle.data}
	{@const v = vehicle.data}
	<PageHeader
		title={v.registrationNumber}
		eyebrow="Vehicle"
		description={`${v.make} ${v.model} · ${VEHICLE_TYPE_LABEL[v.type]}`}
		back={{ href: '/app/fleet/vehicles', label: 'Fleet' }}
	>
		<Badge tone={VEHICLE_STATUS_TONE[v.status]} label={VEHICLE_STATUS_LABEL[v.status]} />
		<Button variant="secondary" size="sm" onclick={() => { vehicle.refetch(); history.refetch(); }} loading={vehicle.isFetching}>
			<Icon name="refresh" size={14} /> Refresh
		</Button>
	</PageHeader>

	<FleetTabs />

	<div class="grid gap-5 lg:grid-cols-3">
		<div class="space-y-5 lg:col-span-2">
			<Card title="Specification">
				<dl class="grid gap-4 text-[12.5px] sm:grid-cols-2">
					<div>
						<dt class="text-navy-500">Registration</dt>
						<dd class="mono mt-0.5 font-medium text-navy-900">{v.registrationNumber}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Type</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{VEHICLE_TYPE_LABEL[v.type]}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Make</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{v.make}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Model</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{v.model}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Capacity</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{v.capacityKg} kg</dd>
					</div>
					<div>
						<dt class="text-navy-500">Volume</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{v.capacityVolume != null ? `${v.capacityVolume} m³` : '—'}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Added</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{formatDate(v.createdAt)}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Vehicle id</dt>
						<dd class="mono mt-0.5 text-[11px] text-navy-400">{v.id}</dd>
					</div>
				</dl>
			</Card>

			<Card title="Assignment history" description="Recent work involving this vehicle" padded={false}>
				{#if !can(session.role, 'dispatch:read')}
					<div class="p-5">
						<p class="text-[13px] text-navy-500">Your role cannot read dispatch history.</p>
					</div>
				{:else if history.isPending}
					<div class="p-5"><Skeleton rows={4} /></div>
				{:else if history.isError}
					<div class="p-5"><ErrorState error={history.error} retry={() => history.refetch()} /></div>
				{:else if (history.data?.content.length ?? 0) === 0}
					<EmptyState compact icon="route" title="No assignments yet" description="This vehicle has not been dispatched." />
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
			<Card title="Availability" description="Dispatch only offers AVAILABLE vehicles">
				{#if canEdit}
					<div class="space-y-3">
						<Select
							bind:value={selectedStatus}
							options={Object.entries(VEHICLE_STATUS_LABEL).map(([value, label]) => ({ value, label }))}
							placeholder={`Currently ${VEHICLE_STATUS_LABEL[v.status].toLowerCase()}`}
							disabled={saveStatus.isPending}
						/>
						<Button
							class="w-full"
							loading={saveStatus.isPending}
							disabled={saveStatus.isPending || !selectedStatus || selectedStatus === v.status}
							onclick={() => saveStatus.mutate()}
						>
							<Icon name="check" size={14} /> Update status
						</Button>
						<p class="text-[11.5px] leading-relaxed text-navy-400">
							Changing status does not cancel assignments already in progress. Planned assignments are checked again
							when they are worked.
						</p>
					</div>
				{:else}
					<p class="text-[12.5px] text-navy-500">Your role can read availability but not change it.</p>
				{/if}
			</Card>

			<Card title="At a glance">
				<div class="space-y-3 text-[12.5px]">
					<div class="flex items-center justify-between">
						<span class="text-navy-500">Status</span>
						<Badge tone={VEHICLE_STATUS_TONE[v.status]} label={VEHICLE_STATUS_LABEL[v.status]} />
					</div>
					<div class="flex items-center justify-between">
						<span class="text-navy-500">Total assignments</span>
						<span class="font-semibold text-navy-900">{history.data?.totalElements ?? '—'}</span>
					</div>
					<div class="flex items-center justify-between">
						<span class="text-navy-500">Capacity</span>
						<span class="font-semibold text-navy-900">{v.capacityKg} kg</span>
					</div>
				</div>
				<Button href="/app/dispatch" variant="secondary" size="sm" class="mt-4 w-full">
					<Icon name="route" size={14} /> Open dispatch
				</Button>
			</Card>
		</div>
	</div>
{/if}
