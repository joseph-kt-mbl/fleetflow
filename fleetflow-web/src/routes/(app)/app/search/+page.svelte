<script lang="ts">
	import { onMount } from 'svelte';
	import { createQuery } from '@tanstack/svelte-query';
	import { page as pageState } from '$app/state';
	import { goto } from '$app/navigation';
	import {
		getCustomers,
		getDrivers,
		getInvoices,
		getMembers,
		getMyAssignments,
		getShipments,
		getVehicles
	} from '#lib/data';
	import { session } from '#lib/session.svelte';
	import {
		ASSIGNMENT_STATUS_LABEL,
		ASSIGNMENT_STATUS_TONE,
		DRIVER_STATUS_LABEL,
		PAYMENT_STATUS_LABEL,
		PAYMENT_STATUS_TONE,
		ROLE_LABEL,
		VEHICLE_STATUS_LABEL,
		can,
		type Customer,
		type Driver,
		type Invoice,
		type Member,
		type MyAssignment,
		type Shipment,
		type Vehicle
	} from '#lib/contract';
	import { formatDateOnly, money } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import StatusPill from '#lib/components/ui/StatusPill.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';

	type SearchResults = {
		shipments: Shipment[];
		customers: Customer[];
		vehicles: Vehicle[];
		drivers: Driver[];
		invoices: Invoice[];
		members: Member[];
		assignments: MyAssignment[];
	};

	let q = $state('');
	const needle = $derived(q.trim().toLowerCase());
	const ready = $derived(needle.length >= 2);

	onMount(() => {
		q = pageState.url.searchParams.get('q') ?? '';
	});

	function has(term: string): boolean {
		return needle.length >= 2 && term.toLowerCase().includes(needle);
	}

	const query = createQuery<SearchResults>(() => ({
		queryKey: ['search', needle, session.role],
		enabled: ready,
		queryFn: async () => {
			const [shipments, customers, vehicles, drivers, invoices, members, assignments] = await Promise.all([
				can(session.role, 'shipment:read')
					? getShipments({ page: 0, size: 100 }).then((r) => r.content)
					: Promise.resolve([]),
				can(session.role, 'customer:read')
					? getCustomers({ page: 0, size: 100 }).then((r) => r.content)
					: Promise.resolve([]),
				can(session.role, 'vehicle:read')
					? getVehicles({ page: 0, size: 100 }).then((r) => r.content)
					: Promise.resolve([]),
				can(session.role, 'driver:read')
					? getDrivers({ page: 0, size: 100 }).then((r) => r.content)
					: Promise.resolve([]),
				can(session.role, 'invoice:read')
					? getInvoices({ page: 0, size: 100 }).then((r) => r.content)
					: Promise.resolve([]),
				can(session.role, 'membership:manage') ? getMembers() : Promise.resolve([]),
				session.role === 'DRIVER' ? getMyAssignments() : Promise.resolve([])
			]);

			const hits = <T,>(items: T[], text: (item: T) => string): T[] =>
				items.filter((item) => text(item).toLowerCase().includes(needle));

			return {
				shipments: hits(
					shipments,
					(s) =>
						`${s.reference} ${s.cargoDescription} ${s.pickup.address} ${s.pickup.city} ${s.destination.address} ${s.destination.city} ${s.status}`
				),
				customers: hits(
					customers,
					(c) => `${c.name} ${(c.contacts ?? []).map((k) => `${k.name} ${k.email ?? ''}`).join(' ')}`
				),
				vehicles: hits(vehicles, (x) => `${x.registrationNumber} ${x.make} ${x.model} ${x.type} ${x.status}`),
				drivers: hits(drivers, (x) => `${x.firstName} ${x.lastName} ${x.email ?? ''} ${x.phone ?? ''} ${x.licenseNumber}`),
				invoices: hits(invoices, (x) => `${x.invoiceNumber} ${x.currency} ${x.paymentStatus} ${x.shipmentId}`),
				members: hits(members, (x) => `${x.name} ${x.email} ${x.role}`),
				assignments: hits(
					assignments,
					(a) =>
						`${a.shipment.reference} ${a.shipment.cargoDescription} ${a.shipment.pickup.city} ${a.shipment.destination.city}`
				)
			};
		}
	}));

	const totals = $derived.by(() => {
		const data = query.data;
		if (!data) return { count: 0 };
		const count =
			data.shipments.length +
			data.customers.length +
			data.vehicles.length +
			data.drivers.length +
			data.invoices.length +
			data.members.length +
			data.assignments.length;
		return { count };
	});

	function submit(event: SubmitEvent) {
		event.preventDefault();
		const term = q.trim();
		goto(term ? `/app/search?q=${encodeURIComponent(term)}` : '/app/search', {
			replace: true,
			reset: false
		});
	}
