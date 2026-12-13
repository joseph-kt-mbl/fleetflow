<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { toast } from 'svelte-sonner';
	import { acceptAssignment, getMyAssignments, getMyHistory, updateShipmentStatus } from '#lib/data';
	import { ApiError } from '#lib/api';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		ASSIGNMENT_STATUS_LABEL,
		ASSIGNMENT_STATUS_TONE,
		reportableFrom,
		type MyAssignment,
		type ShipmentStatus
	} from '#lib/contract';
	import { formatDate, formatDateTime, formatShort, isOverdue, placeQuery } from '#lib/utils';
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
	import Modal from '#lib/components/ui/Modal.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Textarea from '#lib/components/ui/Textarea.svelte';

	let page = $state(0);
	const size = 20;

	let reportTarget = $state<MyAssignment | null>(null);
	let reportStatus = $state<ShipmentStatus | null>(null);
	let reportOpen = $state(false);
	let note = $state('');

	const queryClient = useQueryClient();

	const mine = createQuery(() => ({
		queryKey: qk.myAssignments,
		queryFn: getMyAssignments
	}));

	const history = createQuery(() => ({
		queryKey: qk.myHistory({ page, size }),
		queryFn: () => getMyHistory({ page, size })
	}));

	const accept = createMutation(() => ({
		mutationFn: acceptAssignment,
		onSuccess: () => {
			toast.success('Assignment accepted');
			queryClient.invalidateQueries({ queryKey: ['assignments'] });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not accept assignment')
	}));

	const report = createMutation(() => ({
		mutationFn: async () => {
			if (!reportTarget || !reportStatus) throw new Error('Pick a status first.');
			return updateShipmentStatus(reportTarget.shipment.id, {
				status: reportStatus,
				note: note.trim() || undefined
			});
		},
		onSuccess: () => {
			toast.success('Shipment updated');
			reportOpen = false;
			reportTarget = null;
			reportStatus = null;
			note = '';
			queryClient.invalidateQueries({ queryKey: ['assignments'] });
			queryClient.invalidateQueries({ queryKey: ['shipment'] });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not update the shipment')
	}));

	function openReport(assignment: MyAssignment, target: ShipmentStatus) {
		reportTarget = assignment;
		reportStatus = target;
		note = '';
		reportOpen = true;
	}

	const assignments = $derived(
		[...(mine.data ?? [])].sort(
			(a, b) => new Date(a.assignment.plannedStart).getTime() - new Date(b.assignment.plannedStart).getTime()
		)
	);
	const todayCount = $derived(
		assignments.filter(
			(a) => new Date(a.assignment.plannedStart).toDateString() === new Date().toDateString()
		).length
	);
</script>

<svelte:head>
	<title>My work · FleetFlow</title>
</svelte:head>

<PageHeader
	title="My work"
	eyebrow={session.userName ?? session.email ?? undefined}
	description="Your assigned shipments, in planned order. Report status here — dispatchers see it immediately."
>
	<Button variant="secondary" size="sm" onclick={() => { mine.refetch(); history.refetch(); }} loading={mine.isFetching || history.isFetching}>
		<Icon name="refresh" size={14} /> Refresh
	</Button>
</PageHeader>

{#if mine.isPending}
	<div class="space-y-3"><Skeleton rows={5} /><Skeleton rows={4} /></div>
{:else if mine.isError && mine.error instanceof ApiError && mine.error.code === 'ACCESS_DENIED'}
	<Card>
		<EmptyState
			icon="lock"
			title="Your login is not linked to a driver record"
			description="Ask your fleet manager or company admin to open Fleet → Drivers and link your login to your driver profile. Until then, assignments cannot be shown."
		/>
	</Card>
{:else if mine.isError}
	<ErrorState error={mine.error} retry={() => mine.refetch()} />
{:else}
	{#if assignments.length === 0}
		<Card>
			<EmptyState
				icon="truck"
				title="No assignments right now"
				description="When dispatch assigns a shipment to you, it appears here with its route and time window."
			/>
		</Card>
	{:else}
		<div class="mb-4 flex flex-wrap items-center gap-2 text-[12px] text-navy-500">
			<Badge tone="brand" label={`${assignments.length} active`} />
			{#if todayCount > 0}<Badge tone="warning" label={`${todayCount} today`} />{/if}
		</div>

		<div class="space-y-3">
			{#each assignments as item (item.assignment.id)}
				{@const s = item.shipment}
				{@const a = item.assignment}
				{@const allowed = reportableFrom(s.status)}
				<Card padded={false}>
					<div class="border-b border-navy-100 px-4 py-3">
						<div class="flex flex-wrap items-start justify-between gap-2">
							<div>
								<div class="flex flex-wrap items-center gap-2">
									<h2 class="mono text-[13px] font-semibold text-navy-900">{s.reference}</h2>
									<StatusPill kind="shipment" value={s.status} />
									<Badge tone={ASSIGNMENT_STATUS_TONE[a.status]} label={ASSIGNMENT_STATUS_LABEL[a.status]} />
								</div>
								<p class="mt-1 text-[12px] text-navy-400">
									{formatDateTime(a.plannedStart)} → {formatDateTime(a.plannedEnd)}
								</p>
							</div>
							{#if a.status === 'PLANNED'}
								<Button size="sm" variant="secondary" loading={accept.isPending} disabled={accept.isPending} onclick={() => accept.mutate(a.id)}>
									<Icon name="check" size={14} /> Accept
								</Button>
							{/if}
						</div>
					</div>
					<div class="grid gap-4 px-4 py-4 sm:grid-cols-2">
						<div>
							<p class="flex items-center gap-1.5 text-[11px] font-semibold tracking-wide text-navy-400 uppercase">
								<Icon name="mapPin" size={12} class="text-brand-600" /> Pickup
							</p>
							<p class="mt-1.5 text-[13px] font-medium text-navy-900">{s.pickup.address}</p>
							<p class="text-[12px] text-navy-500">{s.pickup.city}, {s.pickup.country}</p>
							<p class="mt-1 text-[11.5px] {isOverdue(s.requestedPickupAt, s.status) ? 'font-semibold text-danger-600' : 'text-navy-400'}">
								Requested {formatDateTime(s.requestedPickupAt)}
							</p>
							<a
								href={placeQuery(s.pickup.address, s.pickup.city, s.pickup.country)}
								target="_blank"
								rel="noreferrer"
								class="mt-1.5 inline-flex items-center gap-1 text-[11.5px] font-medium text-brand-700 hover:underline"
							>
								<Icon name="navigation" size={12} /> Navigate
							</a>
						</div>
						<div class="sm:border-l sm:border-navy-100 sm:pl-4">
							<p class="flex items-center gap-1.5 text-[11px] font-semibold tracking-wide text-navy-400 uppercase">
								<Icon name="flag" size={12} class="text-indigo-600" /> Destination
							</p>
							<p class="mt-1.5 text-[13px] font-medium text-navy-900">{s.destination.address}</p>
							<p class="text-[12px] text-navy-500">{s.destination.city}, {s.destination.country}</p>
							<p class="mt-1 text-[11.5px] {isOverdue(s.requestedDeliveryBy, s.status) ? 'font-semibold text-danger-600' : 'text-navy-400'}">
								Deliver by {formatDateTime(s.requestedDeliveryBy)}
							</p>
							<a
								href={placeQuery(s.destination.address, s.destination.city, s.destination.country)}
								target="_blank"
								rel="noreferrer"
								class="mt-1.5 inline-flex items-center gap-1 text-[11.5px] font-medium text-brand-700 hover:underline"
							>
								<Icon name="navigation" size={12} /> Navigate
							</a>
						</div>
					</div>
					<div class="border-t border-navy-100 px-4 py-3">
						<div class="flex flex-wrap items-center justify-between gap-2">
							<p class="max-w-xl text-[12px] text-navy-500">
								<span class="font-medium text-navy-700">Cargo:</span> {s.cargoDescription}
								{#if s.weightKg}<span class="text-navy-400"> · {s.weightKg} kg</span>{/if}
							</p>
							<div class="flex flex-wrap gap-2">
								{#if allowed.length === 0}
									<span class="text-[11.5px] text-navy-400">No progress action available</span>
								{:else}
									{#each allowed as target (target)}
										<Button
											size="sm"
											variant={target === 'DELIVERY_FAILED' ? 'danger-soft' : target === 'DELIVERED' ? 'primary' : 'secondary'}
											onclick={() => openReport(item, target)}
										>
											{target === 'PICKED_UP'
												? 'Picked up'
												: target === 'IN_TRANSIT'
													? 'Start transit'
													: target === 'DELIVERED'
														? 'Delivered'
														: 'Report failure'}
										</Button>
									{/each}
								{/if}
							</div>
						</div>
					</div>
				</Card>
			{/each}
		</div>
	{/if}
{/if}

<div class="mt-8">
	<div class="mb-3 flex items-center justify-between">
		<h2 class="text-[13px] font-semibold text-navy-900">Assignment history</h2>
		<Button variant="ghost" size="sm" onclick={() => history.refetch()} loading={history.isFetching}>
			<Icon name="refresh" size={13} /> Refresh
		</Button>
	</div>
	<Card padded={false}>
		{#if history.isPending}
			<div class="p-5"><Skeleton rows={5} /></div>
		{:else if history.isError && history.error instanceof ApiError && history.error.code === 'ACCESS_DENIED'}
			<EmptyState
				compact
				icon="lock"
				title="History unavailable"
				description="History appears once your login is linked to a driver record."
			/>
		{:else if history.isError}
			<div class="p-5"><ErrorState error={history.error} retry={() => history.refetch()} /></div>
		{:else if (history.data?.content.length ?? 0) === 0}
			<EmptyState compact icon="clock" title="No past assignments" description="Completed and cancelled work appears here." />
		{:else}
			<div class="table-wrap">
				<table class="table">
					<thead>
						<tr>
							<th>Shipment</th>
							<th>Window</th>
							<th>Status</th>
							<th>Assigned</th>
							<th>Note</th>
						</tr>
					</thead>
					<tbody>
						{#each history.data?.content ?? [] as entry (entry.id)}
							<tr>
								<td class="mono text-[12px]">{entry.shipmentReference}</td>
								<td class="whitespace-nowrap text-[12.5px] text-navy-600">
									{formatShort(entry.plannedStart)} → {formatShort(entry.plannedEnd)}
								</td>
								<td><Badge tone={ASSIGNMENT_STATUS_TONE[entry.status]} label={ASSIGNMENT_STATUS_LABEL[entry.status]} /></td>
								<td class="whitespace-nowrap text-[12px] text-navy-500">{formatDate(entry.assignedAt)}</td>
								<td class="max-w-64 truncate text-[12px] text-navy-500">{entry.cancelReason ?? '—'}</td>
							</tr>
						{/each}
					</tbody>
				</table>
			</div>
			{#if history.data && history.data.totalPages > 1}
				<div class="flex items-center justify-between border-t border-navy-200 px-4 py-3 text-[12px] text-navy-500">
					<span>Page {history.data.page + 1} of {history.data.totalPages}</span>
					<div class="flex gap-2">
						<Button variant="secondary" size="sm" disabled={page === 0} onclick={() => (page -= 1)}>
							<Icon name="chevronLeft" size={13} /> Previous
						</Button>
						<Button variant="secondary" size="sm" disabled={page + 1 >= history.data.totalPages} onclick={() => (page += 1)}>
							Next <Icon name="chevronRight" size={13} />
						</Button>
					</div>
				</div>
			{/if}
		{/if}
	</Card>
</div>

<div class="mt-4">
	<Alert tone="neutral" icon="info">
		Status changes are validated by the backend and recorded in the shipment history with your note. You cannot skip
		a step or repeat a status that is already current.
	</Alert>
</div>

<Modal
	bind:open={reportOpen}
	title={reportStatus ? `Mark shipment ${reportStatus.replaceAll('_', ' ').toLowerCase()}` : 'Update shipment'}
	description={reportTarget?.shipment.reference}
	size="sm"
>
	{#if reportTarget}
		<div class="space-y-3">
			<p class="text-[13px] text-navy-600">
				{reportTarget.shipment.pickup.city} → {reportTarget.shipment.destination.city}
			</p>
			<Field label="Note" hint="Optional — visible to dispatch" htmlFor="driver-status-note">
				<Textarea id="driver-status-note" rows={3} bind:value={note} disabled={report.isPending} />
			</Field>
			{#if reportStatus === 'DELIVERED'}
				<Alert tone="success">Confirm only after the cargo is handed over at the destination.</Alert>
			{:else if reportStatus === 'DELIVERY_FAILED'}
				<Alert tone="warning">Explain what prevented delivery — this helps dispatch plan the next attempt.</Alert>
			{/if}
		</div>
	{/if}
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (reportOpen = false)}>Cancel</Button>
		<Button
			variant={reportStatus === 'DELIVERY_FAILED' ? 'danger' : 'primary'}
			loading={report.isPending}
			disabled={report.isPending || !reportStatus}
			onclick={() => report.mutate()}
		>
			Confirm
		</Button>
	{/snippet}
</Modal>
