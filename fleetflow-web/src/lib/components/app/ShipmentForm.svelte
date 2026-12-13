<script lang="ts">
	import { untrack } from 'svelte';
	import { createMutation, createQuery } from '@tanstack/svelte-query';
	import { goto } from '$app/navigation';
	import { toast } from 'svelte-sonner';
	import type { Address, Shipment, ShipmentRequest, ShipmentUpdate } from '#lib/contract';
	import { getAddresses, getCustomers, createShipment, updateShipment } from '#lib/data';
	import { qk } from '#lib/queries';
	import { can } from '#lib/contract';
	import { session } from '#lib/session.svelte';
	import { isoFromLocal, localFromIso, localInput } from '#lib/utils';
	import Card from '#lib/components/ui/Card.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import Textarea from '#lib/components/ui/Textarea.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Spinner from '#lib/components/ui/Spinner.svelte';

	let {
		shipment,
		mode = 'create'
	}: { shipment?: Shipment; mode?: 'create' | 'edit' } = $props();

	const editing = untrack(() => mode === 'edit' && Boolean(shipment));
	const initial = untrack(() => shipment);

	let customerId = $state(initial?.customerId ?? '');
	let cargo = $state(initial?.cargoDescription ?? '');
	let weight = $state(initial?.weightKg != null ? String(initial.weightKg) : '');
	let volume = $state(initial?.volume != null ? String(initial.volume) : '');
	let pickupAt = $state(localFromIso(initial?.requestedPickupAt) || localInput(1, 9));
	let deliveryAt = $state(localFromIso(initial?.requestedDeliveryBy) || localInput(2, 17));
	let submitNow = $state(initial ? initial.status !== 'DRAFT' : true);

	let pickupMode = $state<'saved' | 'manual'>(initial?.pickupAddressId ? 'saved' : 'manual');
	let deliveryMode = $state<'saved' | 'manual'>(initial?.destinationAddressId ? 'saved' : 'manual');
	let pickupAddressId = $state(initial?.pickupAddressId ?? '');
	let deliveryAddressId = $state(initial?.destinationAddressId ?? '');

	let pickup = $state({
		address: initial?.pickup.address ?? '',
		city: initial?.pickup.city ?? '',
		country: initial?.pickup.country ?? ''
	});
	let destination = $state({
		address: initial?.destination.address ?? '',
		city: initial?.destination.city ?? '',
		country: initial?.destination.country ?? ''
	});

	let errors = $state<Record<string, string>>({});
	let serverError = $state<unknown>(null);

	const customers = createQuery(() => ({
		queryKey: qk.customers({ page: 0, size: 100 }),
		queryFn: () => getCustomers({ page: 0, size: 100 })
	}));

	const addresses = createQuery(() => ({
		queryKey: qk.addresses(customerId),
		queryFn: () => getAddresses(customerId),
		enabled: Boolean(customerId)
	}));

	const customerOptions = $derived(
		(customers.data?.content ?? []).map((customer) => ({
			value: customer.id,
			label: customer.name
		}))
	);

	function legAddresses(purpose: 'PICKUP' | 'DELIVERY'): Address[] {
		return (addresses.data ?? []).filter(
			(address) => address.active && (address.purpose === purpose || address.purpose === 'BOTH')
		);
	}

	const pickupOptions = $derived(legAddresses('PICKUP').map(toOption));
	const deliveryOptions = $derived(legAddresses('DELIVERY').map(toOption));

	function toOption(address: Address) {
		return { value: address.id, label: `${address.label} — ${address.city}, ${address.country}` };
	}

	function validate(): boolean {
		const next: Record<string, string> = {};
		if (!customerId) next.customer = 'Choose a customer.';
		if (!cargo.trim()) next.cargo = 'Describe the cargo.';
		if (weight && Number(weight) <= 0) next.weight = 'Weight must be greater than zero.';
		if (volume && Number(volume) <= 0) next.volume = 'Volume must be greater than zero.';
		if (!pickupAt) next.pickupAt = 'Choose the requested pickup time.';
		if (!deliveryAt) next.deliveryAt = 'Choose the requested delivery time.';
		if (pickupAt && deliveryAt && new Date(deliveryAt) <= new Date(pickupAt)) {
			next.deliveryAt = 'Delivery must be after pickup.';
		}
		if (pickupMode === 'saved' && !pickupAddressId) next.pickup = 'Choose a saved pickup address.';
		if (pickupMode === 'manual') {
			if (!pickup.address.trim()) next.pickup = 'Enter the pickup address.';
			else if (!pickup.city.trim()) next.pickup = 'Enter the pickup city.';
			else if (!pickup.country.trim()) next.pickup = 'Enter the pickup country.';
		}
		if (deliveryMode === 'saved' && !deliveryAddressId) next.delivery = 'Choose a saved delivery address.';
		if (deliveryMode === 'manual') {
			if (!destination.address.trim()) next.delivery = 'Enter the delivery address.';
			else if (!destination.city.trim()) next.destination = 'Enter the delivery city.';
			else if (!destination.country.trim()) next.destination = 'Enter the delivery country.';
		}
		errors = next;
		return Object.keys(next).length === 0;
	}

	const save = createMutation(() => ({
		mutationFn: async () => {
			const pickupAtIso = isoFromLocal(pickupAt);
			const deliveryAtIso = isoFromLocal(deliveryAt);
			const base: ShipmentRequest = {
				customerId,
				cargoDescription: cargo.trim(),
				weightKg: weight ? Number(weight) : undefined,
				volume: volume ? Number(volume) : undefined,
				requestedPickupAt: pickupAtIso ?? '',
				requestedDeliveryBy: deliveryAtIso ?? '',
				...(pickupMode === 'saved'
					? { pickupAddressId }
					: {
							pickup: {
								address: pickup.address.trim(),
								city: pickup.city.trim(),
								country: pickup.country.trim()
							}
						}),
				...(deliveryMode === 'saved'
					? { destinationAddressId: deliveryAddressId }
					: {
							destination: {
								address: destination.address.trim(),
								city: destination.city.trim(),
								country: destination.country.trim()
							}
						})
			};
			if (editing && shipment) {
				const { customerId: _ignored, ...update } = base;
				return updateShipment(shipment.id, update as ShipmentUpdate);
			}
			return createShipment({ ...base, submit: submitNow });
		},
		onSuccess: (result) => {
			toast.success(editing ? 'Shipment updated' : 'Shipment created');
			goto(`/app/shipments/${result.id}`);
		},
		onError: (err) => {
			serverError = err;
		}
	}));

	function saveSubmit(event: SubmitEvent) {
		event.preventDefault();
		serverError = null;
		if (!validate()) {
			toast.error('Check the highlighted fields');
			return;
		}
		save.mutate();
	}