</script>

<svelte:head>
	<title>Search · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Search"
	eyebrow="Workspace"
	description="One search across the records you are allowed to see. Results come from the most recent records per domain."
/>

<form onsubmit={submit} class="mb-5">
	<div class="flex items-center gap-2 rounded-xl border border-navy-200 bg-white px-3 py-2 shadow-card focus-within:border-brand-400 focus-within:ring-2 focus-within:ring-brand-100">
		<Icon name="search" size={18} class="shrink-0 text-navy-400" />
		<input
			class="min-w-0 flex-1 bg-transparent text-[14px] text-navy-900 outline-none placeholder:text-navy-400"
			placeholder="Search shipments, customers, vehicles, drivers, invoices…"
			bind:value={q}
			aria-label="Search the workspace"
		/>
		{#if q}
			<button type="button" class="rounded p-1 text-navy-400 hover:text-navy-700" onclick={() => (q = '')} aria-label="Clear search">
				<Icon name="x" size={16} />
			</button>
		{/if}
		<Button size="sm" type="submit" disabled={!ready}>Search</Button>
	</div>
</form>

{#if !ready}
	<Card>
		<div class="py-6 text-center">
			<span class="mx-auto flex size-12 items-center justify-center rounded-full bg-navy-100 text-navy-500">
				<Icon name="search" size={22} />
			</span>
			<p class="mt-3 text-[14px] font-semibold text-navy-900">Type at least two characters</p>
			<p class="mx-auto mt-1 max-w-md text-[12.5px] leading-relaxed text-navy-500">
				Search matches references, names, routes, cargo, registrations, licence numbers and invoice numbers. Your
				role decides which domains are included.
			</p>
		</div>
	</Card>
{:else if query.isPending}
	<Skeleton rows={7} />
{:else if query.isError}
	<ErrorState error={query.error} retry={() => query.refetch()} />
{:else if query.data}
	{@const data = query.data}
	<div class="mb-3 flex items-center justify-between">
		<p class="text-[12.5px] text-navy-500">
			<span class="font-semibold text-navy-900">{totals.count}</span>
			result{totals.count === 1 ? '' : 's'} for “{q.trim()}”
		</p>
		<Button variant="ghost" size="sm" onclick={() => query.refetch()} loading={query.isFetching}>
			<Icon name="refresh" size={13} /> Refresh
		</Button>
	</div>

	{#if totals.count === 0}
		<Card>
			<EmptyState
				icon="search"
				title="No matches"
				description="Try a reference, company name, city, registration or invoice number. Lists are bounded to the latest 100 records per domain."
			/>
		</Card>
	{:else}
		<div class="space-y-5">
			{#if data.shipments.length > 0}
				<Card title="Shipments" description={`${data.shipments.length} match${data.shipments.length === 1 ? '' : 'es'}`} padded={false}>
					<div class="table-wrap">
						<table class="table">
							<tbody>
								{#each data.shipments as shipment (shipment.id)}
									<tr>
										<td class="w-32">
											<a href={`/app/shipments/${shipment.id}`} class="mono text-[12px] font-medium">{shipment.reference}</a>
										</td>
										<td class="max-w-64">
											<p class="truncate text-[12.5px] text-navy-800">{shipment.pickup.city} → {shipment.destination.city}</p>
											<p class="truncate text-[11.5px] text-navy-400">{shipment.cargoDescription}</p>
										</td>
										<td><StatusPill kind="shipment" value={shipment.status} /></td>
										<td class="text-right">
											<Button href={`/app/shipments/${shipment.id}`} variant="ghost" size="sm">Open</Button>
										</td>
									</tr>
								{/each}
							</tbody>
						</table>
					</div>
				</Card>
			{/if}

			{#if data.customers.length > 0}
				<Card title="Customers" description={`${data.customers.length} match${data.customers.length === 1 ? '' : 'es'}`} padded={false}>
					<ul class="divide-y divide-navy-100">
						{#each data.customers as customer (customer.id)}
							<li class="flex items-center justify-between gap-3 px-4 py-3">
								<div class="min-w-0">
									<a href={`/app/customers/${customer.id}`} class="text-[12.5px] font-medium text-navy-900 hover:underline">
										{customer.name}
									</a>
									<p class="truncate text-[11.5px] text-navy-400">
										{(customer.contacts ?? []).map((k) => k.name).join(', ') || 'No contacts'}
									</p>
								</div>
								<Button href={`/app/customers/${customer.id}`} variant="ghost" size="sm">Open</Button>
							</li>
						{/each}
					</ul>
				</Card>
			{/if}

			{#if data.vehicles.length > 0}
				<Card title="Vehicles" description={`${data.vehicles.length} match${data.vehicles.length === 1 ? '' : 'es'}`} padded={false}>
					<ul class="divide-y divide-navy-100">
						{#each data.vehicles as vehicle (vehicle.id)}
							<li class="flex items-center justify-between gap-3 px-4 py-3">
								<div class="min-w-0">
									<a href={`/app/fleet/vehicles/${vehicle.id}`} class="mono text-[12px] font-medium hover:underline">
										{vehicle.registrationNumber}
									</a>
									<p class="truncate text-[11.5px] text-navy-400">
										{vehicle.make} {vehicle.model} · {vehicle.capacityKg} kg
									</p>
								</div>
								<Badge tone={vehicle.status === 'AVAILABLE' ? 'success' : 'neutral'} label={VEHICLE_STATUS_LABEL[vehicle.status]} />
							</li>
						{/each}
					</ul>
				</Card>
			{/if}

			{#if data.drivers.length > 0}
				<Card title="Drivers" description={`${data.drivers.length} match${data.drivers.length === 1 ? '' : 'es'}`} padded={false}>
					<ul class="divide-y divide-navy-100">
						{#each data.drivers as driver (driver.id)}
							<li class="flex items-center justify-between gap-3 px-4 py-3">
								<div class="min-w-0">
									<a href={`/app/fleet/drivers/${driver.id}`} class="text-[12.5px] font-medium text-navy-900 hover:underline">
										{driver.firstName} {driver.lastName}
									</a>
									<p class="truncate text-[11.5px] text-navy-400">
										{driver.email ?? driver.phone ?? driver.licenseNumber}
									</p>
								</div>
								<Badge tone={driver.status === 'ACTIVE' ? 'success' : 'neutral'} label={DRIVER_STATUS_LABEL[driver.status]} />
							</li>
						{/each}
					</ul>
				</Card>
			{/if}

			{#if data.invoices.length > 0}
				<Card title="Invoices" description={`${data.invoices.length} match${data.invoices.length === 1 ? '' : 'es'}`} padded={false}>
					<ul class="divide-y divide-navy-100">
						{#each data.invoices as invoice (invoice.id)}
							<li class="flex items-center justify-between gap-3 px-4 py-3">
								<div class="min-w-0">
									<a href={`/app/billing/${invoice.id}`} class="mono text-[12px] font-medium hover:underline">
										{invoice.invoiceNumber}
									</a>
									<p class="text-[11.5px] text-navy-400">
										{money(invoice.amount, invoice.currency)} · due {formatDateOnly(invoice.dueDate)}
									</p>
								</div>
								<Badge tone={PAYMENT_STATUS_TONE[invoice.paymentStatus]} label={PAYMENT_STATUS_LABEL[invoice.paymentStatus]} />
							</li>
						{/each}
					</ul>
				</Card>
			{/if}

			{#if data.members.length > 0}
				<Card title="Team" description={`${data.members.length} match${data.members.length === 1 ? '' : 'es'}`} padded={false}>
					<ul class="divide-y divide-navy-100">
						{#each data.members as member (member.id)}
							<li class="flex items-center justify-between gap-3 px-4 py-3">
								<div class="min-w-0">
									<a href="/app/team" class="text-[12.5px] font-medium text-navy-900 hover:underline">
										{member.name || member.email}
									</a>
									<p class="truncate text-[11.5px] text-navy-400">{member.email}</p>
								</div>
								<Badge tone="neutral" label={ROLE_LABEL[member.role]} dot={false} />
							</li>
						{/each}
					</ul>
				</Card>
			{/if}

			{#if data.assignments.length > 0}
				<Card title="My assignments" description={`${data.assignments.length} match${data.assignments.length === 1 ? '' : 'es'}`} padded={false}>
					<ul class="divide-y divide-navy-100">
						{#each data.assignments as item (item.assignment.id)}
							<li class="flex items-center justify-between gap-3 px-4 py-3">
								<div class="min-w-0">
									<p class="mono text-[12px] font-medium text-navy-900">{item.shipment.reference}</p>
									<p class="truncate text-[11.5px] text-navy-400">
										{item.shipment.pickup.city} → {item.shipment.destination.city}
									</p>
								</div>
								<Badge tone={ASSIGNMENT_STATUS_TONE[item.assignment.status]} label={ASSIGNMENT_STATUS_LABEL[item.assignment.status]} />
							</li>
						{/each}
					</ul>
					<div class="border-t border-navy-100 px-4 py-2.5">
						<Button href="/app/my-work" variant="ghost" size="sm">Open my work</Button>
					</div>
				</Card>
			{/if}
		</div>

		<div class="mt-4">
			<Alert tone="neutral" icon="info">
				The API exposes paged lists rather than a global search index, so this page matches against up to the latest 100
				records in each domain your role can read.
			</Alert>
		</div>
	{/if}
{/if}
