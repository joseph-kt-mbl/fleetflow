<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { page } from '$app/state';
	import { toast } from 'svelte-sonner';
	import {
		archiveAddress,
		archiveCustomer,
		createAddress,
		createContact,
		deleteContact,
		getAddresses,
		getContacts,
		getCustomer,
		getShipments,
		updateAddress,
		updateContact,
		updateCustomer
	} from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		ADDRESS_PURPOSE_LABEL,
		can,
		type Address,
		type AddressPurpose,
		type Contact
	} from '#lib/contract';
	import { formatDate, formatShort } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import StatusPill from '#lib/components/ui/StatusPill.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';

	const id = $derived(page.params.id ?? '');
	const queryClient = useQueryClient();
	let tab = $state<'contacts' | 'addresses' | 'shipments'>('contacts');

	const canUpdate = $derived(can(session.role, 'customer:update'));
	const canReadShipments = $derived(can(session.role, 'shipment:read'));

	const customer = createQuery(() => ({
		queryKey: qk.customer(id),
		queryFn: () => getCustomer(id),
		enabled: Boolean(id)
	}));

	const contacts = createQuery(() => ({
		queryKey: qk.contacts(id),
		queryFn: () => getContacts(id),
		enabled: Boolean(id)
	}));

	const addresses = createQuery(() => ({
		queryKey: qk.addresses(id),
		queryFn: () => getAddresses(id),
		enabled: Boolean(id)
	}));

	const shipments = createQuery(() => ({
		queryKey: qk.shipments({ customer: id, size: 100 }),
		queryFn: () => getShipments({ page: 0, size: 100 }),
		enabled: Boolean(id) && canReadShipments
	}));

	const customerShipments = $derived(
		(shipments.data?.content ?? []).filter((s) => s.customerId === id)
	);

	function invalidateCustomer() {
		queryClient.invalidateQueries({ queryKey: ['customer', id] });
		queryClient.invalidateQueries({ queryKey: ['customers'] });
	}

	/* ------------------------------------------------------------- rename */

	let renameOpen = $state(false);
	let name = $state('');
	const rename = createMutation(() => ({
		mutationFn: () => updateCustomer(id, { name: name.trim() }),
		onSuccess: () => {
			toast.success('Customer renamed');
			renameOpen = false;
			invalidateCustomer();
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not rename customer')
	}));

	/* ------------------------------------------------------------ archive */

	let archiveOpen = $state(false);
	const archive = createMutation(() => ({
		mutationFn: () => archiveCustomer(id),
		onSuccess: () => {
			toast.success('Customer archived');
			archiveOpen = false;
			invalidateCustomer();
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not archive customer')
	}));

	/* ------------------------------------------------------------ contacts */

	let contactOpen = $state(false);
	let contactEdit = $state<Contact | null>(null);
	let contactName = $state('');
	let contactJob = $state('');
	let contactEmail = $state('');
	let contactPhone = $state('');
	let contactPrimary = $state(false);
	let contactError = $state<unknown>(null);
	let contactFieldError = $state('');

	function openContact(contact?: Contact) {
		contactEdit = contact ?? null;
		contactName = contact?.name ?? '';
		contactJob = contact?.jobTitle ?? '';
		contactEmail = contact?.email ?? '';
		contactPhone = contact?.phone ?? '';
		contactPrimary = contact?.primary ?? (contacts.data?.length ?? 0) === 0;
		contactFieldError = '';
		contactError = null;
		contactOpen = true;
	}

	const saveContact = createMutation(() => ({
		mutationFn: async () => {
			const body = {
				name: contactName.trim(),
				jobTitle: contactJob.trim() || null,
				email: contactEmail.trim() || null,
				phone: contactPhone.trim() || null,
				primary: contactPrimary
			};
			if (contactEdit) return updateContact(id, contactEdit.id, body);
			return createContact(id, body);
		},
		onSuccess: () => {
			toast.success(contactEdit ? 'Contact updated' : 'Contact added');
			contactOpen = false;
			contactEdit = null;
			queryClient.invalidateQueries({ queryKey: qk.contacts(id) });
			invalidateCustomer();
		},
		onError: (err) => (contactError = err)
	}));

	function saveContactRun() {
		contactError = null;
		if (!contactName.trim()) {
			contactFieldError = 'Enter the contact name.';
			return;
		}
		contactFieldError = '';
		saveContact.mutate();
	}

	let deleteTarget = $state<Contact | null>(null);
	let deleteOpen = $state(false);
	const removeContact = createMutation(() => ({
		mutationFn: () => deleteContact(id, deleteTarget!.id),
		onSuccess: () => {
			toast.success('Contact removed');
			deleteOpen = false;
			deleteTarget = null;
			queryClient.invalidateQueries({ queryKey: qk.contacts(id) });
			invalidateCustomer();
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not remove contact')
	}));

	/* ------------------------------------------------------------ addresses */

	let addressOpen = $state(false);
	let addressEdit = $state<Address | null>(null);
	let addressLabel = $state('');
	let addressPurpose = $state<AddressPurpose>('BOTH');
	let addressStreet = $state('');
	let addressCity = $state('');
	let addressCountry = $state('');
	let addressFieldError = $state('');
	let addressError = $state<unknown>(null);

	function openAddress(address?: Address) {
		addressEdit = address ?? null;
		addressLabel = address?.label ?? '';
		addressPurpose = address?.purpose ?? 'BOTH';
		addressStreet = address?.address ?? '';
		addressCity = address?.city ?? '';
		addressCountry = address?.country ?? '';
		addressFieldError = '';
		addressError = null;
		addressOpen = true;
	}

	const saveAddress = createMutation(() => ({
		mutationFn: async () => {
			const body = {
				label: addressLabel.trim(),
				purpose: addressPurpose,
				address: addressStreet.trim(),
				city: addressCity.trim(),
				country: addressCountry.trim()
			};
			if (addressEdit) return updateAddress(id, addressEdit.id, body);
			return createAddress(id, body);
		},
		onSuccess: () => {
			toast.success(addressEdit ? 'Address updated' : 'Address saved');
			addressOpen = false;
			addressEdit = null;
			queryClient.invalidateQueries({ queryKey: qk.addresses(id) });
		},
		onError: (err) => (addressError = err)
	}));

	function saveAddressRun() {
		addressError = null;
		if (!addressLabel.trim() || !addressStreet.trim() || !addressCity.trim() || !addressCountry.trim()) {
			addressFieldError = 'Label, street, city and country are all required.';
			return;
		}
		addressFieldError = '';
		saveAddress.mutate();
	}

	let archiveAddressTarget = $state<Address | null>(null);
	let archiveAddressOpen = $state(false);
	const archiveAddressMutation = createMutation(() => ({
		mutationFn: () => archiveAddress(id, archiveAddressTarget!.id),
		onSuccess: () => {
			toast.success('Address archived');
			archiveAddressOpen = false;
			archiveAddressTarget = null;
			queryClient.invalidateQueries({ queryKey: qk.addresses(id) });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not archive address')
	}));
</script>

<svelte:head>
	<title>{customer.data?.name ?? 'Customer'} · FleetFlow</title>
</svelte:head>

{#if customer.isPending}
	<Skeleton rows={8} />
{:else if customer.isError}
	<PageHeader title="Customer" back={{ href: '/app/customers', label: 'Customers' }} />
	<ErrorState error={customer.error} retry={() => customer.refetch()} />
{:else if customer.data}
	{@const c = customer.data}
	<PageHeader
		title={c.name}
		eyebrow="Customer"
		description={`Added ${formatDate(c.createdAt)} · ${c.contacts?.length ?? 0} contact${(c.contacts?.length ?? 0) === 1 ? '' : 's'}`}
		back={{ href: '/app/customers', label: 'Customers' }}
	>
		<Badge tone={c.status === 'ACTIVE' ? 'success' : 'neutral'} label={c.status === 'ACTIVE' ? 'Active' : 'Archived'} />
		{#if canUpdate}
			<Button variant="secondary" size="sm" onclick={() => { name = c.name; renameOpen = true; }}>
				<Icon name="pencil" size={14} /> Rename
			</Button>
			{#if c.status === 'ACTIVE'}
				<Button variant="danger-soft" size="sm" onclick={() => (archiveOpen = true)}>
					<Icon name="archive" size={14} /> Archive
				</Button>
			{/if}
		{/if}
	</PageHeader>

	{#if c.status === 'ARCHIVED'}
		<div class="mb-4">
			<Alert tone="neutral" title="This customer is archived">
				Existing shipments stay available, but the customer is excluded from active pickers.
			</Alert>
		</div>
	{/if}

	<div class="mb-5 flex gap-1 border-b border-navy-200">
		{#each [{ key: 'contacts', label: `Contacts (${contacts.data?.length ?? 0})` }, { key: 'addresses', label: `Addresses (${addresses.data?.length ?? 0})` }, ...(canReadShipments ? [{ key: 'shipments', label: 'Shipments' }] : [])] as item (item.key)}
			<button
				type="button"
				class="-mb-px border-b-2 px-3 py-2 text-[12.5px] font-medium transition-colors {tab === item.key ? 'border-brand-600 text-navy-900' : 'border-transparent text-navy-500 hover:text-navy-800'}"
				onclick={() => (tab = item.key as typeof tab)}
			>
				{item.label}
			</button>
		{/each}
	</div>

	{#if tab === 'contacts'}
		<Card
			title="Contacts"
			description="People we coordinate with at this customer"
			padded={false}
		>
			{#if canUpdate}
				<div class="flex justify-end border-b border-navy-100 px-4 py-2.5">
					<Button size="sm" onclick={() => openContact()}>
						<Icon name="plus" size={14} /> Add contact
					</Button>
				</div>
			{/if}
			{#if contacts.isPending}
				<div class="p-5"><Skeleton rows={4} /></div>
			{:else if contacts.isError}
				<div class="p-5"><ErrorState error={contacts.error} retry={() => contacts.refetch()} /></div>
			{:else if (contacts.data?.length ?? 0) === 0}
				<EmptyState icon="user" title="No additional contacts" description="The primary contact from registration is listed on the customer record." />
			{:else}
				<div class="table-wrap">
					<table class="table">
						<thead>
							<tr>
								<th>Name</th>
								<th>Role</th>
								<th>Email</th>
								<th>Phone</th>
								<th>Primary</th>
								<th class="text-right">Actions</th>
							</tr>
						</thead>
						<tbody>
							{#each contacts.data ?? [] as contact (contact.id)}
								<tr>
									<td class="text-[12.5px] font-medium text-navy-900">{contact.name}</td>
									<td class="text-[12px] text-navy-500">{contact.jobTitle ?? '—'}</td>
									<td class="text-[12px] text-navy-600">
										{#if contact.email}<a href={`mailto:${contact.email}`} class="hover:underline">{contact.email}</a>{:else}—{/if}
									</td>
									<td class="text-[12px] text-navy-600">{contact.phone ?? '—'}</td>
									<td>{#if contact.primary}<Badge tone="brand" label="Primary" />{:else}<span class="text-[12px] text-navy-400">—</span>{/if}</td>
									<td class="text-right">
										{#if canUpdate}
											<div class="flex justify-end gap-1.5">
												<Button variant="secondary" size="sm" onclick={() => openContact(contact)}>
													<Icon name="pencil" size={13} /> Edit
												</Button>
												<Button
													variant="danger-soft"
													size="sm"
													onclick={() => { deleteTarget = contact; deleteOpen = true; }}
												>
													<Icon name="x" size={13} />
												</Button>
											</div>
										{/if}
									</td>
								</tr>
							{/each}
						</tbody>
					</table>
				</div>
			{/if}
		</Card>
	{:else if tab === 'addresses'}
		<Card title="Saved addresses" description="Used when creating shipments — shipments keep a snapshot" padded={false}>
			{#if canUpdate}
				<div class="flex justify-end border-b border-navy-100 px-4 py-2.5">
					<Button size="sm" onclick={() => openAddress()}>
						<Icon name="plus" size={14} /> Add address
					</Button>
				</div>
			{/if}
			{#if addresses.isPending}
				<div class="p-5"><Skeleton rows={4} /></div>
			{:else if addresses.isError}
				<div class="p-5"><ErrorState error={addresses.error} retry={() => addresses.refetch()} /></div>
			{:else if (addresses.data?.length ?? 0) === 0}
				<EmptyState
					icon="mapPin"
					title="No saved addresses"
					description="Add addresses to speed up shipment creation. Manual routes still work without them."
				/>
			{:else}
				<div class="table-wrap">
					<table class="table">
						<thead>
							<tr>
								<th>Label</th>
								<th>Purpose</th>
								<th>Address</th>
								<th>City</th>
								<th>Country</th>
								<th class="text-right">Actions</th>
							</tr>
						</thead>
						<tbody>
							{#each addresses.data ?? [] as address (address.id)}
								<tr>
									<td class="text-[12.5px] font-medium text-navy-900">{address.label}</td>
									<td><Badge tone={address.purpose === 'BOTH' ? 'indigo' : address.purpose === 'PICKUP' ? 'brand' : 'neutral'} label={ADDRESS_PURPOSE_LABEL[address.purpose]} /></td>
									<td class="max-w-48 truncate text-[12px] text-navy-600">{address.address}</td>
									<td class="text-[12px] text-navy-600">{address.city}</td>
									<td class="text-[12px] text-navy-600">{address.country}</td>
									<td class="text-right">
										{#if canUpdate}
											<div class="flex justify-end gap-1.5">
												<Button variant="secondary" size="sm" onclick={() => openAddress(address)}>
													<Icon name="pencil" size={13} /> Edit
												</Button>
												<Button
													variant="danger-soft"
													size="sm"
													onclick={() => { archiveAddressTarget = address; archiveAddressOpen = true; }}
												>
													<Icon name="archive" size={13} />
												</Button>
											</div>
										{/if}
									</td>
								</tr>
							{/each}
						</tbody>
					</table>
				</div>
			{/if}
		</Card>
	{:else}
		<Card title="Shipments" description="Most recent 100 shipments for this customer" padded={false}>
			{#if shipments.isPending}
				<div class="p-5"><Skeleton rows={4} /></div>
			{:else if shipments.isError}
				<div class="p-5"><ErrorState error={shipments.error} retry={() => shipments.refetch()} /></div>
			{:else if customerShipments.length === 0}
				<EmptyState
					icon="package"
					title="No shipments yet"
					description="Shipments created for this customer will appear here."
				>
					{#snippet action()}
						<Button href="/app/shipments/new" size="sm">Create a shipment</Button>
					{/snippet}
				</EmptyState>
			{:else}
				<div class="table-wrap">
					<table class="table">
						<thead>
							<tr>
								<th>Reference</th>
								<th>Route</th>
								<th>Status</th>
								<th>Pickup</th>
								<th>Delivery by</th>
							</tr>
						</thead>
						<tbody>
							{#each customerShipments as shipment (shipment.id)}
								<tr>
									<td><a href={`/app/shipments/${shipment.id}`} class="mono text-[12px]">{shipment.reference}</a></td>
									<td class="max-w-56 truncate text-[12.5px]">{shipment.pickup.city} → {shipment.destination.city}</td>
									<td><StatusPill kind="shipment" value={shipment.status} /></td>
									<td class="whitespace-nowrap text-[12px] text-navy-500">{formatShort(shipment.requestedPickupAt)}</td>
									<td class="whitespace-nowrap text-[12px] text-navy-500">{formatShort(shipment.requestedDeliveryBy)}</td>
								</tr>
							{/each}
						</tbody>
					</table>
				</div>
			{/if}
		</Card>
	{/if}

	<!-- rename -->
	<Modal bind:open={renameOpen} title="Rename customer" size="sm">
		<Field label="Company name" required htmlFor="rename-customer">
			<Input id="rename-customer" bind:value={name} disabled={rename.isPending} />
		</Field>
		{#snippet footer()}
			<Button variant="secondary" onclick={() => (renameOpen = false)}>Cancel</Button>
			<Button
				loading={rename.isPending}
				disabled={rename.isPending || !name.trim() || name.trim() === c.name}
				onclick={() => rename.mutate()}
			>
				Save name
			</Button>
		{/snippet}
	</Modal>

	<!-- archive customer -->
	<Modal bind:open={archiveOpen} title="Archive this customer?" description={c.name} size="sm">
		<Alert tone="warning">The customer is hidden from active pickers. Existing records are retained.</Alert>
		{#snippet footer()}
			<Button variant="secondary" onclick={() => (archiveOpen = false)}>Keep active</Button>
			<Button variant="danger" loading={archive.isPending} disabled={archive.isPending} onclick={() => archive.mutate()}>
				Archive customer
			</Button>
		{/snippet}
	</Modal>

	<!-- contact form -->
	<Modal
		bind:open={contactOpen}
		title={contactEdit ? 'Edit contact' : 'Add contact'}
		description={c.name}
		size="md"
	>
		<div class="space-y-4">
			<Field label="Name" required error={contactFieldError} htmlFor="contact-name">
				<Input id="contact-name" bind:value={contactName} disabled={saveContact.isPending} />
			</Field>
			<div class="grid gap-4 sm:grid-cols-2">
				<Field label="Job title" hint="Optional" htmlFor="contact-job">
					<Input id="contact-job" bind:value={contactJob} disabled={saveContact.isPending} />
				</Field>
				<Field label="Email" hint="Optional" htmlFor="contact-email">
					<Input id="contact-email" type="email" bind:value={contactEmail} disabled={saveContact.isPending} />
				</Field>
				<Field label="Phone" hint="Optional" htmlFor="contact-phone">
					<Input id="contact-phone" type="tel" bind:value={contactPhone} disabled={saveContact.isPending} />
				</Field>
			</div>
			<label class="flex items-center gap-2.5 text-[13px] text-navy-600">
				<input type="checkbox" bind:checked={contactPrimary} class="size-4 rounded border-navy-300 text-brand-600" />
				Primary contact
			</label>
			{#if contactError}<ErrorState error={contactError} />{/if}
		</div>
		{#snippet footer()}
			<Button variant="secondary" onclick={() => (contactOpen = false)}>Cancel</Button>
			<Button onclick={saveContactRun} loading={saveContact.isPending} disabled={saveContact.isPending}>
				{contactEdit ? 'Save contact' : 'Add contact'}
			</Button>
		{/snippet}
	</Modal>

	<!-- delete contact -->
	<Modal bind:open={deleteOpen} title="Remove this contact?" description={deleteTarget?.name} size="sm">
		<Alert tone="warning">The contact person is removed permanently. Past shipments are unaffected.</Alert>
		{#snippet footer()}
			<Button variant="secondary" onclick={() => (deleteOpen = false)}>Cancel</Button>
			<Button variant="danger" loading={removeContact.isPending} disabled={removeContact.isPending} onclick={() => removeContact.mutate()}>
				Remove contact
			</Button>
		{/snippet}
	</Modal>

	<!-- address form -->
	<Modal
		bind:open={addressOpen}
		title={addressEdit ? 'Edit saved address' : 'Add saved address'}
		description={c.name}
		size="md"
	>
		<div class="space-y-4">
			<div class="grid gap-4 sm:grid-cols-2">
				<Field label="Label" required htmlFor="address-label">
					<Input id="address-label" bind:value={addressLabel} placeholder="Rotterdam warehouse" disabled={saveAddress.isPending} />
				</Field>
				<Field label="Purpose" required htmlFor="address-purpose">
					<Select
						id="address-purpose"
						bind:value={addressPurpose}
						options={Object.entries(ADDRESS_PURPOSE_LABEL).map(([value, label]) => ({ value, label }))}
						disabled={saveAddress.isPending}
					/>
				</Field>
			</div>
			<Field label="Street address" required htmlFor="address-street">
				<Input id="address-street" bind:value={addressStreet} disabled={saveAddress.isPending} />
			</Field>
			<div class="grid gap-4 sm:grid-cols-2">
				<Field label="City" required htmlFor="address-city">
					<Input id="address-city" bind:value={addressCity} disabled={saveAddress.isPending} />
				</Field>
				<Field label="Country" required htmlFor="address-country">
					<Input id="address-country" bind:value={addressCountry} disabled={saveAddress.isPending} />
				</Field>
			</div>
			{#if addressFieldError}<p class="err">{addressFieldError}</p>{/if}
			{#if addressError}<ErrorState error={addressError} />{/if}
		</div>
		{#snippet footer()}
			<Button variant="secondary" onclick={() => (addressOpen = false)}>Cancel</Button>
			<Button onclick={saveAddressRun} loading={saveAddress.isPending} disabled={saveAddress.isPending}>
				{addressEdit ? 'Save address' : 'Add address'}
			</Button>
		{/snippet}
	</Modal>

	<!-- archive address -->
	<Modal
		bind:open={archiveAddressOpen}
		title="Archive this address?"
		description={archiveAddressTarget?.label}
		size="sm"
	>
		<Alert tone="warning">Archived addresses cannot be picked for new shipments. Shipments keep their snapshot.</Alert>
		{#snippet footer()}
			<Button variant="secondary" onclick={() => (archiveAddressOpen = false)}>Keep address</Button>
			<Button
				variant="danger"
				loading={archiveAddressMutation.isPending}
				disabled={archiveAddressMutation.isPending}
				onclick={() => archiveAddressMutation.mutate()}
			>
				Archive address
			</Button>
		{/snippet}
	</Modal>
{/if}
