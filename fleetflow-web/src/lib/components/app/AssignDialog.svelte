<script lang="ts">
	import { createMutation, createQuery } from '@tanstack/svelte-query';
	import { toast } from 'svelte-sonner';
	import { assign, getEligible, reassign } from '#lib/data';
	import { qk, queryClient } from '#lib/queries';
	import type { Assignment, Shipment } from '#lib/contract';
	import { formatDateTime, isoFromLocal, localFromIso } from '#lib/utils';
	import { DRIVER_STATUS_LABEL, INELIGIBLE_DRIVER_REASON_LABEL, VEHICLE_TYPE_LABEL } from '#lib/contract';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Spinner from '#lib/components/ui/Spinner.svelte';

	let {
		open = $bindable(false),
		shipment,
		assignment = null
	}: { open?: boolean; shipment: Pick<Shipment, 'id' | 'reference' | 'requestedPickupAt' | 'requestedDeliveryBy'>; assignment?: Assignment | null } =
		$props();

	const reassigning = $derived(Boolean(assignment));
	let start = $state('');
	let end = $state('');
	let driverId = $state('');
	let vehicleId = $state('');
	let reason = $state('');
	let error = $state<unknown>(null);

	$effect(() => {
		if (open) {
			error = null;
			start = localFromIso(assignment?.plannedStart ?? shipment.requestedPickupAt);
			end = localFromIso(assignment?.plannedEnd ?? shipment.requestedDeliveryBy);
			driverId = assignment?.driverId ?? '';
			vehicleId = assignment?.vehicleId ?? '';
			reason = '';
		}
	});

	const startIso = $derived(isoFromLocal(start) ?? '');
	const endIso = $derived(isoFromLocal(end) ?? '');
	const validWindow = $derived(Boolean(startIso && endIso && new Date(endIso) > new Date(startIso)));

	const eligible = createQuery(() => ({
		queryKey: ['dispatch', 'eligible', shipment.id, startIso, endIso],
		queryFn: () => getEligible(shipment.id, startIso, endIso),
		enabled: open && validWindow
	}));

	const drivers = $derived(eligible.data?.drivers ?? []);
	const vehicles = $derived(eligible.data?.vehicles ?? []);
	const ineligibleDrivers = $derived(eligible.data?.ineligibleDrivers ?? []);
	const selectedDriver = $derived(drivers.find((d) => d.id === driverId));
	const selectedVehicle = $derived(vehicles.find((v) => v.id === vehicleId));

	const save = createMutation(() => ({
		mutationFn: async () => {
			if (reassigning && assignment) {
				return reassign(assignment.id, {
					driverId,
					vehicleId,
					plannedStart: startIso,
					plannedEnd: endIso,
					reason: reason.trim()
				});
			}
			return assign({ shipmentId: shipment.id, driverId, vehicleId, plannedStart: startIso, plannedEnd: endIso });
		},
		onSuccess: () => {
			toast.success(reassigning ? 'Assignment replaced' : 'Shipment assigned');
			queryClient.invalidateQueries({ queryKey: ['shipment', shipment.id] });
			queryClient.invalidateQueries({ queryKey: ['shipments'] });
			queryClient.invalidateQueries({ queryKey: ['assignments'] });
			queryClient.invalidateQueries({ queryKey: ['dispatch'] });
			queryClient.invalidateQueries({ queryKey: ['notifications'] });
			queryClient.invalidateQueries({ queryKey: ['analytics'] });
			open = false;
		},
		onError: (err) => (error = err)
	}));

	function run() {
		error = null;
		if (!validWindow) {
			error = new Error('The planned end must be after the planned start.');
			return;
		}
		if (!driverId || !vehicleId) {
			error = new Error('Choose both a driver and a vehicle.');
			return;
		}
		if (reassigning && reason.trim().length === 0) {
			error = new Error('A reason is required when reassigning.');
			return;
		}
		save.mutate();
	}

	function submit(event: SubmitEvent) {
		event.preventDefault();
		run();
	}
</script>

<Modal
	bind:open
	title={reassigning ? 'Reassign shipment' : 'Assign shipment'}
	description={`${shipment.reference} · only resources eligible for the window are shown`}
	size="lg"
