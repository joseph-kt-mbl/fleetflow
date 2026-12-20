<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { page } from '$app/state';
	import { toast } from 'svelte-sonner';
	import { exportInvoice, getInvoice, getShipment, updatePayment } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		PAYMENT_STATUS_LABEL,
		PAYMENT_STATUS_TONE,
		can,
		type PaymentStatus
	} from '#lib/contract';
	import { download, formatDate, formatDateOnly, money } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Spinner from '#lib/components/ui/Spinner.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';

	const id = $derived(page.params.id ?? '');
	const queryClient = useQueryClient();

	const invoice = createQuery(() => ({
		queryKey: qk.invoice(id),
		queryFn: () => getInvoice(id),
		enabled: Boolean(id)
	}));

	const shipment = createQuery(() => ({
		queryKey: qk.shipment(invoice.data?.shipmentId ?? ''),
		queryFn: () => getShipment(invoice.data!.shipmentId),
		enabled: Boolean(invoice.data?.shipmentId) && can(session.role, 'shipment:read')
	}));

	const canPay = $derived(can(session.role, 'invoice:update_payment'));
	const canExport = $derived(can(session.role, 'invoice:read'));

	let payOpen = $state(false);
	let payStatus = $state<PaymentStatus>('UNPAID');
	let paidAmount = $state('');
	let payError = $state<unknown>(null);
	let payFieldError = $state('');
	let exporting = $state<'pdf' | 'csv' | null>(null);
	let exportOpen = $state(false);

	function openPay() {
		payStatus = invoice.data?.paymentStatus ?? 'UNPAID';
		paidAmount = invoice.data ? String(invoice.data.paidAmount || '') : '';
		payError = null;
		payFieldError = '';
		payOpen = true;
	}

	const pay = createMutation(() => ({
		mutationFn: () =>
			updatePayment(id, {
				paymentStatus: payStatus,
				paidAmount: payStatus === 'PARTIALLY_PAID' ? Number(paidAmount) : undefined
			}),
		onSuccess: (updated) => {
			toast.success(`Payment status set to ${PAYMENT_STATUS_LABEL[updated.paymentStatus].toLowerCase()}`);
			payOpen = false;
			queryClient.invalidateQueries({ queryKey: qk.invoice(id) });
			queryClient.invalidateQueries({ queryKey: ['invoices'] });
		},
		onError: (err) => (payError = err)
	}));

	function runPay() {
		payError = null;
		if (payStatus === 'PARTIALLY_PAID') {
			const total = invoice.data?.amount ?? 0;
			const value = Number(paidAmount);
			if (!paidAmount || Number.isNaN(value) || value <= 0 || value >= total) {
				payFieldError = `Enter an amount greater than 0 and less than ${money(total, invoice.data?.currency)}.`;
				return;
			}
		}
		payFieldError = '';
		pay.mutate();
	}

	async function runExport(format: 'pdf' | 'csv') {
		if (!invoice.data) return;
		exportOpen = false;
		exporting = format;
		try {
			const { blob, filename } = await exportInvoice(invoice.data.id, format);
			download(blob, filename || `invoice-${invoice.data.invoiceNumber}.${format}`);
			toast.success(`Invoice exported as ${format.toUpperCase()}`);
		} catch (err) {
			toast.error(err instanceof Error ? err.message : 'Could not export the invoice');
		} finally {
			exporting = null;
		}
	}

	const balance = $derived(invoice.data ? invoice.data.amount - invoice.data.paidAmount : 0);
</script>

<svelte:head>
	<title>{invoice.data?.invoiceNumber ?? 'Invoice'} · FleetFlow</title>
</svelte:head>

