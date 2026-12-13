<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { toast } from 'svelte-sonner';
	import { createVehicle, getVehicles, updateVehicle } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		VEHICLE_STATUS_LABEL,
		VEHICLE_STATUS_TONE,
		VEHICLE_TYPE_LABEL,
		can,
		type Vehicle,
		type VehicleStatus,
		type VehicleType
	} from '#lib/contract';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Tabs from '#lib/components/ui/Tabs.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import SearchInput from '#lib/components/ui/SearchInput.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Pagination from '#lib/components/ui/Pagination.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import FleetTabs from '#lib/components/app/FleetTabs.svelte';

	let status = $state<VehicleStatus | ''>('');
	let page = $state(0);
	let search = $state('');
	const size = 20;

	const queryClient = useQueryClient();
	const canWrite = $derived(can(session.role, 'vehicle:create'));
	const canEdit = $derived(can(session.role, 'vehicle:update'));

	const searching = $derived(search.trim().length > 0);
	const requestSize = $derived(searching ? 100 : size);

	const query = createQuery(() => ({
		queryKey: qk.vehicles({ page: searching ? 0 : page, size: requestSize, status: status || null }),
		queryFn: () =>
			getVehicles({
				page: searching ? 0 : page,
				size: requestSize,
				status: status ? (status as VehicleStatus) : undefined
			})
	}));

	const rows = $derived.by(() => {
		const content = query.data?.content ?? [];
		const needle = search.trim().toLowerCase();
		if (!needle) return content;
		return content.filter((v) =>
			[v.registrationNumber, v.make, v.model, VEHICLE_TYPE_LABEL[v.type]]
				.join(' ')
				.toLowerCase()
				.includes(needle)
		);
	});

	let formOpen = $state(false);
	let editTarget = $state<Vehicle | null>(null);
	let registration = $state('');
	let make = $state('');
	let model = $state('');
	let type = $state<VehicleType>('VAN');
	let capacityKg = $state('');
	let capacityVolume = $state('');
	let editStatus = $state<VehicleStatus>('AVAILABLE');
	let errors = $state<Record<string, string>>({});
	let serverError = $state<unknown>(null);

	function openCreate() {
		editTarget = null;
		registration = '';
		make = '';
		model = '';
		type = 'VAN';
		capacityKg = '';
		capacityVolume = '';
		errors = {};
		serverError = null;
		formOpen = true;
	}

	function openEdit(vehicle: Vehicle) {
		editTarget = vehicle;
		registration = vehicle.registrationNumber;
		make = vehicle.make;
		model = vehicle.model;
		type = vehicle.type;
		capacityKg = String(vehicle.capacityKg);
		capacityVolume = vehicle.capacityVolume != null ? String(vehicle.capacityVolume) : '';
		editStatus = vehicle.status;
		errors = {};
		serverError = null;
		formOpen = true;
	}

	const save = createMutation(() => ({
		mutationFn: async () => {
			if (editTarget) {
				return updateVehicle(editTarget.id, {
					make: make.trim(),
					model: model.trim(),
					type,
					capacityKg: Number(capacityKg),
					capacityVolume: capacityVolume ? Number(capacityVolume) : null,
					status: editStatus
				});
			}
			return createVehicle({
				registrationNumber: registration.trim(),
				make: make.trim(),
				model: model.trim(),
				type,
				capacityKg: Number(capacityKg),
				capacityVolume: capacityVolume ? Number(capacityVolume) : null
			});
		},
		onSuccess: () => {
			toast.success(editTarget ? 'Vehicle updated' : 'Vehicle added');
			formOpen = false;
			queryClient.invalidateQueries({ queryKey: ['vehicles'] });
			queryClient.invalidateQueries({ queryKey: ['vehicle'] });
			queryClient.invalidateQueries({ queryKey: ['analytics'] });
		},
		onError: (err) => (serverError = err)
	}));

	function runSave() {
		serverError = null;
		const next: Record<string, string> = {};
		if (!registration.trim()) next.registration = 'Enter the registration number.';
		if (!make.trim()) next.make = 'Enter the make.';
		if (!model.trim()) next.model = 'Enter the model.';
		if (!capacityKg || Number(capacityKg) <= 0) next.capacityKg = 'Capacity must be greater than zero.';
		if (capacityVolume && Number(capacityVolume) <= 0) next.capacityVolume = 'Volume must be greater than zero.';
		errors = next;
		if (Object.keys(next).length) return;
		save.mutate();
	}

	function submit(event: SubmitEvent) {
		event.preventDefault();
		runSave();
	}

	const statusTabs = [
		{ value: '', label: 'All' },
		{ value: 'AVAILABLE', label: 'Available' },
		{ value: 'ASSIGNED', label: 'Assigned' },
		{ value: 'MAINTENANCE', label: 'Maintenance' },
		{ value: 'INACTIVE', label: 'Inactive' }
	];
</script>

<svelte:head>
	<title>Fleet · Vehicles · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Fleet"
	eyebrow="Resources"
	description="Vehicles the dispatch engine can offer. Capacity and status directly gate eligibility."
