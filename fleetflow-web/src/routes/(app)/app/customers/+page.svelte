<script lang="ts">
	import { onMount } from 'svelte';
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { page as pageState } from '$app/state';
	import { toast } from 'svelte-sonner';
	import { archiveCustomer, createCustomer, getCustomers, updateCustomer } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import { can, type Customer, type CustomerStatus } from '#lib/contract';
	import { formatDate } from '#lib/utils';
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
	import Alert from '#lib/components/ui/Alert.svelte';

	let status = $state<CustomerStatus | ''>('');
	let page = $state(0);
	let search = $state('');
	const size = 20;

	const queryClient = useQueryClient();
	const canCreate = $derived(can(session.role, 'customer:create'));
	const canUpdate = $derived(can(session.role, 'customer:update'));

	const searching = $derived(search.trim().length > 0);
	const requestSize = $derived(searching ? 100 : size);

	const query = createQuery(() => ({
		queryKey: qk.customers({ page: searching ? 0 : page, size: requestSize, status: status || null }),
		queryFn: () =>
			getCustomers({
				page: searching ? 0 : page,
				size: requestSize,
				status: status || undefined
			})
	}));

	const rows = $derived.by(() => {
		const content = query.data?.content ?? [];
		const needle = search.trim().toLowerCase();
		if (!needle) return content;
		return content.filter((c) =>
			[
				c.name,
				...(c.contacts ?? []).flatMap((k) => [k.name, k.email ?? '', k.phone ?? ''])
			]
				.join(' ')
				.toLowerCase()
				.includes(needle)
		);
	});

	let formOpen = $state(false);
	let editTarget = $state<Customer | null>(null);
	let name = $state('');
	let contactName = $state('');
	let jobTitle = $state('');
	let email = $state('');
	let phone = $state('');
	let errors = $state<Record<string, string>>({});
	let serverError = $state<unknown>(null);

	let archiveTarget = $state<Customer | null>(null);
	let archiveOpen = $state(false);

	function openCreate() {
		editTarget = null;
		name = '';
		contactName = '';
		jobTitle = '';
		email = '';
		phone = '';
		errors = {};
		serverError = null;
		formOpen = true;
	}

	function openEdit(customer: Customer) {
		editTarget = customer;
		name = customer.name;
		errors = {};
		serverError = null;
		formOpen = true;
	}

	// Deep link from empty states: /app/customers?new=1
	onMount(() => {
		if (canCreate && pageState.url.searchParams.get('new') === '1') openCreate();
	});

	const save = createMutation(() => ({
		mutationFn: async () => {
			if (editTarget) return updateCustomer(editTarget.id, { name: name.trim() });
			return createCustomer({
				name: name.trim(),
				contactName: contactName.trim(),
				jobTitle: jobTitle.trim() || null,
				email: email.trim() || null,
				phone: phone.trim() || null
			});
		},
		onSuccess: () => {
			toast.success(editTarget ? 'Customer updated' : 'Customer added');
			formOpen = false;
			queryClient.invalidateQueries({ queryKey: ['customers'] });
			queryClient.invalidateQueries({ queryKey: ['customer'] });
		},
		onError: (err) => (serverError = err)
	}));

	function runSave() {
		serverError = null;
		const next: Record<string, string> = {};
		if (!name.trim()) next.name = 'Enter the company name.';
		if (!editTarget && !contactName.trim()) next.contactName = 'Enter the primary contact name.';
		errors = next;
		if (Object.keys(next).length) return;
		save.mutate();
	}

	function submit(event: SubmitEvent) {
		event.preventDefault();
		runSave();
	}

	const archive = createMutation(() => ({
		mutationFn: () => archiveCustomer(archiveTarget!.id),
		onSuccess: () => {
			toast.success('Customer archived');
			archiveOpen = false;
			archiveTarget = null;
			queryClient.invalidateQueries({ queryKey: ['customers'] });
			queryClient.invalidateQueries({ queryKey: ['customer'] });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not archive customer')
	}));
</script>

<svelte:head>
	<title>Customers · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Customers"
	description="The companies you move freight for. Contacts and saved addresses live on each customer record."
>
	<Button variant="secondary" size="sm" onclick={() => query.refetch()} loading={query.isFetching}>
		<Icon name="refresh" size={14} /> Refresh
	</Button>
	{#if canCreate}
		<Button size="sm" onclick={openCreate}>
			<Icon name="plus" size={15} /> Add customer
		</Button>
	{/if}
</PageHeader>

<Card padded={false}>
	<div class="border-b border-navy-200 px-4 pt-3">
		<Tabs
			bind:value={status}
			items={[
				{ value: '', label: 'All' },
				{ value: 'ACTIVE', label: 'Active' },
				{ value: 'ARCHIVED', label: 'Archived' }
			]}
			onchange={() => (page = 0)}
			ariaLabel="Filter customers by status"
		/>
	</div>
	<div class="flex flex-wrap items-center justify-between gap-3 border-b border-navy-100 px-4 py-3">
		<SearchInput bind:value={search} placeholder="Search customer or contact…" class="w-full sm:w-80" />
		<p class="text-[11.5px] text-navy-400">
			{searching ? `Searching ${query.data?.content.length ?? 0} loaded customers` : `${query.data?.totalElements ?? 0} customers`}
		</p>
	</div>

	{#if query.isPending}
		<div class="p-5"><Skeleton rows={6} /></div>
	{:else if query.isError}
		<div class="p-5"><ErrorState error={query.error} retry={() => query.refetch()} /></div>
	{:else if rows.length === 0}
		<EmptyState
			icon="users"
			title={search || status ? 'No customers match' : 'No customers yet'}
			description={search || status
				? 'Clear the filter to see the rest of the customer base.'
				: 'Add your first customer before creating shipments.'}
		>
			{#snippet action()}
				{#if canCreate && !search && !status}
					<Button size="sm" onclick={openCreate}>Add a customer</Button>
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
						<th>Customer</th>
						<th>Primary contact</th>
						<th>Contacts</th>
						<th>Added</th>
						<th>Status</th>
						<th class="text-right">Actions</th>
					</tr>
				</thead>
				<tbody>
					{#each rows as customer (customer.id)}
						{@const primary = (customer.contacts ?? []).find((k) => k.isPrimary) ?? (customer.contacts ?? [])[0]}
						<tr>
							<td>
								<a href={`/app/customers/${customer.id}`} class="text-[12.5px] font-medium text-navy-900 hover:underline">
									{customer.name}
								</a>
							</td>
							<td class="max-w-52">
								{#if primary}
									<p class="truncate text-[12px] text-navy-700">{primary.name}</p>
									<p class="truncate text-[11.5px] text-navy-400">{primary.email ?? primary.phone ?? primary.jobTitle ?? ''}</p>
								{:else}
									<span class="text-[12px] text-navy-400">—</span>
								{/if}
							</td>
							<td class="text-[12px] text-navy-500">{customer.contacts?.length ?? '—'}</td>
							<td class="whitespace-nowrap text-[12px] text-navy-500">{formatDate(customer.createdAt)}</td>
							<td>
								<Badge
									tone={customer.status === 'ACTIVE' ? 'success' : 'neutral'}
									label={customer.status === 'ACTIVE' ? 'Active' : 'Archived'}
								/>
							</td>
							<td class="text-right">
								<div class="flex justify-end gap-1.5">
									<Button href={`/app/customers/${customer.id}`} variant="ghost" size="sm">Open</Button>
									{#if canUpdate && customer.status === 'ACTIVE'}
										<Button variant="secondary" size="sm" onclick={() => openEdit(customer)}>
											<Icon name="pencil" size={13} /> Edit
										</Button>
									{/if}
									{#if canUpdate && customer.status === 'ACTIVE'}
										<Button
											variant="danger-soft"
											size="sm"
											onclick={() => { archiveTarget = customer; archiveOpen = true; }}
										>
											<Icon name="archive" size={13} />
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

{#if !canCreate}
	<div class="mt-4">
		<Alert tone="neutral" icon="lock">Your role can read customers but not create or change them.</Alert>
	</div>
{/if}

<Modal
	bind:open={formOpen}
	title={editTarget ? `Rename ${editTarget.name}` : 'Add a customer'}
	description={editTarget ? 'Only the company name can be changed. Contacts and addresses are managed on the customer record.' : 'The first contact is stored as the primary contact.'}
	size="md"
>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (formOpen = false)}>Cancel</Button>
		<Button onclick={runSave} loading={save.isPending} disabled={save.isPending}>
			{editTarget ? 'Save changes' : 'Add customer'}
		</Button>
	{/snippet}
	<form onsubmit={submit} class="space-y-4" novalidate>
		<Field label="Company name" required error={errors.name} htmlFor="customer-name">
			<Input id="customer-name" bind:value={name} placeholder="Northline Retail" disabled={save.isPending} />
		</Field>
		{#if !editTarget}
			<div class="border-t border-navy-100 pt-4">
				<p class="mb-3 text-[11px] font-semibold tracking-wide text-navy-400 uppercase">Primary contact</p>
				<div class="grid gap-4 sm:grid-cols-2">
					<Field label="Contact name" required error={errors.contactName} htmlFor="customer-contact" class="sm:col-span-2">
						<Input id="customer-contact" bind:value={contactName} placeholder="Sam de Vries" disabled={save.isPending} />
					</Field>
					<Field label="Job title" hint="Optional" htmlFor="customer-job">
						<Input id="customer-job" bind:value={jobTitle} placeholder="Operations manager" disabled={save.isPending} />
					</Field>
					<Field label="Email" hint="Optional" htmlFor="customer-email">
						<Input id="customer-email" type="email" bind:value={email} disabled={save.isPending} />
					</Field>
					<Field label="Phone" hint="Optional" htmlFor="customer-phone">
						<Input id="customer-phone" type="tel" bind:value={phone} disabled={save.isPending} />
					</Field>
				</div>
			</div>
		{/if}
		{#if serverError}<ErrorState error={serverError} />{/if}
	</form>
</Modal>

<Modal
	bind:open={archiveOpen}
	title="Archive this customer?"
	description={archiveTarget?.name}
	size="sm"
>
	<Alert tone="warning" title="Archived customers cannot receive new shipments">
		Existing shipments, invoices and contacts are kept. You can still open the record, but it disappears from
		active pickers.
	</Alert>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (archiveOpen = false)}>Keep active</Button>
		<Button variant="danger" loading={archive.isPending} disabled={archive.isPending} onclick={() => archive.mutate()}>
			Archive customer
		</Button>
	{/snippet}
</Modal>