>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (open = false)}>Cancel</Button>
		<Button
			onclick={run}
			loading={save.isPending}
			disabled={save.isPending || !validWindow || !driverId || !vehicleId || (reassigning && !reason.trim())}
		>
			<Icon name="route" size={15} />
			{reassigning ? 'Replace assignment' : 'Create assignment'}
		</Button>
	{/snippet}
	<form onsubmit={submit} class="space-y-4" novalidate>
		<div class="grid gap-3 sm:grid-cols-2">
			<Field label="Planned start" required htmlFor="assign-start">
				<Input id="assign-start" type="datetime-local" bind:value={start} disabled={save.isPending} />
			</Field>
			<Field label="Planned end" required htmlFor="assign-end">
				<Input id="assign-end" type="datetime-local" bind:value={end} disabled={save.isPending} />
			</Field>
		</div>

		{#if validWindow}
			<div class="rounded-lg border border-navy-200">
				<div class="flex items-center justify-between border-b border-navy-200 bg-navy-50 px-3.5 py-2.5">
					<p class="text-[12.5px] font-semibold text-navy-800">Eligible drivers</p>
					{#if eligible.isFetching}<Spinner size={14} />{/if}
				</div>
				{#if eligible.isPending}
					<div class="flex items-center gap-2 px-3.5 py-4 text-[12.5px] text-navy-500"><Spinner size={14} /> Checking availability…</div>
				{:else if eligible.isError}
					<div class="p-3"><ErrorState error={eligible.error} compact retry={() => eligible.refetch()} /></div>
				{:else if drivers.length === 0}
					<div class="px-3.5 py-4 text-[12.5px] text-navy-500">
						{ineligibleDrivers.length > 0
							? 'No driver can take this window. The excluded drivers below explain why.'
							: 'No driver is eligible for this window. Drivers must be active, licensed and free of overlapping assignments.'}
					</div>
				{:else}
					<div class="max-h-44 space-y-1 overflow-y-auto p-2">
						{#each drivers as driver (driver.id)}
							<label class="flex cursor-pointer items-center gap-3 rounded-md px-2.5 py-2 hover:bg-navy-50 {driverId === driver.id ? 'bg-brand-50 ring-1 ring-brand-200' : ''}">
								<input type="radio" name="driver" value={driver.id} bind:group={driverId} class="size-4 text-brand-600" />
								<span class="min-w-0 flex-1">
									<span class="block text-[12.5px] font-medium text-navy-900">{driver.firstName} {driver.lastName}</span>
									<span class="block text-[11px] text-navy-500">Licence {driver.licenseNumber} · {DRIVER_STATUS_LABEL[driver.status]}</span>
								</span>
							</label>
						{/each}
					</div>
				{/if}
				{#if ineligibleDrivers.length > 0}
					<details class="border-t border-navy-100 px-3.5 py-2.5">
						<summary class="cursor-pointer text-[12px] font-medium text-navy-500">
							{ineligibleDrivers.length} driver{ineligibleDrivers.length === 1 ? '' : 's'} excluded
						</summary>
						<ul class="mt-2 space-y-1.5">
							{#each ineligibleDrivers as driver (driver.id)}
								<li class="flex items-start justify-between gap-3 text-[11.5px]">
									<span class="text-navy-700">{driver.firstName} {driver.lastName}</span>
									<span class="text-right text-navy-400">{INELIGIBLE_DRIVER_REASON_LABEL[driver.reason] ?? driver.reason}</span>
								</li>
							{/each}
						</ul>
					</details>
				{/if}
			</div>

			<div class="rounded-lg border border-navy-200">
				<div class="flex items-center justify-between border-b border-navy-200 bg-navy-50 px-3.5 py-2.5">
					<p class="text-[12.5px] font-semibold text-navy-800">Eligible vehicles</p>
				</div>
				{#if eligible.isPending}
					<div class="flex items-center gap-2 px-3.5 py-4 text-[12.5px] text-navy-500"><Spinner size={14} /> Checking availability…</div>
				{:else if eligible.data && vehicles.length === 0}
					<div class="px-3.5 py-4 text-[12.5px] text-navy-500">
						No vehicle is eligible. Vehicles must be available and have capacity for the cargo.
					</div>
				{:else}
					<div class="max-h-44 space-y-1 overflow-y-auto p-2">
						{#each vehicles as vehicle (vehicle.id)}
							<label class="flex cursor-pointer items-center gap-3 rounded-md px-2.5 py-2 hover:bg-navy-50 {vehicleId === vehicle.id ? 'bg-brand-50 ring-1 ring-brand-200' : ''}">
								<input type="radio" name="vehicle" value={vehicle.id} bind:group={vehicleId} class="size-4 text-brand-600" />
								<span class="min-w-0 flex-1">
									<span class="block text-[12.5px] font-medium text-navy-900">{vehicle.registrationNumber} · {vehicle.make} {vehicle.model}</span>
									<span class="block text-[11px] text-navy-500">
										{VEHICLE_TYPE_LABEL[vehicle.type]} · {vehicle.capacityKg} kg
										{#if vehicle.capacityVolume}· {vehicle.capacityVolume} m³{/if}
									</span>
								</span>
							</label>
						{/each}
					</div>
				{/if}
			</div>
		{:else}
			<Alert tone="warning">Choose a valid window to check eligible drivers and vehicles.</Alert>
		{/if}

		{#if selectedDriver && selectedVehicle}
			<div class="rounded-lg bg-brand-50 px-3.5 py-2.5 text-[12px] text-brand-900 ring-1 ring-brand-100">
				Will assign <span class="font-semibold">{selectedDriver.firstName} {selectedDriver.lastName}</span>
				with <span class="font-semibold">{selectedVehicle.registrationNumber}</span>
				for {formatDateTime(startIso)} → {formatDateTime(endIso)}.
				{#if selectedVehicle.capacityKg}
					<span class="text-brand-700">Vehicle capacity {selectedVehicle.capacityKg} kg.</span>
				{/if}
			</div>
		{/if}

		{#if reassigning}
			<Field label="Reason for reassignment" required htmlFor="assign-reason">
				<Input id="assign-reason" bind:value={reason} placeholder="Driver unavailable, vehicle maintenance…" disabled={save.isPending} />
			</Field>
		{/if}

		{#if error}<ErrorState {error} />{/if}
	</form>
</Modal>
