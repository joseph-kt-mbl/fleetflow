<script lang="ts">
	import { onMount } from 'svelte';
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { page as pageState } from '$app/state';
	import { goto } from '$app/navigation';
	import { toast } from 'svelte-sonner';
	import { createInvoice, getInvoices, getShipments } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		PAYMENT_STATUS_LABEL,
		PAYMENT_STATUS_TONE,
		can,
		type Invoice,
		type PaymentStatus
	} from '#lib/contract';
	import { formatDateOnly, money, todayInput } from '#lib/utils';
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

	let status = $state<PaymentStatus | ''>('');
	let page = $state(0);
	let search = $state('');
	const size = 20;

	const queryClient = useQueryClient();
	const canIssue = $derived(can(session.role, 'invoice:issue'));
	const canReadShipments = $derived(can(session.role, 'shipment:read'));

	const searching = $derived(search.trim().length > 0);
	const requestSize = $derived(searching ? 100 : size);

	const query = createQuery(() => ({
		queryKey: qk.invoices({ page: searching ? 0 : page, size: requestSize, status: status || null }),
		queryFn: () =>
			getInvoices({
				page: searching ? 0 : page,
				size: requestSize,
				paymentStatus: status ? (status as PaymentStatus) : undefined
			})
	}));

	const shipments = createQuery(() => ({
		queryKey: qk.shipments({ page: 0, size: 100, status: 'DELIVERED' }),
		queryFn: () => getShipments({ page: 0, size: 100, status: 'DELIVERED' }),
		enabled: canReadShipments
	}));

	const shipmentMap = $derived(
		new Map((shipments.data?.content ?? []).map((s) => [s.id, s.reference]))
	);

	const rows = $derived.by(() => {
		const content = query.data?.content ?? [];
		const needle = search.trim().toLowerCase();
		if (!needle) return content;
		return content.filter((invoice) =>
			[
				invoice.invoiceNumber,
				invoice.currency,
				shipmentMap.get(invoice.shipmentId) ?? '',
				invoice.paymentStatus
			]
				.join(' ')
				.toLowerCase()
				.includes(needle)
		);
	});

	let formOpen = $state(false);
	let shipmentId = $state('');
	let amount = $state('');
	let currency = $state('EUR');
	let dueDate = $state('');
	let errors = $state<Record<string, string>>({});
	let serverError = $state<unknown>(null);

	function openCreate(preselect?: string | null) {
		shipmentId = preselect ?? '';
		amount = '';
		currency = 'EUR';
		dueDate = '';
		errors = {};
		serverError = null;
		formOpen = true;
	}

	onMount(() => {
		const preset = pageState.url.searchParams.get('shipment');
		if (preset && canIssue) openCreate(preset);
	});

	const save = createMutation(() => ({
		mutationFn: () =>
			createInvoice({
				shipmentId,
				amount: Number(amount),
				currency: currency.trim().toUpperCase(),
				dueDate: dueDate || null
			}),
		onSuccess: (invoice) => {
			toast.success(`Invoice ${invoice.invoiceNumber} issued`);
			formOpen = false;
			queryClient.invalidateQueries({ queryKey: ['invoices'] });
			goto(`/app/billing/${invoice.id}`);
		},
		onError: (err) => (serverError = err)
	}));

	function runSave() {
		serverError = null;
		const next: Record<string, string> = {};
		if (!shipmentId) next.shipment = 'Choose a delivered shipment.';
		if (!amount || Number(amount) <= 0) next.amount = 'Enter an amount greater than zero.';
		if (!/^[A-Za-z]{3}$/.test(currency.trim())) next.currency = 'Use a three-letter currency code.';
		if (dueDate && dueDate < todayInput()) next.dueDate = 'The due date cannot be in the past.';
		errors = next;
		if (Object.keys(next).length) return;
		save.mutate();
	}

	function submit(event: SubmitEvent) {
		event.preventDefault();
		runSave();
	}

	const totalOutstanding = $derived(
		(query.data?.content ?? [])
			.filter((i) => i.paymentStatus !== 'PAID')
			.reduce((sum, i) => sum + (i.amount - i.paidAmount), 0)
	);
	const outstandingCurrency = $derived(query.data?.content[0]?.currency ?? 'EUR');
