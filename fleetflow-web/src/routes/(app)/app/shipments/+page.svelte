<script lang="ts">
	import { createQuery } from '@tanstack/svelte-query';
	import { can, type ShipmentStatus } from '#lib/contract';
	import { getCustomers, getShipments } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import { formatShort, isOverdue } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import SearchInput from '#lib/components/ui/SearchInput.svelte';
	import Tabs from '#lib/components/ui/Tabs.svelte';
	import StatusPill from '#lib/components/ui/StatusPill.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Pagination from '#lib/components/ui/Pagination.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';

	let status = $state<ShipmentStatus | ''>('');
	let page = $state(0);
	let search = $state('');
	const size = 20;

	const tabs = [
		{ value: '', label: 'All' },
		{ value: 'DRAFT', label: 'Draft' },
		{ value: 'PENDING_DISPATCH', label: 'Pending dispatch' },
		{ value: 'ASSIGNED', label: 'Assigned' },
		{ value: 'PICKED_UP', label: 'Picked up' },
		{ value: 'IN_TRANSIT', label: 'In transit' },
		{ value: 'DELIVERED', label: 'Delivered' },
		{ value: 'ON_HOLD', label: 'On hold' },
		{ value: 'DELIVERY_FAILED', label: 'Failed' },
		{ value: 'CANCELLED', label: 'Cancelled' }
	];

	const searching = $derived(search.trim().length > 0);
	const requestSize = $derived(searching ? 100 : size);

	const query = createQuery(() => ({
		queryKey: qk.shipments({ page: searching ? 0 : page, size: requestSize, status: status || null }),
		queryFn: () =>
			getShipments({
				page: searching ? 0 : page,
				size: requestSize,
				status: status ? (status as ShipmentStatus) : undefined
			})
	}));

	const customers = createQuery(() => ({
		queryKey: qk.customers({ page: 0, size: 100 }),
		queryFn: () => getCustomers({ page: 0, size: 100 }),
		enabled: can(session.role, 'customer:read')
	}));

	const customerNames = $derived(
		new Map((customers.data?.content ?? []).map((customer) => [customer.id, customer.name]))
	);

	const rows = $derived.by(() => {
		const content = query.data?.content ?? [];
		const needle = search.trim().toLowerCase();
		if (!needle) return content;
		return content.filter((shipment) =>
			[
				shipment.reference,
				shipment.cargoDescription,
				shipment.pickup.city,
				shipment.pickup.address,
				shipment.destination.city,
				shipment.destination.address,
				customerNames.get(shipment.customerId) ?? ''
			]
				.join(' ')
				.toLowerCase()
				.includes(needle)
		);
	});

	const canCreate = $derived(can(session.role, 'shipment:create'));
</script>

<svelte:head>
	<title>Shipments · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Shipments"
	description="Every shipment moves through an explicit lifecycle. Open a record to edit, hold, cancel or track it."