>
	{#if canWrite}
		<Button size="sm" onclick={openCreate}>
			<Icon name="plus" size={15} /> Add vehicle
		</Button>
	{/if}
</PageHeader>

<FleetTabs />

<Card padded={false}>
	<div class="border-b border-navy-200 px-4 pt-3">
		<Tabs
			bind:value={status}
			items={statusTabs}
			onchange={() => (page = 0)}
			ariaLabel="Filter vehicles by status"
		/>
	</div>
	<div class="flex flex-wrap items-center justify-between gap-3 border-b border-navy-100 px-4 py-3">
		<SearchInput bind:value={search} placeholder="Search registration, make or model…" class="w-full sm:w-80" />
		<p class="text-[11.5px] text-navy-400">
			{searching ? `Searching ${query.data?.content.length ?? 0} loaded vehicles` : `${query.data?.totalElements ?? 0} vehicles`}
		</p>
	</div>

	{#if query.isPending}
		<div class="p-5"><Skeleton rows={6} /></div>
	{:else if query.isError}
		<div class="p-5"><ErrorState error={query.error} retry={() => query.refetch()} /></div>
	{:else if rows.length === 0}
		<EmptyState
			icon="truck"
			title={search || status ? 'No vehicles match' : 'No vehicles yet'}
			description={search || status
				? 'Clear the filter to see the rest of the fleet.'
				: 'Add the first vehicle so dispatchers have capacity to plan with.'}
		>
			{#snippet action()}
				{#if canWrite && !search && !status}
					<Button size="sm" onclick={openCreate}>Add a vehicle</Button>
				{:else}
					<Button variant="secondary" size="sm" onclick={() => { search = ''; status = ''; page = 0; }}>Clear filters</Button>
				{/if}
			{/snippet}
		</EmptyState>
	{:else}
		<div class="table-wrap">
			<table class="table">
				<thead>
					<tr>
						<th>Registration</th>
						<th>Vehicle</th>
						<th>Type</th>
						<th>Capacity</th>
						<th>Status</th>
						<th class="text-right">Actions</th>
					</tr>
				</thead>
				<tbody>
					{#each rows as vehicle (vehicle.id)}
						<tr>
							<td class="whitespace-nowrap">
								<a href={`/app/fleet/vehicles/${vehicle.id}`} class="mono text-[12px] font-medium">{vehicle.registrationNumber}</a>
							</td>
							<td class="text-[12.5px] text-navy-800">{vehicle.make} {vehicle.model}</td>
							<td class="text-[12.5px] text-navy-500">{VEHICLE_TYPE_LABEL[vehicle.type]}</td>
							<td class="whitespace-nowrap text-[12.5px] text-navy-600">
								{vehicle.capacityKg} kg {#if vehicle.capacityVolume}<span class="text-navy-400">· {vehicle.capacityVolume} m³</span>{/if}
							</td>
							<td><Badge tone={VEHICLE_STATUS_TONE[vehicle.status]} label={VEHICLE_STATUS_LABEL[vehicle.status]} /></td>
							<td class="text-right">
								<div class="flex justify-end gap-1.5">
									<Button href={`/app/fleet/vehicles/${vehicle.id}`} variant="ghost" size="sm">Open</Button>
									{#if canEdit}
										<Button variant="secondary" size="sm" onclick={() => openEdit(vehicle)}>
											<Icon name="pencil" size={13} /> Edit
										</Button>
									{/if}
								</div>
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
		{/if}
	{/if}
</Card>

{#if !canWrite}
	<div class="mt-4">
		<Alert tone="neutral" icon="lock">Your role can read the fleet but not add or change vehicles.</Alert>
	</div>
{/if}

<Modal
	bind:open={formOpen}
	title={editTarget ? `Edit ${editTarget.registrationNumber}` : 'Add a vehicle'}
	description={editTarget ? 'The registration number is immutable after creation.' : 'Capacity is checked against shipment weight and volume at dispatch.'}
	size="md"
>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (formOpen = false)}>Cancel</Button>
		<Button onclick={runSave} loading={save.isPending} disabled={save.isPending}>
			{editTarget ? 'Save changes' : 'Add vehicle'}
		</Button>
	{/snippet}
	<form onsubmit={submit} class="space-y-4" novalidate>
		<div class="grid gap-4 sm:grid-cols-2">
			<Field label="Registration number" required error={errors.registration} htmlFor="vehicle-registration">
				<Input id="vehicle-registration" bind:value={registration} disabled={Boolean(editTarget) || save.isPending} placeholder="AB-123-CD" />
			</Field>
			<Field label="Type" required htmlFor="vehicle-type">
				<Select
					id="vehicle-type"
					bind:value={type}
					options={Object.entries(VEHICLE_TYPE_LABEL).map(([value, label]) => ({ value, label }))}
					disabled={save.isPending}
				/>
			</Field>
			<Field label="Make" required error={errors.make} htmlFor="vehicle-make">
				<Input id="vehicle-make" bind:value={make} placeholder="Mercedes-Benz" disabled={save.isPending} />
			</Field>
			<Field label="Model" required error={errors.model} htmlFor="vehicle-model">
				<Input id="vehicle-model" bind:value={model} placeholder="Sprinter" disabled={save.isPending} />
			</Field>
			<Field label="Capacity (kg)" required error={errors.capacityKg} htmlFor="vehicle-capacity">
				<Input id="vehicle-capacity" type="number" min="0.01" step="0.01" bind:value={capacityKg} disabled={save.isPending} />
			</Field>
			<Field label="Volume (m³)" hint="Optional" error={errors.capacityVolume} htmlFor="vehicle-volume">
				<Input id="vehicle-volume" type="number" min="0.01" step="0.01" bind:value={capacityVolume} disabled={save.isPending} />
			</Field>
			{#if editTarget}
				<Field label="Status" htmlFor="vehicle-status" class="sm:col-span-2">
					<Select
						id="vehicle-status"
						bind:value={editStatus}
						options={Object.entries(VEHICLE_STATUS_LABEL).map(([value, label]) => ({ value, label }))}
						disabled={save.isPending}
					/>
				</Field>
			{/if}
		</div>
		{#if serverError}<ErrorState error={serverError} />{/if}
		{#if editTarget && editStatus === 'INACTIVE'}
			<Alert tone="warning">Inactive vehicles are never offered by dispatch, including for new assignments.</Alert>
		{/if}
	</form>
</Modal>
