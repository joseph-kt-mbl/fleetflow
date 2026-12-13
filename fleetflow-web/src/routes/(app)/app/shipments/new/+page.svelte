<script lang="ts">
	import { can } from '#lib/contract';
	import { session } from '#lib/session.svelte';
	import ShipmentForm from '#lib/components/app/ShipmentForm.svelte';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';

	const allowed = $derived(can(session.role, 'shipment:create'));
</script>

<svelte:head>
	<title>New shipment · FleetFlow</title>
</svelte:head>

<PageHeader
	title="New shipment"
	eyebrow="Shipments"
	description="Either use one of the customer's saved addresses or enter a one-off route. Addresses are snapshotted onto the shipment."
	back={{ href: '/app/shipments', label: 'Shipments' }}
/>

{#if allowed}
	<ShipmentForm mode="create" />
{:else}
	<Alert tone="danger" title="Your role cannot create shipments">
		Shipment creation belongs to dispatchers, admins and owners. You can still read the shipments you have access
		to.
	</Alert>
	<div class="mt-4">
		<Button href="/app/shipments" variant="secondary">Back to shipments</Button>
	</div>
{/if}
