<script lang="ts">
	import { createQuery } from '@tanstack/svelte-query';
	import { page } from '$app/state';
	import { getShipment } from '#lib/data';
	import { qk } from '#lib/queries';
	import { can, EDITABLE_STATUSES } from '#lib/contract';
	import { session } from '#lib/session.svelte';
	import ShipmentForm from '#lib/components/app/ShipmentForm.svelte';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';

	const id = $derived(page.params.id ?? '');
	const shipment = createQuery(() => ({
		queryKey: qk.shipment(id),
		queryFn: () => getShipment(id),
		enabled: Boolean(id)
	}));
	const editable = $derived(
		Boolean(shipment.data && EDITABLE_STATUSES.includes(shipment.data.status))
	);
	const allowed = $derived(can(session.role, 'shipment:update'));
</script>

<svelte:head>
	<title>Edit shipment · FleetFlow</title>
</svelte:head>

{#if shipment.isPending}
	<Skeleton rows={8} />
{:else if shipment.isError}
	<PageHeader title="Edit shipment" back={{ href: '/app/shipments', label: 'Shipments' }} />
	<ErrorState error={shipment.error} retry={() => shipment.refetch()} />
{:else if shipment.data}
	<PageHeader
		title={`Edit ${shipment.data.reference}`}
		eyebrow="Shipment"
		description="Changes are validated against the live record. Only draft, pending dispatch and on-hold shipments are editable."
		back={{ href: `/app/shipments/${shipment.data.id}`, label: shipment.data.reference }}
	/>

	{#if !allowed || !editable}
		<Alert tone="warning" title="This shipment can no longer be edited">
			{#if !allowed}
				Your role does not include shipment editing.
			{:else}
				Shipments become read-only once they leave draft, pending dispatch or on hold. Current status:
				<span class="font-semibold">{shipment.data.status.replaceAll('_', ' ').toLowerCase()}</span>.
			{/if}
		</Alert>
		<div class="mt-4">
			<Button href={`/app/shipments/${shipment.data.id}`} variant="secondary">Back to shipment</Button>
		</div>
	{:else}
		<ShipmentForm mode="edit" shipment={shipment.data} />
	{/if}
{/if}
