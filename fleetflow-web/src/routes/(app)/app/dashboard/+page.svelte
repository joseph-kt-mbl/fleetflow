<script lang="ts">
	import { createQuery } from '@tanstack/svelte-query';
	import {
		getDeliveryPerformance,
		getFleetUtilization,
		getShipmentCounts,
		getShipments
	} from '#lib/data';
	import { qk } from '#lib/queries';
	import { addDaysInput, formatDate, formatShort, percent, todayInput } from '#lib/utils';
	import { SHIPMENT_STATUS_TONE, type ShipmentStatus } from '#lib/contract';
	import { session } from '#lib/session.svelte';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import StatCard from '#lib/components/ui/StatCard.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import StatusPill from '#lib/components/ui/StatusPill.svelte';
	import ProgressBar from '#lib/components/ui/ProgressBar.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';

	let days = $state(30);
	const from = $derived(addDaysInput(-(days - 1)));
	const to = $derived(todayInput());

	const counts = createQuery(() => ({
		queryKey: qk.analyticsShipments({ from, to }),
		queryFn: () => getShipmentCounts(from, to)
	}));
	const fleet = createQuery(() => ({
		queryKey: qk.analyticsFleet,
		queryFn: getFleetUtilization
	}));
	const performance = createQuery(() => ({
		queryKey: qk.analyticsPerformance({ from, to }),
		queryFn: () => getDeliveryPerformance(from, to)
	}));
	const recent = createQuery(() => ({
		queryKey: qk.shipments({ page: 0, size: 6, status: null }),
		queryFn: () => getShipments({ page: 0, size: 6 })
	}));

	const statusOrder: ShipmentStatus[] = [
		'DRAFT',
		'PENDING_DISPATCH',
		'ASSIGNED',
		'PICKED_UP',
		'IN_TRANSIT',
		'DELIVERED',
		'ON_HOLD',
		'DELIVERY_FAILED',
		'CANCELLED'
	];

	const breakdown = $derived(
		statusOrder
			.map((status) => ({
				status,
				count: counts.data?.byStatus?.[status] ?? 0
			}))
			.filter((row) => row.count > 0)
	);
	const maxCount = $derived(Math.max(1, ...breakdown.map((row) => row.count)));

	const toneBar: Record<string, string> = {
		neutral: 'bg-navy-400',
		brand: 'bg-brand-600',
		indigo: 'bg-indigo-500',
		success: 'bg-success-600',
		warning: 'bg-warning-500',
		danger: 'bg-danger-600',
		dark: 'bg-navy-900'
	};

	const pending = $derived(counts.data?.byStatus?.PENDING_DISPATCH ?? 0);
	const active = $derived(fleet.data?.activeAssignments ?? 0);
</script>

<svelte:head>
	<title>Dashboard · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Operations overview"
	eyebrow={`${session.tenantName}`}
	description="Live counts from your workspace. No sample data, no synthetic trends."
>
	<div class="flex items-center gap-1 rounded-lg border border-navy-200 bg-white p-1">
		{#each [7, 30, 90] as option (option)}
			<button
				type="button"
				class="rounded-md px-2.5 py-1 text-[12px] font-semibold transition-colors {days === option
					? 'bg-navy-900 text-white'
					: 'text-navy-500 hover:bg-navy-100 hover:text-navy-800'}"
				onclick={() => (days = option)}
			>
				{option}d
			</button>
		{/each}
	</div>
	<Button href="/app/shipments/new" size="sm">
		<Icon name="plus" size={15} /> New shipment
	</Button>
</PageHeader>

<div class="mb-4 flex flex-wrap items-center gap-3 text-[12px] text-navy-400">
	<span class="inline-flex items-center gap-1.5"><Icon name="calendar" size={13} /> {formatDate(from)} – {formatDate(to)}</span>
	<span class="inline-flex items-center gap-1.5"><Icon name="refresh" size={13} /> Refreshes on focus</span>