{#if invoice.isPending}
	<Skeleton rows={8} />
{:else if invoice.isError}
	<PageHeader title="Invoice" back={{ href: '/app/billing', label: 'Billing' }} />
	<ErrorState error={invoice.error} retry={() => invoice.refetch()} />
{:else if invoice.data}
	{@const inv = invoice.data}
	<PageHeader
		title={inv.invoiceNumber}
		eyebrow="Invoice"
		description={`Issued ${formatDateOnly(inv.issueDate)} · due ${formatDateOnly(inv.dueDate)}`}
		back={{ href: '/app/billing', label: 'Billing' }}
	>
		<Badge tone={PAYMENT_STATUS_TONE[inv.paymentStatus]} label={PAYMENT_STATUS_LABEL[inv.paymentStatus]} />
		{#if canPay}
			<Button size="sm" onclick={openPay}>
				<Icon name="checkCircle" size={14} /> Record payment
			</Button>
		{/if}
		{#if canExport}
			<div class="relative">
				<button
					type="button"
					class="btn btn-secondary btn-sm"
					aria-haspopup="menu"
					aria-expanded={exportOpen}
					disabled={exporting !== null}
					onclick={() => (exportOpen = !exportOpen)}
				>
					{#if exporting !== null}
						<Spinner />
					{:else}
						<Icon name="download" size={14} />
					{/if}
					Export
					<Icon name="chevronDown" size={12} />
				</button>
				{#if exportOpen}
					<button
						type="button"
						class="fixed inset-0 z-10 cursor-default"
						aria-label="Close export menu"
						onclick={() => (exportOpen = false)}
					></button>
					<div
						class="absolute right-0 z-20 mt-2 w-64 overflow-hidden rounded-xl border border-navy-200 bg-white p-1.5 shadow-pop"
						role="menu"
					>
						<button
							type="button"
							class="flex w-full items-start gap-2.5 rounded-md px-2.5 py-2 text-left hover:bg-navy-50"
							role="menuitem"
							onclick={() => runExport('pdf')}
						>
							<Icon name="file" size={15} class="mt-0.5 shrink-0 text-brand-600" />
							<span>
								<span class="block text-[12.5px] font-semibold text-navy-900">PDF invoice</span>
								<span class="block text-[11px] text-navy-500">
									Print-ready document with totals and contacts
								</span>
							</span>
						</button>
						<button
							type="button"
							class="flex w-full items-start gap-2.5 rounded-md px-2.5 py-2 text-left hover:bg-navy-50"
							role="menuitem"
							onclick={() => runExport('csv')}
						>
							<Icon name="receipt" size={15} class="mt-0.5 shrink-0 text-success-600" />
							<span>
								<span class="block text-[12.5px] font-semibold text-navy-900">CSV data</span>
								<span class="block text-[11px] text-navy-500">
									Spreadsheet-friendly raw values
								</span>
							</span>
						</button>
					</div>
				{/if}
			</div>
		{/if}
	</PageHeader>

	<div class="grid gap-5 lg:grid-cols-3">
		<div class="space-y-5 lg:col-span-2">
			<Card title="Amount">
				<div class="grid gap-4 sm:grid-cols-3">
					<div>
						<p class="text-[11px] font-semibold tracking-wide text-navy-400 uppercase">Total</p>
						<p class="mt-1 text-2xl font-semibold tracking-tight text-navy-900">{money(inv.amount, inv.currency)}</p>
					</div>
					<div>
						<p class="text-[11px] font-semibold tracking-wide text-navy-400 uppercase">Paid</p>
						<p class="mt-1 text-2xl font-semibold tracking-tight text-success-700">{money(inv.paidAmount, inv.currency)}</p>
					</div>
					<div>
						<p class="text-[11px] font-semibold tracking-wide text-navy-400 uppercase">Balance</p>
						<p class="mt-1 text-2xl font-semibold tracking-tight {balance > 0 ? 'text-warning-700' : 'text-navy-900'}">
							{money(balance, inv.currency)}
						</p>
					</div>
				</div>
				{#if inv.paymentStatus !== 'PAID'}
					<div class="mt-5 h-2 w-full overflow-hidden rounded-full bg-navy-100">
						<div
							class="h-full rounded-full bg-success-500"
							style="width: {Math.min(100, Math.round((inv.paidAmount / inv.amount) * 100))}%"
						></div>
					</div>
					<p class="mt-2 text-[11.5px] text-navy-400">
						{Math.round((inv.paidAmount / inv.amount) * 100)}% settled
					</p>
				{/if}
			</Card>

			<Card title="Details">
				<dl class="grid gap-4 text-[12.5px] sm:grid-cols-2">
					<div>
						<dt class="text-navy-500">Invoice number</dt>
						<dd class="mono mt-0.5 font-medium text-navy-900">{inv.invoiceNumber}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Currency</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{inv.currency}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Issue date</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{formatDateOnly(inv.issueDate)}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Due date</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{formatDateOnly(inv.dueDate)}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Created</dt>
						<dd class="mt-0.5 font-medium text-navy-900">{formatDate(inv.createdAt)}</dd>
					</div>
					<div>
						<dt class="text-navy-500">Shipment</dt>
						<dd class="mt-0.5 font-medium text-navy-900">
							{#if can(session.role, 'shipment:read')}
								<a href={`/app/shipments/${inv.shipmentId}`} class="text-brand-700 hover:underline">
									{shipment.data?.reference ?? 'Open shipment'}
								</a>
							{:else}
								<span class="mono text-[11px] text-navy-400">{inv.shipmentId.slice(0, 8)}…</span>
							{/if}
						</dd>
					</div>
				</dl>
			</Card>

			{#if shipment.data}
				<Card title="Shipment snapshot">
					<div class="grid gap-4 text-[12.5px] sm:grid-cols-2">
						<div>
							<p class="text-navy-500">Route</p>
							<p class="mt-0.5 font-medium text-navy-900">
								{shipment.data.pickup.city} → {shipment.data.destination.city}
							</p>
							<p class="text-[11.5px] text-navy-400">
								{shipment.data.pickup.country} → {shipment.data.destination.country}
							</p>
						</div>
						<div>
							<p class="text-navy-500">Delivered</p>
							<p class="mt-0.5 font-medium text-navy-900">
								{shipment.data.deliveredAt ? formatDate(shipment.data.deliveredAt) : '—'}
							</p>
						</div>
						<div class="sm:col-span-2">
							<p class="text-navy-500">Cargo</p>
							<p class="mt-0.5 text-navy-800">{shipment.data.cargoDescription}</p>
						</div>
					</div>
					<Button href={`/app/shipments/${shipment.data.id}`} variant="secondary" size="sm" class="mt-4">
						<Icon name="package" size={14} /> Open shipment
					</Button>
				</Card>
			{/if}
		</div>

		<div class="space-y-5">
			<Card title="Payment">
				<div class="space-y-3 text-[12.5px]">
					<div class="flex items-center justify-between">
						<span class="text-navy-500">Status</span>
						<Badge tone={PAYMENT_STATUS_TONE[inv.paymentStatus]} label={PAYMENT_STATUS_LABEL[inv.paymentStatus]} />
					</div>
					<div class="flex items-center justify-between">
						<span class="text-navy-500">Total</span>
						<span class="font-semibold text-navy-900">{money(inv.amount, inv.currency)}</span>
					</div>
					<div class="flex items-center justify-between">
						<span class="text-navy-500">Paid</span>
						<span class="font-semibold text-navy-900">{money(inv.paidAmount, inv.currency)}</span>
					</div>
					<div class="flex items-center justify-between border-t border-navy-100 pt-3">
						<span class="text-navy-500">Balance</span>
						<span class="font-semibold text-navy-900">{money(balance, inv.currency)}</span>
					</div>
				</div>
				{#if canPay}
					<Button class="mt-4 w-full" variant="secondary" onclick={openPay}>
						<Icon name="pencil" size={14} /> Update payment
					</Button>
				{:else}
					<p class="mt-4 text-[11.5px] text-navy-400">Your role can read invoices but not record payments.</p>
				{/if}
			</Card>

			{#if inv.paymentStatus === 'UNPAID'}
				<Alert tone="warning" title="Payment outstanding">Record a payment once the transfer is confirmed.</Alert>
			{:else if inv.paymentStatus === 'PARTIALLY_PAID'}
				<Alert tone="brand" title="Partially settled">The remaining balance can be recorded with a follow-up payment update.</Alert>
			{:else}
				<Alert tone="success" title="Fully paid">No balance remains on this invoice.</Alert>
			{/if}
		</div>
	</div>

	<Modal bind:open={payOpen} title="Record a payment" description={inv.invoiceNumber} size="sm">
		<div class="space-y-4">
			<Field label="Payment status" required htmlFor="payment-status">
				<Select
					id="payment-status"
					bind:value={payStatus}
					options={Object.entries(PAYMENT_STATUS_LABEL).map(([value, label]) => ({ value, label }))}
					disabled={pay.isPending}
				/>
			</Field>
			{#if payStatus === 'PARTIALLY_PAID'}
				<Field
					label="Amount received"
					hint={`Must be greater than 0 and less than ${money(inv.amount, inv.currency)}`}
					error={payFieldError}
					htmlFor="paid-amount"
				>
					<Input id="paid-amount" type="number" min="0.01" step="0.01" bind:value={paidAmount} disabled={pay.isPending} />
				</Field>
			{:else if payStatus === 'PAID'}
				<Alert tone="success">The invoice is marked fully paid for {money(inv.amount, inv.currency)}.</Alert>
			{:else}
				<Alert tone="neutral">Marking unpaid resets the recorded amount to zero.</Alert>
			{/if}
			{#if payError}<ErrorState error={payError} />{/if}
		</div>
		{#snippet footer()}
			<Button variant="secondary" onclick={() => (payOpen = false)}>Cancel</Button>
			<Button loading={pay.isPending} disabled={pay.isPending} onclick={runPay}>Save payment</Button>
		{/snippet}
	</Modal>
{/if}