</script>

<form onsubmit={saveSubmit} novalidate class="space-y-5">
	{#if serverError}
		<ErrorState error={serverError} />
	{/if}

	<Card title="Customer and cargo">
		<div class="grid gap-4 sm:grid-cols-2">
			<Field label="Customer" required error={errors.customer} htmlFor="shipment-customer" class="sm:col-span-2">
				{#if customers.isPending}
					<div class="flex items-center gap-2 text-[13px] text-navy-500"><Spinner size={14} /> Loading customers…</div>
				{:else if customers.isError}
					<ErrorState error={customers.error} compact retry={() => customers.refetch()} />
				{:else if customerOptions.length === 0}
					<Alert tone="warning" title="No customers yet">
						Create a customer first, then come back to create the shipment.
						<a href="/app/customers?new=1" class="font-semibold underline underline-offset-2">Add a customer →</a>
					</Alert>
				{:else}
					<Select
						id="shipment-customer"
						bind:value={customerId}
						options={customerOptions}
						placeholder="Choose a customer…"
						disabled={editing || save.isPending}
					/>
					{#if editing}
						<p class="hint">The customer of an existing shipment cannot be changed.</p>
					{/if}
				{/if}
			</Field>

			<Field label="Cargo description" required error={errors.cargo} htmlFor="shipment-cargo" class="sm:col-span-2">
				<Textarea id="shipment-cargo" bind:value={cargo} rows={2} placeholder="Palletised dry goods, 12 pallets, stackable" disabled={save.isPending} />
			</Field>

			<Field label="Weight (kg)" hint="Optional, must be positive" error={errors.weight} htmlFor="shipment-weight">
				<Input id="shipment-weight" type="number" min="0.01" step="0.01" bind:value={weight} disabled={save.isPending} />
			</Field>
			<Field label="Volume (m³)" hint="Optional, must be positive" error={errors.volume} htmlFor="shipment-volume">
				<Input id="shipment-volume" type="number" min="0.01" step="0.01" bind:value={volume} disabled={save.isPending} />
			</Field>
		</div>
	</Card>

	<Card title="Route and schedule">
		<div class="grid gap-5 lg:grid-cols-2">
			<div class="space-y-3">
				<div class="flex items-center justify-between">
					<h3 class="flex items-center gap-1.5 text-[13px] font-semibold text-navy-900">
						<Icon name="mapPin" size={15} class="text-brand-600" /> Pickup
					</h3>
					<div class="flex rounded-md border border-navy-200 p-0.5">
						<button type="button" class="rounded px-2 py-1 text-[11px] font-semibold {pickupMode === 'saved' ? 'bg-navy-900 text-white' : 'text-navy-500'}" onclick={() => (pickupMode = 'saved')} disabled={!customerId}>
							Saved
						</button>
						<button type="button" class="rounded px-2 py-1 text-[11px] font-semibold {pickupMode === 'manual' ? 'bg-navy-900 text-white' : 'text-navy-500'}" onclick={() => (pickupMode = 'manual')}>
							Manual
						</button>
					</div>
				</div>
				{#if errors.pickup}<p class="err">{errors.pickup}</p>{/if}
				{#if pickupMode === 'saved'}
					{#if !customerId}
						<Alert tone="neutral">Choose a customer to load saved addresses.</Alert>
					{:else if addresses.isPending}
						<div class="flex items-center gap-2 text-[12.5px] text-navy-500"><Spinner size={14} /> Loading addresses…</div>
					{:else if pickupOptions.length === 0}
						<Alert tone="neutral" title="No saved pickup addresses">
							Switch to manual entry, or add addresses on the customer record.
						</Alert>
					{:else}
						<Field label="Pickup address" htmlFor="pickup-address-select">
							<Select id="pickup-address-select" bind:value={pickupAddressId} options={pickupOptions} placeholder="Choose pickup address…" disabled={save.isPending} />
						</Field>
					{/if}
				{:else}
					<div class="space-y-3">
						<Field label="Street address" required htmlFor="pickup-street">
							<Input id="pickup-street" bind:value={pickup.address} placeholder="Waalkade 12" disabled={save.isPending} />
						</Field>
						<div class="grid grid-cols-2 gap-3">
							<Field label="City" required htmlFor="pickup-city">
								<Input id="pickup-city" bind:value={pickup.city} placeholder="Rotterdam" disabled={save.isPending} />
							</Field>
							<Field label="Country" required htmlFor="pickup-country">
								<Input id="pickup-country" bind:value={pickup.country} placeholder="Netherlands" disabled={save.isPending} />
							</Field>
						</div>
					</div>
				{/if}
				<Field label="Requested pickup" required error={errors.pickupAt} htmlFor="pickup-at">
					<Input id="pickup-at" type="datetime-local" bind:value={pickupAt} disabled={save.isPending} />
				</Field>
			</div>

			<div class="space-y-3">
				<div class="flex items-center justify-between">
					<h3 class="flex items-center gap-1.5 text-[13px] font-semibold text-navy-900">
						<Icon name="flag" size={15} class="text-indigo-600" /> Destination
					</h3>
					<div class="flex rounded-md border border-navy-200 p-0.5">
						<button type="button" class="rounded px-2 py-1 text-[11px] font-semibold {deliveryMode === 'saved' ? 'bg-navy-900 text-white' : 'text-navy-500'}" onclick={() => (deliveryMode = 'saved')} disabled={!customerId}>
							Saved
						</button>
						<button type="button" class="rounded px-2 py-1 text-[11px] font-semibold {deliveryMode === 'manual' ? 'bg-navy-900 text-white' : 'text-navy-500'}" onclick={() => (deliveryMode = 'manual')}>
							Manual
						</button>
					</div>
				</div>
				{#if errors.delivery}<p class="err">{errors.delivery}</p>{/if}
				{#if deliveryMode === 'saved'}
					{#if !customerId}
						<Alert tone="neutral">Choose a customer to load saved addresses.</Alert>
					{:else if addresses.isPending}
						<div class="flex items-center gap-2 text-[12.5px] text-navy-500"><Spinner size={14} /> Loading addresses…</div>
					{:else if deliveryOptions.length === 0}
						<Alert tone="neutral" title="No saved delivery addresses">
							Switch to manual entry, or add addresses on the customer record.
						</Alert>
					{:else}
						<Field label="Delivery address" htmlFor="delivery-address-select">
							<Select id="delivery-address-select" bind:value={deliveryAddressId} options={deliveryOptions} placeholder="Choose delivery address…" disabled={save.isPending} />
						</Field>
					{/if}
				{:else}
					<div class="space-y-3">
						<Field label="Street address" required htmlFor="delivery-street">
							<Input id="delivery-street" bind:value={destination.address} placeholder="Stationsplein 1" disabled={save.isPending} />
						</Field>
						<div class="grid grid-cols-2 gap-3">
							<Field label="City" required htmlFor="delivery-city">
								<Input id="delivery-city" bind:value={destination.city} placeholder="Utrecht" disabled={save.isPending} />
							</Field>
							<Field label="Country" required htmlFor="delivery-country">
								<Input id="delivery-country" bind:value={destination.country} placeholder="Netherlands" disabled={save.isPending} />
							</Field>
						</div>
					</div>
				{/if}
				<Field label="Requested delivery by" required error={errors.deliveryAt} htmlFor="delivery-at">
					<Input id="delivery-at" type="datetime-local" bind:value={deliveryAt} disabled={save.isPending} />
				</Field>
			</div>
		</div>
	</Card>

	{#if !editing}
		<label class="flex items-start gap-2.5 rounded-lg border border-navy-200 bg-white px-4 py-3">
			<input type="checkbox" bind:checked={submitNow} class="mt-0.5 size-4 rounded border-navy-300 text-brand-600" />
			<span class="text-[13px] leading-relaxed text-navy-600">
				<span class="font-medium text-navy-900">Submit for dispatch now</span><br />
				Unchecked saves the shipment as a draft you can review before it enters the dispatch queue.
			</span>
		</label>
	{/if}

	<div class="flex flex-wrap items-center justify-end gap-2">
		<Button href={shipment ? `/app/shipments/${shipment.id}` : '/app/shipments'} variant="secondary">Cancel</Button>
		<Button type="submit" loading={save.isPending} disabled={save.isPending || !can(session.role, editing ? 'shipment:update' : 'shipment:create')}>
			<Icon name="check" size={15} />
			{editing ? 'Save changes' : submitNow ? 'Create and submit' : 'Save draft'}
		</Button>
	</div>
</form>
