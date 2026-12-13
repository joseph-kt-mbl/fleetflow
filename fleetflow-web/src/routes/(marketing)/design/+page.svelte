<script lang="ts">
	import Button from '#lib/components/ui/Button.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import Textarea from '#lib/components/ui/Textarea.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import StatCard from '#lib/components/ui/StatCard.svelte';
	import StatusPill from '#lib/components/ui/StatusPill.svelte';
	import Timeline from '#lib/components/ui/Timeline.svelte';
	import ProgressBar from '#lib/components/ui/ProgressBar.svelte';
	import Tabs from '#lib/components/ui/Tabs.svelte';
	import Pagination from '#lib/components/ui/Pagination.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Avatar from '#lib/components/ui/Avatar.svelte';
	import SearchInput from '#lib/components/ui/SearchInput.svelte';
	import type { Tone } from '#lib/contract';

	let tab = $state('overview');
	let search = $state('');
	let page = $state(2);
	let modalOpen = $state(false);
	let fieldValue = $state('SHP-000184');

	const tones: Tone[] = ['neutral', 'brand', 'indigo', 'success', 'warning', 'danger', 'dark'];

	const swatches = [
		{ name: 'navy', label: 'Ink / chrome', classes: ['bg-navy-950', 'bg-navy-800', 'bg-navy-500', 'bg-navy-200', 'bg-navy-50'] },
		{ name: 'brand', label: 'Primary action', classes: ['bg-brand-800', 'bg-brand-600', 'bg-brand-400', 'bg-brand-100', 'bg-brand-50'] },
		{ name: 'success', label: 'Delivered / healthy', classes: ['bg-success-700', 'bg-success-600', 'bg-success-400', 'bg-success-100', 'bg-success-50'] },
		{ name: 'warning', label: 'Attention', classes: ['bg-warning-700', 'bg-warning-500', 'bg-warning-400', 'bg-warning-100', 'bg-warning-50'] },
		{ name: 'danger', label: 'Failure / destructive', classes: ['bg-danger-700', 'bg-danger-600', 'bg-danger-400', 'bg-danger-100', 'bg-danger-50'] }
	];

	const shipments = ['DRAFT', 'PENDING_DISPATCH', 'ASSIGNED', 'PICKED_UP', 'IN_TRANSIT', 'DELIVERED', 'ON_HOLD', 'DELIVERY_FAILED', 'CANCELLED'];
	const assignments = ['PLANNED', 'ACTIVE', 'COMPLETED', 'CANCELLED'];
</script>

<svelte:head>
	<title>Design system · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

<div class="border-b border-navy-200 bg-navy-950 py-12 text-white">
	<div class="mx-auto max-w-7xl px-5 lg:px-8">
		<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-300 uppercase">Dev only</p>
		<h1 class="mt-2 text-3xl font-semibold tracking-[-0.02em] text-white sm:text-4xl">Design system</h1>
		<p class="mt-3 max-w-2xl text-[14px] leading-relaxed text-navy-300">
			The FleetFlow component and token gallery. This page is available in development builds only and is excluded
			from search engines.
		</p>
	</div>
</div>

