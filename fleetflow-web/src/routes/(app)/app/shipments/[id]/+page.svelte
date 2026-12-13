<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { page } from '$app/state';
	import { toast } from 'svelte-sonner';
	import {
		cancelAssignment,
		cancelShipment,
		getCustomer,
		getDrivers,
		getShipment,
		getShipmentAssignments,
		getTracking,
		getVehicles,
		holdShipment,
		releaseShipment,
		submitShipment,
		updateShipmentStatus
	} from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		ASSIGNMENT_STATUS_TONE,
		EDITABLE_STATUSES,
		SHIPMENT_NEXT,
		SHIPMENT_STATUS_TONE,
		can,
		reportableFrom,
		type ShipmentStatus
	} from '#lib/contract';
	import { daysUntil, formatDate, formatDateTime, isOverdue, placeQuery } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import StatusPill from '#lib/components/ui/StatusPill.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Timeline from '#lib/components/ui/Timeline.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Textarea from '#lib/components/ui/Textarea.svelte';
	import AssignDialog from '#lib/components/app/AssignDialog.svelte';

	const id = $derived(page.params.id ?? '');
	const queryClient = useQueryClient();

	const shipment = createQuery(() => ({
		queryKey: qk.shipment(id),
		queryFn: () => getShipment(id),
		enabled: Boolean(id)
	}));

	const tracking = createQuery(() => ({
		queryKey: qk.tracking(id),
		queryFn: () => getTracking(id),
		enabled: Boolean(id)
	}));

	const history = createQuery(() => ({
		queryKey: qk.assignmentOfShipment(id),
		queryFn: () => getShipmentAssignments(id),
		enabled: Boolean(id) && can(session.role, 'dispatch:read')
	}));

	const customer = createQuery(() => ({
		queryKey: qk.customer(shipment.data?.customerId ?? ''),
		queryFn: () => getCustomer(shipment.data!.customerId),
		enabled: Boolean(shipment.data?.customerId) && can(session.role, 'customer:read')
	}));

	const drivers = createQuery(() => ({
		queryKey: qk.drivers({ page: 0, size: 100 }),
		queryFn: () => getDrivers({ page: 0, size: 100 }),
		enabled: Boolean(id) && can(session.role, 'driver:read') && can(session.role, 'dispatch:read')
	}));

	const vehicles = createQuery(() => ({
		queryKey: qk.vehicles({ page: 0, size: 100 }),
		queryFn: () => getVehicles({ page: 0, size: 100 }),
		enabled: Boolean(id) && can(session.role, 'vehicle:read') && can(session.role, 'dispatch:read')
	}));

	const driverName = $derived(
		new Map(
			(drivers.data?.content ?? []).map((d) => [d.id, `${d.firstName} ${d.lastName}`])
		)
	);
	const vehicleLabel = $derived(
		new Map(
			(vehicles.data?.content ?? []).map((v) => [
				v.id,
				`${v.registrationNumber} · ${v.make} ${v.model}`
			])
		)
	);

	const activeAssignment = $derived(
		(history.data ?? []).find((a) =>
			['PLANNED', 'ACCEPTED', 'IN_PROGRESS'].includes(a.status)
		) ?? null
	);

	const status = $derived(shipment.data?.status ?? null);
	const canUpdate = $derived(can(session.role, 'shipment:update'));
	const canAssign = $derived(can(session.role, 'shipment:assign'));
	const canCancel = $derived(can(session.role, 'shipment:cancel'));
	const canReport = $derived(can(session.role, 'shipment:update_status'));
	const canReadInvoices = $derived(can(session.role, 'invoice:read'));
	const editable = $derived(Boolean(status && EDITABLE_STATUSES.includes(status)));
	const next = $derived(status ? SHIPMENT_NEXT[status] : []);
	const reportable = $derived(status ? reportableFrom(status) : []);

	let assignOpen = $state(false);
	let reasonMode = $state<'hold' | 'cancel' | 'cancelAssignment' | null>(null);
	let reason = $state('');
	let reasonError = $state('');
	let reporting = $state<ShipmentStatus | null>(null);
	let statusNote = $state('');

	function refresh() {
		queryClient.invalidateQueries({ queryKey: ['shipment', id] });
		queryClient.invalidateQueries({ queryKey: ['shipments'] });
		queryClient.invalidateQueries({ queryKey: ['assignments'] });
		queryClient.invalidateQueries({ queryKey: ['notifications'] });
	}

	const submit = createMutation(() => ({
		mutationFn: () => submitShipment(id),
		onSuccess: () => {
			toast.success('Shipment submitted for dispatch');
			refresh();
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not submit shipment')
	}));

	const release = createMutation(() => ({
		mutationFn: () => releaseShipment(id),
		onSuccess: () => {
			toast.success('Shipment released from hold');
			refresh();
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not release shipment')
	}));

	const act = createMutation(() => ({
		mutationFn: async (mode: 'hold' | 'cancel' | 'cancelAssignment') => {
			if (mode === 'hold') return holdShipment(id, reason.trim());
			if (mode === 'cancel') return cancelShipment(id, reason.trim());
			if (!activeAssignment) throw new Error('There is no active assignment to cancel.');
			return cancelAssignment(activeAssignment.id, reason.trim());
		},
		onSuccess: (_data, mode) => {
			toast.success(
				mode === 'hold'
					? 'Shipment placed on hold'
					: mode === 'cancel'
						? 'Shipment cancelled'
						: 'Assignment cancelled'
			);
			reasonMode = null;
			reason = '';
			refresh();
		},
		onError: (err) => (reasonError = err instanceof Error ? err.message : 'The action failed')
	}));

	const report = createMutation(() => ({
		mutationFn: (target: ShipmentStatus) =>
			updateShipmentStatus(id, { status: target, note: statusNote.trim() || undefined }),
		onSuccess: (_data, target) => {
			toast.success(`Shipment marked ${target.toLowerCase().replaceAll('_', ' ')}`);
			reporting = null;
			statusNote = '';
			refresh();
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not update status')
	}));

	function openReason(mode: 'hold' | 'cancel' | 'cancelAssignment') {
		reasonMode = mode;
		reason = '';
		reasonError = '';
	}

	function confirmReason() {
		if (reason.trim().length < 3) {
			reasonError = 'Give a short reason (at least 3 characters).';
			return;
		}
		reasonError = '';
		if (reasonMode) act.mutate(reasonMode);
	}

	const reasonCopy = $derived(
		reasonMode === 'hold'
			? {
					title: 'Place shipment on hold',
					description: 'The shipment leaves the active flow until you release it.',
					label: 'Reason for the hold',
					cta: 'Place on hold',
					tone: 'warning' as const
				}
			: reasonMode === 'cancel'
				? {
						title: 'Cancel this shipment',
						description: 'Cancelling is final. Any active assignment is cancelled with it.',
						label: 'Reason for cancellation',
						cta: 'Cancel shipment',
						tone: 'danger' as const
					}
				: {
						title: 'Cancel the assignment',
						description: 'The shipment returns to the dispatch queue so it can be reassigned.',
						label: 'Reason for cancelling',
						cta: 'Cancel assignment',
						tone: 'danger' as const
					}
	);

	const timeline = $derived(
		[...(tracking.data?.history ?? [])].reverse().map((entry) => ({
			title: entry.to.replaceAll('_', ' ').toLowerCase().replace(/^./, (c) => c.toUpperCase()),
			at: entry.changedAt,
			note: entry.note,
			tone: SHIPMENT_STATUS_TONE[entry.to]
		}))
	);
</script>

<svelte:head>
	<title>{shipment.data ? `${shipment.data.reference} · Shipment` : 'Shipment'} · FleetFlow</title>
</svelte:head>

{#if shipment.isPending}
	<div class="space-y-4">
		<Skeleton rows={3} />
		<Skeleton rows={6} />
	</div>
{:else if shipment.isError}
	<PageHeader title="Shipment" back={{ href: '/app/shipments', label: 'Shipments' }} />
	<ErrorState error={shipment.error} retry={() => shipment.refetch()} />
{:else if shipment.data}
	{@const s = shipment.data}
	<PageHeader
		title={s.reference}
		eyebrow="Shipment"
		description={`${s.pickup.city} → ${s.destination.city} · created ${formatDate(s.createdAt)}`}
		back={{ href: '/app/shipments', label: 'Shipments' }}
	>
		<StatusPill kind="shipment" value={s.status} />
		<Button variant="secondary" size="sm" onclick={refresh} loading={shipment.isFetching}>
			<Icon name="refresh" size={14} /> Refresh
		</Button>
		{#if editable && canUpdate}
			<Button href={`/app/shipments/${s.id}/edit`} size="sm">
				<Icon name="pencil" size={14} /> Edit
			</Button>
		{/if}
	</PageHeader>

	{#if s.status === 'ON_HOLD'}
		<div class="mb-4">
			<Alert tone="warning" title="This shipment is on hold">
				It will not be dispatched until it is released. Release returns it to the pending dispatch queue.
			</Alert>
		</div>
	{:else if s.status === 'DELIVERY_FAILED'}
		<div class="mb-4">
			<Alert tone="danger" title="The last delivery attempt failed">
				Return the shipment to the dispatch queue to schedule a new attempt, or cancel it.
			</Alert>
		</div>
	{/if}

	<div class="grid gap-5 lg:grid-cols-3">
		<div class="space-y-5 lg:col-span-2">
			<Card title="Route">
				<div class="grid gap-4 sm:grid-cols-2">
					<div>
						<p class="flex items-center gap-1.5 text-[11px] font-semibold tracking-wide text-navy-400 uppercase">
							<Icon name="mapPin" size={13} class="text-brand-600" /> Pickup
						</p>
						<p class="mt-2 text-[13.5px] font-medium text-navy-900">{s.pickup.address}</p>
						<p class="text-[12.5px] text-navy-500">{s.pickup.city}, {s.pickup.country}</p>
						<a
							href={placeQuery(s.pickup.address, s.pickup.city, s.pickup.country)}
							target="_blank"
							rel="noreferrer"
							class="mt-2 inline-flex items-center gap-1 text-[11.5px] font-medium text-brand-700 hover:underline"
						>
							<Icon name="external" size={12} /> Open map
						</a>
						<p class="mt-3 text-[11.5px] text-navy-400">
							Requested {formatDateTime(s.requestedPickupAt)}
							{#if isOverdue(s.requestedPickupAt, s.status)}
								<span class="font-semibold text-danger-600">· overdue</span>
							{/if}
						</p>
					</div>
					<div class="sm:border-l sm:border-navy-100 sm:pl-4">
						<p class="flex items-center gap-1.5 text-[11px] font-semibold tracking-wide text-navy-400 uppercase">
							<Icon name="flag" size={13} class="text-indigo-600" /> Destination
						</p>
						<p class="mt-2 text-[13.5px] font-medium text-navy-900">{s.destination.address}</p>
						<p class="text-[12.5px] text-navy-500">{s.destination.city}, {s.destination.country}</p>
						<a
							href={placeQuery(s.destination.address, s.destination.city, s.destination.country)}
							target="_blank"
							rel="noreferrer"
							class="mt-2 inline-flex items-center gap-1 text-[11.5px] font-medium text-brand-700 hover:underline"
						>
							<Icon name="external" size={12} /> Open map
						</a>
						<p class="mt-3 text-[11.5px] text-navy-400">
							Delivery by {formatDateTime(s.requestedDeliveryBy)}
							{#if daysUntil(s.requestedDeliveryBy) != null && !['DELIVERED', 'CANCELLED'].includes(s.status)}
								<span class={isOverdue(s.requestedDeliveryBy, s.status) ? 'font-semibold text-danger-600' : ''}>
									· {isOverdue(s.requestedDeliveryBy, s.status) ? 'past due' : `${daysUntil(s.requestedDeliveryBy)}d left`}
								</span>
							{/if}
						</p>
					</div>
				</div>
			</Card>

			<Card title="Cargo">
				<div class="grid gap-4 sm:grid-cols-3">
					<div class="sm:col-span-3">
						<p class="text-[11px] font-semibold tracking-wide text-navy-400 uppercase">Description</p>
						<p class="mt-1 text-[13.5px] leading-relaxed text-navy-800">{s.cargoDescription}</p>
					</div>
					<div>
						<p class="text-[11px] font-semibold tracking-wide text-navy-400 uppercase">Weight</p>
						<p class="mt-1 text-[13.5px] font-medium text-navy-900">{s.weightKg != null ? `${s.weightKg} kg` : '—'}</p>
					</div>
					<div>
						<p class="text-[11px] font-semibold tracking-wide text-navy-400 uppercase">Volume</p>
						<p class="mt-1 text-[13.5px] font-medium text-navy-900">{s.volume != null ? `${s.volume} m³` : '—'}</p>
					</div>
					<div>
						<p class="text-[11px] font-semibold tracking-wide text-navy-400 uppercase">Customer</p>
						<p class="mt-1 text-[13.5px] font-medium text-navy-900">
							{#if can(session.role, 'customer:read')}
								<a href={`/app/customers/${s.customerId}`} class="hover:underline">{customer.data?.name ?? '…'}</a>
							{:else}
								—
							{/if}
						</p>
					</div>
				</div>
			</Card>

			<Card title="Assignment" description={canAssign ? 'Active and past assignments for this shipment' : 'Visible to dispatch roles'}>
				{#if !can(session.role, 'dispatch:read')}
					<Alert tone="neutral">Your role can read the shipment but not its dispatch history.</Alert>
				{:else if history.isPending}
					<Skeleton rows={3} />
				{:else if history.isError}
					<ErrorState error={history.error} compact retry={() => history.refetch()} />
				{:else if activeAssignment}
					{@const a = activeAssignment}
					<div class="rounded-lg border border-brand-200 bg-brand-50/50 p-4">
						<div class="flex flex-wrap items-start justify-between gap-3">
							<div>
								<p class="flex items-center gap-2 text-[13px] font-semibold text-navy-900">
									<Icon name="route" size={15} class="text-brand-600" />
									{driverName.get(a.driverId) ?? 'Driver'}
								</p>
								<p class="mt-0.5 text-[12px] text-navy-500">{vehicleLabel.get(a.vehicleId) ?? 'Vehicle'}</p>
								<p class="mt-1 text-[11.5px] text-navy-400">
									{formatDateTime(a.plannedStart)} → {formatDateTime(a.plannedEnd)}
								</p>
							</div>
							<div class="flex items-center gap-2">
								<Badge
									tone={ASSIGNMENT_STATUS_TONE[a.status]}
									label={a.status.replaceAll('_', ' ').toLowerCase().replace(/^./, (c) => c.toUpperCase())}
								/>
							</div>
						</div>
						{#if canAssign && a.status !== 'IN_PROGRESS'}
							<div class="mt-3 flex flex-wrap gap-2">
								<Button variant="secondary" size="sm" onclick={() => (assignOpen = true)}>
									<Icon name="refresh" size={13} /> Reassign
								</Button>
								<Button variant="danger-soft" size="sm" onclick={() => openReason('cancelAssignment')}>
									<Icon name="ban" size={13} /> Cancel assignment
								</Button>
							</div>
						{/if}
					</div>
				{:else if canAssign && s.status === 'PENDING_DISPATCH'}
					<div class="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-dashed border-navy-300 bg-navy-50/60 px-4 py-4">
						<div>
							<p class="text-[13px] font-semibold text-navy-800">No active assignment</p>
							<p class="mt-0.5 text-[12px] text-navy-500">Pick a driver and vehicle from the eligible pool.</p>
						</div>
						<Button size="sm" onclick={() => (assignOpen = true)}>
							<Icon name="route" size={14} /> Assign
						</Button>
					</div>
				{:else}
					<p class="text-[13px] text-navy-500">
						This shipment has no active assignment. {s.status === 'ASSIGNED'
							? 'The lifecycle still shows assigned — reassign or return it to dispatch.'
							: 'Assignments are created from the dispatch queue.'}
					</p>
				{/if}

				{#if history.data && history.data.length > 0}
					<div class="mt-4 border-t border-navy-100 pt-4">
						<p class="mb-2 text-[11px] font-semibold tracking-wide text-navy-400 uppercase">History</p>
						<ul class="space-y-2">
							{#each history.data as item (item.id)}
								<li class="flex flex-wrap items-center justify-between gap-2 text-[12px]">
									<span class="text-navy-600">
										{driverName.get(item.driverId) ?? 'Driver'} · {vehicleLabel.get(item.vehicleId) ?? 'Vehicle'}
									</span>
									<span class="flex items-center gap-2 text-navy-400">
										<span>{formatDate(item.assignedAt)}</span>
										<Badge tone={ASSIGNMENT_STATUS_TONE[item.status]} label={item.status.toLowerCase()} />
									</span>
								</li>
							{/each}
						</ul>
					</div>
				{/if}
			</Card>

			<Card title="Tracking history" description="Every status change is recorded by the backend">
				{#if tracking.isPending}
					<Skeleton rows={5} />
				{:else if tracking.isError}
					<ErrorState error={tracking.error} compact retry={() => tracking.refetch()} />
				{:else if timeline.length > 0}
					<Timeline entries={timeline} />
				{:else}
					<p class="text-[13px] text-navy-500">No status changes recorded yet.</p>
				{/if}
				{#if tracking.data?.lastLocation}
					<div class="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-navy-100 pt-3 text-[12px] text-navy-500">
						<span class="inline-flex items-center gap-1.5">
							<Icon name="navigation" size={13} />
							Last position {tracking.data.lastLocation.latitude.toFixed(4)}, {tracking.data.lastLocation.longitude.toFixed(4)}
						</span>
						<span>{formatDateTime(tracking.data.lastLocation.observedAt)}</span>
					</div>
				{/if}
			</Card>
		</div>

		<div class="space-y-5">
			<Card title="Actions" description="Only transitions allowed from this status are shown">
				<div class="space-y-2">
					{#if s.status === 'DRAFT' && canUpdate}
						<Button class="w-full" onclick={() => submit.mutate()} loading={submit.isPending} disabled={submit.isPending}>
							<Icon name="route" size={15} /> Submit for dispatch
						</Button>
					{/if}
					{#if canAssign && s.status === 'PENDING_DISPATCH' && !activeAssignment}
						<Button class="w-full" onclick={() => (assignOpen = true)}>
							<Icon name="route" size={15} /> Assign driver & vehicle
						</Button>
					{/if}
					{#if s.status === 'ON_HOLD' && canUpdate}
						<Button class="w-full" onclick={() => release.mutate()} loading={release.isPending} disabled={release.isPending}>
							<Icon name="checkCircle" size={15} /> Release from hold
						</Button>
					{/if}
					{#if s.status === 'DELIVERY_FAILED' && canUpdate}
						<Button class="w-full" onclick={() => release.mutate()} loading={release.isPending} disabled={release.isPending}>
							<Icon name="refresh" size={15} /> Return to dispatch queue
						</Button>
					{/if}
					{#if s.status === 'PENDING_DISPATCH' && canUpdate}
						<Button variant="secondary" class="w-full" onclick={() => openReason('hold')}>
							<Icon name="clock" size={15} /> Place on hold
						</Button>
					{/if}
					{#if next.includes('CANCELLED') && canCancel}
						<Button variant="danger-soft" class="w-full" onclick={() => openReason('cancel')}>
							<Icon name="ban" size={15} /> Cancel shipment
						</Button>
					{/if}
					{#if s.status === 'DELIVERED'}
						<p class="flex items-start gap-2 text-[12.5px] leading-relaxed text-success-700">
							<Icon name="checkCircle" size={15} class="mt-0.5 shrink-0" />
							Delivered {formatDateTime(s.deliveredAt)}. The record is now read-only.
						</p>
						{#if canReadInvoices}
							<Button href="/app/billing" variant="secondary" class="w-full">
								<Icon name="receipt" size={15} /> Billing
							</Button>
						{/if}
					{/if}
					{#if s.status === 'CANCELLED'}
						<p class="text-[12.5px] text-navy-500">This shipment is cancelled. Cancelled records are read-only.</p>
					{/if}
					{#if !canUpdate && !canAssign && !canCancel && s.status !== 'DELIVERED' && s.status !== 'CANCELLED'}
						<p class="text-[12.5px] text-navy-500">Your role can read this shipment but not act on it.</p>
					{/if}
				</div>
			</Card>

			{#if canReport && reportable.length > 0}
				<Card title="Report progress" description="Drivers and dispatchers update the shipment in place">
					<div class="space-y-2">
						{#each reportable as target (target)}
							<Button
								variant="secondary"
								class="w-full"
								onclick={() => {
									reporting = target;
									statusNote = '';
								}}
							>
								<Icon name={target === 'DELIVERED' ? 'packageCheck' : target === 'DELIVERY_FAILED' ? 'alertTriangle' : 'navigation'} size={15} />
								Mark {target.replaceAll('_', ' ').toLowerCase()}
							</Button>
						{/each}
					</div>
				</Card>
			{/if}

			<Card title="Record">
				<dl class="space-y-2.5 text-[12.5px]">
					<div class="flex items-center justify-between gap-3">
						<dt class="text-navy-500">Status</dt>
						<dd><StatusPill kind="shipment" value={s.status} /></dd>
					</div>
					<div class="flex items-center justify-between gap-3">
						<dt class="text-navy-500">Reference</dt>
						<dd class="mono text-navy-800">{s.reference}</dd>
					</div>
					<div class="flex items-center justify-between gap-3">
						<dt class="text-navy-500">Created</dt>
						<dd class="text-navy-800">{formatDateTime(s.createdAt)}</dd>
					</div>
					<div class="flex items-center justify-between gap-3">
						<dt class="text-navy-500">Updated</dt>
						<dd class="text-navy-800">{formatDateTime(s.updatedAt)}</dd>
					</div>
					{#if s.deliveredAt}
						<div class="flex items-center justify-between gap-3">
							<dt class="text-navy-500">Delivered</dt>
							<dd class="text-navy-800">{formatDateTime(s.deliveredAt)}</dd>
						</div>
					{/if}
				</dl>
				{#if canReadInvoices}
					<div class="mt-4 border-t border-navy-100 pt-4">
						<Button href={`/app/billing?shipment=${s.id}`} variant="secondary" size="sm" class="w-full">
							<Icon name="receipt" size={14} /> Related invoices
						</Button>
					</div>
				{/if}
			</Card>
		</div>
	</div>

	<AssignDialog bind:open={assignOpen} shipment={s} assignment={activeAssignment} />

	<Modal
		bind:open={() => reasonMode !== null, (value) => { if (!value) reasonMode = null; }}
		title={reasonCopy.title}
		description={reasonCopy.description}
		size="sm"
	>
		<div class="space-y-3">
			<Field label={reasonCopy.label} required htmlFor="action-reason">
				<Textarea
					id="action-reason"
					rows={3}
					bind:value={reason}
					placeholder="Customer requested a delay, vehicle breakdown…"
					disabled={act.isPending}
				/>
			</Field>
			{#if reasonError}<p class="err">{reasonError}</p>{/if}
		</div>
		{#snippet footer()}
			<Button variant="secondary" onclick={() => (reasonMode = null)}>Keep as is</Button>
			<Button
				variant={reasonCopy.tone === 'danger' ? 'danger' : 'primary'}
				loading={act.isPending}
				disabled={act.isPending}
				onclick={confirmReason}
			>
				{reasonCopy.cta}
			</Button>
		{/snippet}
	</Modal>

	<Modal
		bind:open={() => reporting !== null, (value) => { if (!value) reporting = null; }}
		title={reporting ? `Mark ${reporting.replaceAll('_', ' ').toLowerCase()}` : 'Update status'}
		description="The backend validates the transition and writes it to the tracking history."
		size="sm"
	>
		<div class="space-y-3">
			<Field label="Note" hint="Optional, shown in the tracking history" htmlFor="status-note">
				<Textarea id="status-note" rows={3} bind:value={statusNote} disabled={report.isPending} />
			</Field>
			{#if reporting === 'DELIVERED'}
				<Alert tone="success">Delivering unlocks invoicing for this shipment.</Alert>
			{:else if reporting === 'DELIVERY_FAILED'}
				<Alert tone="warning">The shipment moves to a failed state and can be returned to dispatch.</Alert>
			{/if}
		</div>
		{#snippet footer()}
			<Button variant="secondary" onclick={() => (reporting = null)}>Cancel</Button>
			<Button
				loading={report.isPending}
				disabled={report.isPending || !reporting}
				onclick={() => reporting && report.mutate(reporting)}
			>
				Confirm
			</Button>
		{/snippet}
	</Modal>
{/if}