>
	<Button variant="secondary" size="sm" onclick={() => query.refetch()} loading={query.isFetching}>
		<Icon name="refresh" size={14} /> Refresh
	</Button>
	{#if canCreate}
		<Button href="/app/shipments/new" size="sm">
			<Icon name="plus" size={15} /> New shipment
		</Button>
	{/if}
</PageHeader>

<Card padded={false}>
	<div class="border-b border-navy-200 px-4 pt-3">
		<Tabs
			bind:value={status}
			items={tabs}
			onchange={() => (page = 0)}
			ariaLabel="Filter by shipment status"
		/>
	</div>

	<div class="flex flex-wrap items-center justify-between gap-3 border-b border-navy-100 px-4 py-3">
		<SearchInput
			bind:value={search}
			placeholder="Filter by reference, route, cargo or customer…"
			class="w-full sm:w-80"
		/>
		<p class="text-[11.5px] text-navy-400">
			{#if searching}
				Searching the {Math.min(query.data?.content.length ?? 0, 100)} loaded shipments
			{:else}
				{query.data?.totalElements ?? 0} shipments total
			{/if}
		</p>
	</div>

	{#if query.isPending}
		<div class="p-5"><Skeleton rows={8} /></div>
	{:else if query.isError}
		<div class="p-5"><ErrorState error={query.error} retry={() => query.refetch()} /></div>
	{:else if rows.length === 0}
		<EmptyState
			icon="package"
			title={search || status ? 'No shipments match' : 'No shipments yet'}
			description={search || status
				? 'Adjust the status tab or clear the filter to see more records.'
				: 'Your workspace is empty. Create the first shipment to get started.'}
		>
			{#snippet action()}
				{#if canCreate && !search && !status}
					<Button href="/app/shipments/new" size="sm">Create a shipment</Button>
				{:else}
					<Button variant="secondary" size="sm" onclick={() => { search = ''; status = ''; page = 0; }}>
						Clear filters
					</Button>
				{/if}
			{/snippet}
		</EmptyState>
	{:else}
		<div class="table-wrap">
			<table class="table">
				<thead>
					<tr>
						<th>Shipment</th>
						{#if can(session.role, 'customer:read')}<th>Customer</th>{/if}
						<th>Route</th>
						<th>Cargo</th>
						<th>Status</th>
						<th>Pickup</th>
						<th>Delivery by</th>
					</tr>
				</thead>
				<tbody>
					{#each rows as shipment (shipment.id)}
						<tr>
							<td class="whitespace-nowrap">
								<a href={`/app/shipments/${shipment.id}`} class="mono text-[12px]">{shipment.reference}</a>
							</td>
							{#if can(session.role, 'customer:read')}
								<td class="max-w-40 truncate text-[12.5px]">
									{customerNames.get(shipment.customerId) ?? '—'}
								</td>
							{/if}
							<td class="max-w-56">
								<div class="truncate text-[12.5px] font-medium text-navy-800">
									{shipment.pickup.city} → {shipment.destination.city}
								</div>
								<div class="truncate text-[11.5px] text-navy-400">{shipment.pickup.country} → {shipment.destination.country}</div>
							</td>
							<td class="max-w-56 truncate text-[12.5px] text-navy-500">{shipment.cargoDescription}</td>
							<td><StatusPill kind="shipment" value={shipment.status} /></td>
							<td class="whitespace-nowrap text-[12.5px] {isOverdue(shipment.requestedPickupAt, shipment.status) ? 'font-semibold text-danger-600' : 'text-navy-500'}">
								{formatShort(shipment.requestedPickupAt)}
							</td>
							<td class="whitespace-nowrap text-[12.5px] {isOverdue(shipment.requestedDeliveryBy, shipment.status) ? 'font-semibold text-danger-600' : 'text-navy-500'}">
								{formatShort(shipment.requestedDeliveryBy)}
							</td>
						</tr>
					{/each}
				</tbody>
			</table>
		</div>
		{#if !searching && query.data}
			<Pagination
				page={query.data.page}
				totalPages={query.data.totalPages}
				totalElements={query.data.totalElements}
				{size}
				onchange={(p) => (page = p)}
			/>
		{:else if searching}
			<div class="border-t border-navy-200 px-4 py-3 text-[11.5px] text-navy-400">
				Found {rows.length} match{rows.length === 1 ? '' : 'es'} in the most recent 100 shipments.
				{#if rows.length > 0}
					<span class="ml-1">Clear the search to use pagination.</span>
				{/if}
			</div>
		{/if}
	{/if}
</Card>

<div class="mt-4">
	<Alert tone="neutral" icon="info">
		Shipments are editable only in <span class="font-semibold">Draft</span>,
		<span class="font-semibold">Pending dispatch</span> and <span class="font-semibold">On hold</span>. Later
		states change only through tracked lifecycle actions.
	</Alert>
</div>