<div class="mx-auto max-w-7xl space-y-10 px-5 py-10 lg:px-8">
	<section>
		<h2 class="text-[13px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Principles</h2>
		<div class="mt-3 grid gap-3 sm:grid-cols-3">
			{#each [{ icon: 'dashboard', t: 'Calm density', b: 'Compact tables, quiet chrome and one clear primary action per screen.' }, { icon: 'shield', t: 'Truthful states', b: 'Tones map to lifecycle meaning, not decoration. No invented metrics.' }, { icon: 'users', t: 'Role-aware', b: 'The same components render a different surface for dispatch, drivers and finance.' }] as item (item.t)}
				<div class="card flex items-start gap-3 p-4">
					<span class="flex size-9 shrink-0 items-center justify-center rounded-lg bg-brand-50 text-brand-700 ring-1 ring-brand-100">
						<Icon name={item.icon} size={17} />
					</span>
					<div>
						<p class="text-[13px] font-semibold text-navy-900">{item.t}</p>
						<p class="mt-1 text-[12px] leading-relaxed text-navy-500">{item.b}</p>
					</div>
				</div>
			{/each}
		</div>
	</section>

	<section>
		<h2 class="text-[13px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Palette</h2>
		<div class="mt-3 space-y-3">
			{#each swatches as swatch (swatch.name)}
				<div class="card p-4">
					<div class="flex items-center justify-between">
						<p class="text-[12.5px] font-semibold text-navy-900">{swatch.name}</p>
						<p class="text-[11.5px] text-navy-400">{swatch.label}</p>
					</div>
					<div class="mt-3 grid grid-cols-5 gap-2">
						{#each swatch.classes as cls (cls)}
							<div class="flex h-12 items-end rounded-md {cls} p-1.5">
								<span class="mono text-[9px] text-white/80 mix-blend-difference">{cls.replace('bg-', '')}</span>
							</div>
						{/each}
					</div>
				</div>
			{/each}
		</div>
	</section>

	<section>
		<h2 class="text-[13px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Typography</h2>
		<div class="card mt-3 space-y-4 p-6">
			<div>
				<p class="text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Display / 48</p>
				<p class="mt-1 text-4xl leading-tight font-semibold tracking-[-0.03em] text-navy-950">Every shipment. One calm workspace.</p>
			</div>
			<div class="border-t border-navy-100 pt-4">
				<p class="text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Heading / 24</p>
				<p class="mt-1 text-2xl font-semibold tracking-[-0.02em] text-navy-900">Dispatch queue</p>
			</div>
			<div class="border-t border-navy-100 pt-4">
				<p class="text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Body / 14</p>
				<p class="mt-1 max-w-2xl text-[14px] leading-relaxed text-navy-600">
					Eligible drivers and vehicles are evaluated for licence, capacity and time overlap before an assignment is
					created.
				</p>
			</div>
			<div class="border-t border-navy-100 pt-4">
				<p class="text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Mono / 12</p>
				<p class="mono mt-1 text-[12px] text-navy-700">SHP-000184 · AB-123-CD · INV-2026-0007</p>
			</div>
		</div>
	</section>

	<section>
		<h2 class="text-[13px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Buttons and actions</h2>
		<Card class="mt-3">
			<div class="flex flex-wrap items-center gap-2">
				<Button>Primary</Button>
				<Button variant="secondary">Secondary</Button>
				<Button variant="ghost">Ghost</Button>
				<Button variant="dark">Dark</Button>
				<Button variant="danger">Delete</Button>
				<Button variant="danger-soft">Suspend</Button>
				<Button variant="link">Link action</Button>
				<Button loading>Working</Button>
				<Button disabled>Disabled</Button>
			</div>
			<div class="mt-4 flex flex-wrap items-center gap-2 border-t border-navy-100 pt-4">
				<Button size="sm"><Icon name="plus" size={14} /> Small</Button>
				<Button size="md"><Icon name="route" size={15} /> Medium</Button>
				<Button size="lg"><Icon name="arrowRight" size={16} /> Large</Button>
			</div>
		</Card>
	</section>

	<section>
		<h2 class="text-[13px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Status and badges</h2>
		<Card class="mt-3">
			<p class="text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Tones</p>
			<div class="mt-2 flex flex-wrap gap-2">
				{#each tones as tone (tone)}
					<Badge {tone} label={tone} />
				{/each}
			</div>
			<p class="mt-5 text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Shipment lifecycle</p>
			<div class="mt-2 flex flex-wrap gap-2">
				{#each shipments as status (status)}
					<StatusPill kind="shipment" value={status} />
				{/each}
			</div>
			<p class="mt-5 text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Assignments</p>
			<div class="mt-2 flex flex-wrap gap-2">
				{#each assignments as status (status)}
					<StatusPill kind="assignment" value={status} />
				{/each}
			</div>
			<p class="mt-5 text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Payments, fleet, team</p>
			<div class="mt-2 flex flex-wrap gap-2">
				<StatusPill kind="payment" value="UNPAID" />
				<StatusPill kind="payment" value="PARTIALLY_PAID" />
				<StatusPill kind="payment" value="PAID" />
				<StatusPill kind="vehicle" value="AVAILABLE" />
				<StatusPill kind="vehicle" value="MAINTENANCE" />
				<StatusPill kind="driver" value="ACTIVE" />
				<StatusPill kind="driver" value="ON_LEAVE" />
				<StatusPill kind="invitation" value="PENDING" />
				<StatusPill kind="membership" value="SUSPENDED" />
			</div>
		</Card>
	</section>

	<section>
		<h2 class="text-[13px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Forms</h2>
		<Card class="mt-3">
			<div class="grid gap-4 sm:grid-cols-2">
				<Field label="Reference" required hint="Read only in this example" htmlFor="ds-ref">
					<Input id="ds-ref" bind:value={fieldValue} />
				</Field>
				<Field label="Vehicle type" htmlFor="ds-type">
					<Select id="ds-type" bind:value={tab} options={[{ value: 'overview', label: 'Van' }, { value: 'tokens', label: 'Truck' }, { value: 'other', label: 'Trailer' }]} />
				</Field>
				<Field label="Search" htmlFor="ds-search" class="sm:col-span-2">
					<SearchInput bind:value={search} placeholder="Search shipments…" />
				</Field>
				<Field label="Note" hint="Visible to dispatch" htmlFor="ds-note" class="sm:col-span-2">
					<Textarea id="ds-note" rows={3} placeholder="Explain what changed…" />
				</Field>
				<Field label="With error" error="Enter a value greater than zero." htmlFor="ds-error">
					<Input id="ds-error" value="0" />
				</Field>
				<Field label="Disabled" htmlFor="ds-disabled">
					<Input id="ds-disabled" value="Not editable" disabled />
				</Field>
			</div>
		</Card>
	</section>

	<section>
		<h2 class="text-[13px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Alerts</h2>
		<div class="mt-3 grid gap-3 sm:grid-cols-2">
			<Alert tone="brand" title="Dispatch hint">Eligibility is recalculated when the window changes.</Alert>
			<Alert tone="success" title="Delivered">The invoice can now be issued once.</Alert>
			<Alert tone="warning" title="Licence expires soon">Renew before the next planned assignment.</Alert>
			<Alert tone="danger" title="Action blocked">This shipment is not editable in its current state.</Alert>
			<Alert tone="neutral" icon="lock">Your role can read this record but not change it.</Alert>
			<Alert tone="brand" icon="info">Status updates are recorded with your name and note.</Alert>
		</div>
	</section>

	<section>
		<h2 class="text-[13px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Data display</h2>
		<div class="mt-3 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
			<StatCard label="Active shipments" value="18" hint="6 need dispatch" icon="package" tone="brand" />
			<StatCard label="Fleet available" value="9 / 14" hint="64% utilisation" icon="truck" tone="success" />
			<StatCard label="On-time delivery" value="96.4%" hint="Last 30 days" icon="clock" tone="indigo" />
			<StatCard label="Outstanding" value="€12,480" hint="3 unpaid invoices" icon="receipt" tone="warning" />
		</div>

		<div class="mt-4 grid gap-4 lg:grid-cols-2">
			<Card title="Progress and timeline" description="Assignment and status history">
				<div class="space-y-4">
					<ProgressBar value={72} label="Fleet utilisation" tone="brand" />
					<ProgressBar value={40} label="Invoices paid" tone="warning" />
				</div>
				<div class="mt-6 border-t border-navy-100 pt-5">
					<Timeline
						entries={[
							{ title: 'Delivered', at: new Date(Date.now() - 3600_000).toISOString(), note: 'Handed to the customer at the loading bay.', tone: 'success' },
							{ title: 'In transit', at: new Date(Date.now() - 7200_000).toISOString(), note: 'Departed the depot.', tone: 'brand' },
							{ title: 'Assigned', at: new Date(Date.now() - 86400_000).toISOString(), note: 'Alex Meijer · AB-123-CD', tone: 'indigo' }
						]}
					/>
				</div>
			</Card>

			<Card title="Table and tabs" padded={false}>
				<div class="px-4 pt-3">
					<Tabs bind:value={tab} items={[{ value: 'overview', label: 'Overview', count: 3 }, { value: 'tokens', label: 'Tokens', count: 12 }, { value: 'other', label: 'Other' }]} ariaLabel="Design system tabs" />
				</div>
				<div class="table-wrap">
					<table class="table">
						<thead>
							<tr><th>Reference</th><th>Route</th><th>Status</th></tr>
						</thead>
						<tbody>
							<tr>
								<td class="mono text-[12px]">SHP-000184</td>
								<td class="text-[12.5px]">Rotterdam → Utrecht</td>
								<td><StatusPill kind="shipment" value="PENDING_DISPATCH" /></td>
							</tr>
							<tr>
								<td class="mono text-[12px]">SHP-000183</td>
								<td class="text-[12.5px]">Antwerp → Ghent</td>
								<td><StatusPill kind="shipment" value="IN_TRANSIT" /></td>
							</tr>
							<tr>
								<td class="mono text-[12px]">SHP-000181</td>
								<td class="text-[12.5px]">Hamburg → Bremen</td>
								<td><StatusPill kind="shipment" value="DELIVERED" /></td>
							</tr>
						</tbody>
					</table>
				</div>
				<div class="p-4">
					<Pagination page={page} totalPages={8} totalElements={153} size={20} onchange={(p) => (page = p)} />
				</div>
			</Card>
		</div>
	</section>

	<section>
		<h2 class="text-[13px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Surfaces and states</h2>
		<div class="mt-3 grid gap-4 lg:grid-cols-3">
			<Card title="Card with footer">
				<div class="flex items-center gap-3">
					<Avatar name="Alex Meijer" />
					<div>
						<p class="text-[13px] font-semibold text-navy-900">Alex Meijer</p>
						<p class="text-[11.5px] text-navy-400">Driver · ACTIVE</p>
					</div>
				</div>
			</Card>
			<Card padded={false}>
				<EmptyState compact icon="inbox" title="Nothing here yet" description="New work appears here when dispatch assigns it.">
					{#snippet action()}
						<Button size="sm" variant="secondary">Refresh</Button>
					{/snippet}
				</EmptyState>
			</Card>
			<Card title="Loading">
				<Skeleton rows={4} />
				<Button class="mt-4" variant="secondary" size="sm" onclick={() => (modalOpen = true)}>Open modal</Button>
			</Card>
		</div>
	</section>
</div>

<Modal bind:open={modalOpen} title="Confirm this action" description="SHP-000184 · Rotterdam → Utrecht" size="sm">
	<p class="text-[13px] leading-relaxed text-navy-600">
		This is the standard confirmation surface. Use it for destructive actions and irreversible transitions, and keep
		the consequence in plain language.
	</p>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (modalOpen = false)}>Cancel</Button>
		<Button onclick={() => (modalOpen = false)}>Confirm</Button>
	{/snippet}
</Modal>