</div>

<div class="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
	{#if counts.isError}
		<div class="sm:col-span-2 xl:col-span-4"><ErrorState error={counts.error} retry={() => counts.refetch()} /></div>
	{:else}
		<StatCard
			label="Shipments created"
			value={counts.data?.total ?? '—'}
			hint={`${days}-day window`}
			icon="package"
			tone="brand"
		/>
		<StatCard
			label="Delivered"
			value={performance.data?.delivered ?? '—'}
			hint={performance.data ? `${percent(performance.data.onTimePercent)} on time` : undefined}
			icon="packageCheck"
			tone="success"
		/>
		<StatCard
			label="Awaiting dispatch"
			value={pending}
			hint={pending === 0 ? 'Queue is clear' : 'Needs a driver and vehicle'}
			icon="route"
			tone={pending > 0 ? 'warning' : 'neutral'}
		/>
		<StatCard
			label="Active assignments"
			value={active}
			hint={fleet.data ? `${percent(fleet.data.vehicleUtilizationPercent)} fleet utilisation` : undefined}
			icon="truck"
			tone="indigo"
		/>
	{/if}
</div>

<div class="mt-5 grid gap-5 lg:grid-cols-3">
	<Card title="Shipments by status" description={`${formatDate(from)} – ${formatDate(to)}`} class="lg:col-span-2">
		{#if counts.isPending}
			<Skeleton rows={7} />
		{:else if counts.isError}
			<ErrorState error={counts.error} compact retry={() => counts.refetch()} />
		{:else if breakdown.length === 0}
			<EmptyState
				compact
				icon="package"
				title="No shipments in this window"
				description="Create a shipment to start tracking your operation."
			>
				{#snippet action()}
					<Button href="/app/shipments/new" size="sm">Create a shipment</Button>
				{/snippet}
			</EmptyState>
		{:else}
			<ul class="space-y-3">
				{#each breakdown as row (row.status)}
					<li>
						<div class="mb-1 flex items-center justify-between gap-3">
							<span class="flex items-center gap-2 text-[12.5px] font-medium text-navy-700">
								<StatusPill kind="shipment" value={row.status} />
							</span>
							<span class="text-[12.5px] font-semibold text-navy-900 tabular-nums">{row.count}</span>
						</div>
						<div class="h-1.5 w-full overflow-hidden rounded-full bg-navy-100">
							<div
								class="h-full rounded-full {toneBar[SHIPMENT_STATUS_TONE[row.status]]}"
								style="width: {Math.round((row.count / maxCount) * 100)}%"
							></div>
						</div>
					</li>
				{/each}
			</ul>
			<div class="mt-5 flex flex-wrap items-center justify-between gap-2 border-t border-navy-100 pt-4">
				<p class="text-[12px] text-navy-500">
					Total <span class="font-semibold text-navy-900">{counts.data?.total ?? 0}</span> shipments in range.
				</p>
				<Button href="/app/shipments" variant="secondary" size="sm">
					Open shipments <Icon name="arrowRight" size={14} />
				</Button>
			</div>
		{/if}
	</Card>

	<div class="space-y-5">
		<Card title="Delivery performance">
			{#if performance.isPending}
				<Skeleton rows={4} />
			{:else if performance.isError}
				<ErrorState error={performance.error} compact retry={() => performance.refetch()} />
			{:else if performance.data && performance.data.delivered > 0}
				<div class="space-y-4">
					<ProgressBar label="On-time delivery" value={Math.round(performance.data.onTimePercent)} tone="success" />
					<dl class="grid grid-cols-2 gap-3 text-[12px]">
						<div class="rounded-lg bg-navy-50 px-3 py-2">
							<dt class="text-navy-500">On time</dt>
							<dd class="mt-0.5 text-[15px] font-semibold text-navy-900">{performance.data.onTime}</dd>
						</div>
						<div class="rounded-lg bg-navy-50 px-3 py-2">
							<dt class="text-navy-500">Avg lead time</dt>
							<dd class="mt-0.5 text-[15px] font-semibold text-navy-900">
								{Math.round(performance.data.averageLeadTimeHours)}h
							</dd>
						</div>
					</dl>
				</div>
			{:else}
				<p class="text-[13px] leading-relaxed text-navy-500">
					On-time performance appears after the first delivery in this window.
				</p>
			{/if}
		</Card>

		<Card title="Fleet utilisation">
			{#if fleet.isPending}
				<Skeleton rows={4} />
			{:else if fleet.isError}
				<ErrorState error={fleet.error} compact retry={() => fleet.refetch()} />
			{:else if fleet.data}
				<ProgressBar label="Vehicles in use" value={Math.round(fleet.data.vehicleUtilizationPercent)} tone="brand" />
				<div class="mt-4 grid grid-cols-2 gap-2 text-[12px]">
					{#each Object.entries(fleet.data.vehiclesByStatus) as [status, count] (status)}
						<div class="flex items-center justify-between rounded-md border border-navy-100 px-2.5 py-1.5">
							<span class="text-navy-500">{status.replace('_', ' ').toLowerCase()}</span>
							<span class="font-semibold text-navy-900">{count}</span>
						</div>
					{/each}
				</div>
				<div class="mt-3 flex items-center justify-between text-[12px]">
					<span class="text-navy-500">Drivers</span>
					<Badge tone="brand" label={`${Object.values(fleet.data.driversByStatus).reduce((a, b) => a + b, 0)} total`} />
				</div>
				<Button href="/app/fleet/vehicles" variant="secondary" size="sm" class="mt-4 w-full">
					Open fleet <Icon name="arrowRight" size={14} />
				</Button>
			{/if}
		</Card>
	</div>
</div>

<Card title="Recent shipments" description="The newest records in this workspace" padded={false} class="mt-5">
	{#if recent.isPending}
		<div class="p-5"><Skeleton rows={5} /></div>
	{:else if recent.isError}
		<div class="p-5"><ErrorState error={recent.error} retry={() => recent.refetch()} /></div>
	{:else if recent.data && recent.data.content.length > 0}
		<div class="table-wrap">
			<table class="table">
				<thead>
					<tr>
						<th>Reference</th>
						<th>Route</th>
						<th>Status</th>
						<th>Pickup</th>
						<th>Delivery by</th>
					</tr>
				</thead>
				<tbody>
					{#each recent.data.content as shipment (shipment.id)}
						<tr>
							<td><a href={`/app/shipments/${shipment.id}`} class="mono text-[12px]">{shipment.reference}</a></td>
							<td class="max-w-[22rem] truncate text-[12.5px]">
								{shipment.pickup.city} → {shipment.destination.city}
							</td>
							<td><StatusPill kind="shipment" value={shipment.status} /></td>
							<td class="text-[12.5px] text-navy-500">{formatShort(shipment.requestedPickupAt)}</td>
							<td class="text-[12.5px] text-navy-500">{formatShort(shipment.requestedDeliveryBy)}</td>
						</tr>
					{/each}
				</tbody>
			</table>
		</div>
	{:else}
		<EmptyState
			icon="package"
			title="No shipments yet"
			description="Your workspace starts empty. Create the first shipment to see it here."
		>
			{#snippet action()}
				<Button href="/app/shipments/new" size="sm">Create a shipment</Button>
			{/snippet}
		</EmptyState>
	{/if}
</Card>

{#if pending > 0}
	<div class="mt-5">
		<Alert tone="warning" title={`${pending} shipment${pending === 1 ? '' : 's'} waiting for dispatch`}>
			Open the dispatch queue to assign eligible drivers and vehicles.
			<a href="/app/dispatch" class="font-semibold underline underline-offset-2">Go to dispatch →</a>
		</Alert>
	</div>
{/if}