</script>

<svelte:head>
	<title>Billing · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Billing"
	description="Invoices are issued per delivered shipment. Amounts are immutable once issued; payments are recorded against them."
>
	<Button variant="secondary" size="sm" onclick={() => query.refetch()} loading={query.isFetching}>
		<Icon name="refresh" size={14} /> Refresh
	</Button>
	{#if canIssue}
		<Button size="sm" onclick={() => openCreate()}>
			<Icon name="plus" size={15} /> Issue invoice
		</Button>
	{/if}
</PageHeader>

<div class="mb-4 grid gap-3 sm:grid-cols-3">
	<div class="card flex items-center gap-3 p-4">
		<span class="flex size-9 items-center justify-center rounded-lg bg-brand-50 text-brand-600">
			<Icon name="receipt" size={17} />
		</span>
		<div>
			<p class="text-[11.5px] text-navy-500">Invoices</p>
			<p class="text-xl font-semibold text-navy-900">{query.data?.totalElements ?? '—'}</p>
		</div>
	</div>
	<div class="card flex items-center gap-3 p-4">
		<span class="flex size-9 items-center justify-center rounded-lg bg-warning-50 text-warning-600">
			<Icon name="clock" size={17} />
		</span>
		<div>
			<p class="text-[11.5px] text-navy-500">Outstanding on this page</p>
			<p class="text-xl font-semibold text-navy-900">{money(totalOutstanding, outstandingCurrency)}</p>
		</div>
	</div>
	<div class="card flex items-center gap-3 p-4">
		<span class="flex size-9 items-center justify-center rounded-lg bg-success-50 text-success-600">
			<Icon name="checkCircle" size={17} />
		</span>
		<div>
			<p class="text-[11.5px] text-navy-500">Paid on this page</p>
			<p class="text-xl font-semibold text-navy-900">
				{query.data?.content.filter((i) => i.paymentStatus === 'PAID').length ?? '—'}
			</p>
		</div>
	</div>
</div>

<Card padded={false}>
	<div class="border-b border-navy-200 px-4 pt-3">
		<Tabs
			bind:value={status}
			items={[
				{ value: '', label: 'All' },
				{ value: 'UNPAID', label: 'Unpaid' },
				{ value: 'PARTIALLY_PAID', label: 'Partially paid' },
				{ value: 'PAID', label: 'Paid' }
			]}
			onchange={() => (page = 0)}
			ariaLabel="Filter invoices by payment status"
		/>
	</div>
	<div class="flex flex-wrap items-center justify-between gap-3 border-b border-navy-100 px-4 py-3">
		<SearchInput bind:value={search} placeholder="Search invoice number or shipment…" class="w-full sm:w-80" />
		<p class="text-[11.5px] text-navy-400">
			{searching ? `Searching ${query.data?.content.length ?? 0} loaded invoices` : `${query.data?.totalElements ?? 0} invoices`}
		</p>
	</div>

	{#if query.isPending}
		<div class="p-5"><Skeleton rows={6} /></div>
	{:else if query.isError}
		<div class="p-5"><ErrorState error={query.error} retry={() => query.refetch()} /></div>
	{:else if rows.length === 0}
		<EmptyState
			icon="receipt"
			title={search || status ? 'No invoices match' : 'No invoices yet'}
			description={search || status
				? 'Clear the filter to see more invoices.'
				: 'Deliver a shipment, then issue its invoice here.'}
		>
			{#snippet action()}
				{#if canIssue && !search && !status}
					<Button size="sm" onclick={() => openCreate()}>Issue an invoice</Button>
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
						<th>Invoice</th>
						<th>Shipment</th>
						<th>Issued</th>
						<th>Due</th>
						<th class="text-right">Amount</th>
						<th class="text-right">Paid</th>
						<th>Status</th>
					</tr>
				</thead>
				<tbody>
					{#each rows as invoice (invoice.id)}
						<tr>
							<td>
								<a href={`/app/billing/${invoice.id}`} class="mono text-[12px] font-medium">{invoice.invoiceNumber}</a>
							</td>
							<td class="text-[12px]">
								{#if canReadShipments}
									<a href={`/app/shipments/${invoice.shipmentId}`} class="text-navy-600 hover:underline">
										{shipmentMap.get(invoice.shipmentId) ?? 'Open shipment'}
									</a>
								{:else}
									<span class="mono text-[11px] text-navy-400">{invoice.shipmentId.slice(0, 8)}…</span>
								{/if}
							</td>
							<td class="whitespace-nowrap text-[12px] text-navy-500">{formatDateOnly(invoice.issueDate)}</td>
							<td class="whitespace-nowrap text-[12px] {invoice.paymentStatus !== 'PAID' && invoice.dueDate < todayInput() ? 'font-semibold text-danger-600' : 'text-navy-500'}">
								{formatDateOnly(invoice.dueDate)}
							</td>
							<td class="whitespace-nowrap text-right text-[12.5px] font-medium text-navy-900">
								{money(invoice.amount, invoice.currency)}
							</td>
							<td class="whitespace-nowrap text-right text-[12.5px] text-navy-600">
								{money(invoice.paidAmount, invoice.currency)}
							</td>
							<td><Badge tone={PAYMENT_STATUS_TONE[invoice.paymentStatus]} label={PAYMENT_STATUS_LABEL[invoice.paymentStatus]} /></td>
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

{#if !canIssue}
	<div class="mt-4">
		<Alert tone="neutral" icon="lock">Your role can read invoices but not issue them or record payments.</Alert>
	</div>
{/if}

<Modal
	bind:open={formOpen}
	title="Issue an invoice"
	description="Only delivered, uninvoiced shipments can be invoiced. The backend enforces one invoice per shipment."
	size="md"
>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (formOpen = false)}>Cancel</Button>
		<Button onclick={runSave} loading={save.isPending} disabled={save.isPending}>Issue invoice</Button>
	{/snippet}
	<form onsubmit={submit} class="space-y-4" novalidate>
		<Field label="Delivered shipment" required error={errors.shipment} htmlFor="invoice-shipment">
			{#if shipments.isPending}
				<div class="h-9 animate-pulse rounded-md bg-navy-100"></div>
			{:else if (shipments.data?.content.length ?? 0) === 0}
				<Alert tone="warning">No delivered shipments are available. Deliver a shipment first.</Alert>
			{:else}
				<Select
					id="invoice-shipment"
					bind:value={shipmentId}
					placeholder="Choose a delivered shipment…"
					options={(shipments.data?.content ?? []).map((s) => ({
						value: s.id,
						label: `${s.reference} · ${s.pickup.city} → ${s.destination.city}`
					}))}
					disabled={save.isPending}
				/>
			{/if}
		</Field>
		<div class="grid gap-4 sm:grid-cols-3">
			<Field label="Amount" required error={errors.amount} htmlFor="invoice-amount" class="sm:col-span-2">
				<Input id="invoice-amount" type="number" min="0.01" step="0.01" bind:value={amount} disabled={save.isPending} />
			</Field>
			<Field label="Currency" required error={errors.currency} htmlFor="invoice-currency">
				<Input id="invoice-currency" bind:value={currency} maxlength={3} disabled={save.isPending} />
			</Field>
		</div>
		<Field label="Due date" hint="Optional — the backend assigns one if omitted" error={errors.dueDate} htmlFor="invoice-due">
			<Input id="invoice-due" type="date" bind:value={dueDate} disabled={save.isPending} />
		</Field>
		{#if serverError}<ErrorState error={serverError} />{/if}
	</form>
</Modal>
