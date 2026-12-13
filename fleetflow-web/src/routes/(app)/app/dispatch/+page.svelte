<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { toast } from 'svelte-sonner';
	import {
		cancelAssignment,
		getAssignments,
		getDrivers,
		getShipments,
		getVehicles
	} from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		ASSIGNMENT_STATUS_TONE,
		can,
		type Assignment,
		type Shipment
	} from '#lib/contract';
	import { formatDateTime, formatShort, isOverdue } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Tabs from '#lib/components/ui/Tabs.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import StatusPill from '#lib/components/ui/StatusPill.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Textarea from '#lib/components/ui/Textarea.svelte';
	import AssignDialog from '#lib/components/app/AssignDialog.svelte';

	let tab = $state<'queue' | 'active'>('queue');
	let page = $state(0);
	const size = 20;
	let assignTarget = $state<Shipment | null>(null);
	let assignOpen = $state(false);
	let cancelTarget = $state<Assignment | null>(null);
	let cancelOpen = $state(false);
	let reason = $state('');
	let reasonError = $state('');

	const queryClient = useQueryClient();

	const pending = createQuery(() => ({
		queryKey: qk.shipments({ page, size, status: 'PENDING_DISPATCH' }),
		queryFn: () => getShipments({ page, size, status: 'PENDING_DISPATCH' })
	}));

	const active = createQuery(() => ({
		queryKey: qk.assignments({ tab: 'active' }),
		queryFn: async () => {
			const [planned, accepted, inProgress] = await Promise.all([
				getAssignments({ page: 0, size: 100, status: 'PLANNED' }),
				getAssignments({ page: 0, size: 100, status: 'ACCEPTED' }),
				getAssignments({ page: 0, size: 100, status: 'IN_PROGRESS' })
			]);
			return [...inProgress.content, ...accepted.content, ...planned.content].sort(
				(a, b) => new Date(a.plannedStart).getTime() - new Date(b.plannedStart).getTime()
			);
		}
	}));

	const shipments = createQuery(() => ({
		queryKey: qk.shipments({ page: 0, size: 100 }),
		queryFn: () => getShipments({ page: 0, size: 100 })
	}));

	const drivers = createQuery(() => ({
		queryKey: qk.drivers({ page: 0, size: 100 }),
		queryFn: () => getDrivers({ page: 0, size: 100 })
	}));

	const vehicles = createQuery(() => ({
		queryKey: qk.vehicles({ page: 0, size: 100 }),
		queryFn: () => getVehicles({ page: 0, size: 100 })
	}));

	const shipmentMap = $derived(
		new Map((shipments.data?.content ?? []).map((s) => [s.id, s]))
	);
	const driverName = $derived(
		new Map((drivers.data?.content ?? []).map((d) => [d.id, `${d.firstName} ${d.lastName}`]))
	);
	const vehicleLabel = $derived(
		new Map(
			(vehicles.data?.content ?? []).map((v) => [
				v.id,
				`${v.registrationNumber} · ${v.make} ${v.model}`
			])
		)
	);

	const canAssign = $derived(can(session.role, 'shipment:assign'));
	const activeCount = $derived(active.data?.length ?? 0);
	const queueCount = $derived(pending.data?.totalElements ?? 0);

	const cancel = createMutation(() => ({
		mutationFn: () => cancelAssignment(cancelTarget!.id, reason.trim()),
		onSuccess: () => {
			toast.success('Assignment cancelled — shipment is back in the queue');
			cancelOpen = false;
			cancelTarget = null;
			reason = '';
			queryClient.invalidateQueries({ queryKey: ['assignments'] });
			queryClient.invalidateQueries({ queryKey: ['shipments'] });
			queryClient.invalidateQueries({ queryKey: ['shipment'] });
		},
		onError: (err) => (reasonError = err instanceof Error ? err.message : 'Could not cancel assignment')
	}));

	function askCancel(assignment: Assignment) {
		cancelTarget = assignment;
		reason = '';
		reasonError = '';
		cancelOpen = true;
	}

	function confirmCancel() {
		if (reason.trim().length < 3) {
			reasonError = 'Give a short reason (at least 3 characters).';
			return;
		}
		reasonError = '';
		cancel.mutate();
	}

	function openAssign(shipment: Shipment) {
		assignTarget = shipment;
		assignOpen = true;
	}

	function refreshAll() {
		pending.refetch();
		active.refetch();
	}
</script>

<svelte:head>
	<title>Dispatch · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Dispatch"
	eyebrow={session.tenantName ?? undefined}
	description="Assign work from a lock-ordered queue. Only drivers and vehicles that pass licence, availability and capacity checks are offered."
>
	<Button variant="secondary" size="sm" onclick={refreshAll} loading={pending.isFetching || active.isFetching}>
		<Icon name="refresh" size={14} /> Refresh
	</Button>
	{#if canAssign}
		<Button href="/app/shipments/new" size="sm">
			<Icon name="plus" size={15} /> New shipment
		</Button>
	{/if}
</PageHeader>

<div class="mb-4 grid gap-3 sm:grid-cols-3">
	<div class="card flex items-center gap-3 p-4">
		<span class="flex size-9 items-center justify-center rounded-lg bg-warning-50 text-warning-600">
			<Icon name="clock" size={17} />
		</span>
		<div>
			<p class="text-[11.5px] text-navy-500">Awaiting dispatch</p>
			<p class="text-xl font-semibold text-navy-900">{queueCount}</p>
		</div>
	</div>
	<div class="card flex items-center gap-3 p-4">
		<span class="flex size-9 items-center justify-center rounded-lg bg-indigo-50 text-indigo-600">
			<Icon name="route" size={17} />
		</span>
		<div>
			<p class="text-[11.5px] text-navy-500">Active assignments</p>
			<p class="text-xl font-semibold text-navy-900">{active.isPending ? '—' : activeCount}</p>
		</div>
	</div>
	<div class="card flex items-center gap-3 p-4">
		<span class="flex size-9 items-center justify-center rounded-lg bg-success-50 text-success-600">
			<Icon name="truck" size={17} />
		</span>
		<div>
			<p class="text-[11.5px] text-navy-500">Available vehicles</p>
			<p class="text-xl font-semibold text-navy-900">
				{vehicles.data?.content.filter((v) => v.status === 'AVAILABLE').length ?? '—'}
			</p>
		</div>
	</div>
</div>

<Card padded={false}>
	<div class="border-b border-navy-200 px-4 pt-3">
		<Tabs
			bind:value={tab}
			items={[
				{ value: 'queue', label: 'Dispatch queue', count: queueCount },
				{ value: 'active', label: 'Active assignments', count: activeCount }
			]}
			ariaLabel="Dispatch views"
		/>
	</div>

	{#if tab === 'queue'}
		{#if pending.isPending}
			<div class="p-5"><Skeleton rows={7} /></div>
		{:else if pending.isError}
			<div class="p-5"><ErrorState error={pending.error} retry={() => pending.refetch()} /></div>
		{:else if (pending.data?.content.length ?? 0) === 0}
			<EmptyState
				icon="checkCircle"
				title="The queue is clear"
				description="No shipment is waiting for dispatch. Newly submitted shipments appear here automatically."
			>
				{#snippet action()}
					<Button href="/app/shipments?status=PENDING_DISPATCH" variant="secondary" size="sm">Open shipments</Button>
				{/snippet}
			</EmptyState>
		{:else}
			<div class="table-wrap">
				<table class="table">
					<thead>
						<tr>
							<th>Shipment</th>
							<th>Route</th>
							<th>Cargo</th>
							<th>Pickup</th>
							<th>Delivery by</th>
							<th class="text-right">Action</th>
						</tr>
					</thead>
					<tbody>
						{#each pending.data?.content ?? [] as shipment (shipment.id)}
							<tr>
								<td class="whitespace-nowrap">
									<a href={`/app/shipments/${shipment.id}`} class="mono text-[12px]">{shipment.reference}</a>
								</td>
								<td class="max-w-56">
									<div class="truncate text-[12.5px] font-medium text-navy-800">
										{shipment.pickup.city} → {shipment.destination.city}
									</div>
									<div class="truncate text-[11.5px] text-navy-400">
										{shipment.pickup.country} → {shipment.destination.country}
									</div>
								</td>
								<td class="max-w-48 truncate text-[12.5px] text-navy-500">
									{shipment.cargoDescription}
									{#if shipment.weightKg}<span class="text-navy-400"> · {shipment.weightKg} kg</span>{/if}
								</td>
								<td class="whitespace-nowrap text-[12.5px] {isOverdue(shipment.requestedPickupAt, shipment.status) ? 'font-semibold text-danger-600' : 'text-navy-500'}">
									{formatShort(shipment.requestedPickupAt)}
								</td>
								<td class="whitespace-nowrap text-[12.5px] {isOverdue(shipment.requestedDeliveryBy, shipment.status) ? 'font-semibold text-danger-600' : 'text-navy-500'}">
									{formatShort(shipment.requestedDeliveryBy)}
								</td>
								<td class="text-right">
									{#if canAssign}
										<Button size="sm" onclick={() => openAssign(shipment)}>
											<Icon name="route" size={14} /> Assign
										</Button>
									{:else}
										<Button href={`/app/shipments/${shipment.id}`} variant="secondary" size="sm">Open</Button>
									{/if}
								</td>
							</tr>
						{/each}
					</tbody>
				</table>
			</div>
			{@render PaginationInline()}
		{/if}
	{:else}
		{#if active.isPending}
			<div class="p-5"><Skeleton rows={6} /></div>
		{:else if active.isError}
			<div class="p-5"><ErrorState error={active.error} retry={() => active.refetch()} /></div>
		{:else if (active.data?.length ?? 0) === 0}
			<EmptyState
				icon="route"
				title="No active assignments"
				description="Assign a queued shipment to see the driver and vehicle pair here."
			>
				{#snippet action()}
					<Button variant="secondary" size="sm" onclick={() => (tab = 'queue')}>Open the queue</Button>
				{/snippet}
			</EmptyState>
		{:else}
			<div class="table-wrap">
				<table class="table">
					<thead>
						<tr>
							<th>Shipment</th>
							<th>Driver</th>
							<th>Vehicle</th>
							<th>Window</th>
							<th>Status</th>
							<th class="text-right">Action</th>
						</tr>
					</thead>
					<tbody>
						{#each active.data ?? [] as assignment (assignment.id)}
							{@const shipment = shipmentMap.get(assignment.shipmentId)}
							<tr>
								<td class="whitespace-nowrap">
									{#if shipment}
										<a href={`/app/shipments/${shipment.id}`} class="mono text-[12px]">{shipment.reference}</a>
										<p class="text-[11.5px] text-navy-400">{shipment.pickup.city} → {shipment.destination.city}</p>
									{:else}
										<span class="mono text-[11.5px] text-navy-400">{assignment.shipmentId.slice(0, 8)}…</span>
									{/if}
								</td>
								<td class="text-[12.5px] text-navy-700">{driverName.get(assignment.driverId) ?? '—'}</td>
								<td class="text-[12.5px] text-navy-700">{vehicleLabel.get(assignment.vehicleId) ?? '—'}</td>
								<td class="whitespace-nowrap text-[12px] text-navy-500">
									{formatDateTime(assignment.plannedStart)}<br />
									<span class="text-navy-400">→ {formatDateTime(assignment.plannedEnd)}</span>
								</td>
								<td>
									<Badge
										tone={ASSIGNMENT_STATUS_TONE[assignment.status]}
										label={assignment.status.replaceAll('_', ' ').toLowerCase()}
									/>
								</td>
								<td class="text-right">
									{#if canAssign && assignment.status !== 'IN_PROGRESS'}
										<Button variant="danger-soft" size="sm" onclick={() => askCancel(assignment)}>
											<Icon name="ban" size={13} /> Unassign
										</Button>
									{:else}
										<Button
											href={shipment ? `/app/shipments/${shipment.id}` : '/app/dispatch'}
											variant="secondary"
											size="sm"
										>
											Open
										</Button>
									{/if}
								</td>
							</tr>
						{/each}
					</tbody>
				</table>
			</div>
		{/if}
	{/if}
</Card>

{#if !canAssign}
	<div class="mt-4">
		<Alert tone="neutral" icon="lock">
			Your role can read the dispatch queue but cannot create or cancel assignments. Ask a dispatcher, admin or
			owner to change the plan.
		</Alert>
	</div>
{/if}

{#if assignTarget}
	<AssignDialog bind:open={assignOpen} shipment={assignTarget} />
{/if}

<Modal
	bind:open={cancelOpen}
	title="Return shipment to the queue?"
	description={cancelTarget ? 'The assignment is cancelled and the shipment becomes pending dispatch.' : undefined}
	size="sm"
>
	<div class="space-y-3">
		{#if cancelTarget}
			<p class="text-[13px] leading-relaxed text-navy-600">
				{driverName.get(cancelTarget.driverId) ?? 'The driver'} on
				{vehicleLabel.get(cancelTarget.vehicleId) ?? 'the vehicle'} will be released from
				{formatDateTime(cancelTarget.plannedStart)} – {formatDateTime(cancelTarget.plannedEnd)}.
			</p>
		{/if}
		<Field label="Reason" required htmlFor="cancel-assignment-reason">
			<Textarea id="cancel-assignment-reason" rows={3} bind:value={reason} disabled={cancel.isPending} />
		</Field>
		{#if reasonError}<p class="err">{reasonError}</p>{/if}
	</div>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (cancelOpen = false)}>Keep assignment</Button>
		<Button variant="danger" loading={cancel.isPending} disabled={cancel.isPending} onclick={confirmCancel}>
			Cancel assignment
		</Button>
	{/snippet}
</Modal>

{#snippet PaginationInline()}
	{#if pending.data && pending.data.totalPages > 1}
		<div class="flex items-center justify-between border-t border-navy-200 px-4 py-3 text-[12px] text-navy-500">
			<span>Page {pending.data.page + 1} of {pending.data.totalPages}</span>
			<div class="flex gap-2">
				<Button variant="secondary" size="sm" disabled={page === 0} onclick={() => (page -= 1)}>
					<Icon name="chevronLeft" size={13} /> Previous
				</Button>
				<Button
					variant="secondary"
					size="sm"
					disabled={page + 1 >= pending.data.totalPages}
					onclick={() => (page += 1)}
				>
					Next <Icon name="chevronRight" size={13} />
				</Button>
			</div>
		</div>
	{/if}
{/snippet}
