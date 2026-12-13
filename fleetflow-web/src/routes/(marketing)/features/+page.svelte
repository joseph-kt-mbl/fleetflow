<script lang="ts">
	import { page } from '$app/state';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';

	const canonical = $derived(`${page.url.origin}${page.url.pathname}`);

	const pillars = [
		{
			icon: 'route',
			title: 'Dispatch, with the constraints visible',
			body: 'The queue lists every shipment waiting for resources. The assign dialog asks the backend which drivers and vehicles are actually eligible for the window, then explains why the others are not.',
			points: ['Licence, capacity and overlap checks', 'Row-locked assignment writes', 'Safe retries and identical-result idempotency']
		},
		{
			icon: 'package',
			title: 'A strict shipment lifecycle',
			body: 'Draft to pending dispatch, assigned, picked up, in transit, delivered. On hold, cancelled and delivery failed are explicit branches — not free-text status notes.',
			points: ['Validated transitions only', 'Full status history with notes', 'Editable only in draft, pending dispatch and on hold']
		},
		{
			icon: 'navigation',
			title: 'Tracking that keeps the story',
			body: 'Every status update records who changed it, when and why. Drivers can attach their last known location; the shipment timeline shows the whole route, not just the current value.',
			points: ['Status and location history', 'Driver-reported progress', 'Timeline visible to dispatch and customers']
		},
		{
			icon: 'receipt',
			title: 'Invoicing with real guardrails',
			body: 'Only delivered shipments can be invoiced, and only once. Payments move between unpaid, partially paid and paid with amount validation, and invoices export as CSV.',
			points: ['One invoice per delivered shipment', 'Partial payments validated in the backend', 'CSV export for finance']
		},
		{
			icon: 'shield',
			title: 'Tenant isolation as an invariant',
			body: 'The workspace is taken from the signed token, never from request input. Suspension and role changes apply on the next request, and cross-tenant access looks like a 404.',
			points: ['JWT-derived tenant context', 'Per-request membership re-check', 'Composite tenant keys in the database']
		},
		{
			icon: 'users',
			title: 'Seven roles that match the work',
			body: 'Owners, company admins, fleet managers, dispatchers, finance managers, drivers and customer users. Navigation and actions are derived from permissions, not scattered checks.',
			points: ['Role-aware navigation', 'Permission-gated actions', 'Drivers get a dedicated work list']
		}
	];

	const matrix = [
		{ capability: 'Create and dispatch shipments', roles: 'Owner, Admin, Dispatcher' },
		{ capability: 'Manage vehicles and drivers', roles: 'Owner, Admin, Fleet manager' },
		{ capability: 'Read customers', roles: 'Owner, Admin, Fleet manager, Dispatcher, Finance' },
		{ capability: 'Issue invoices and record payments', roles: 'Owner, Admin, Finance manager' },
		{ capability: 'Report delivery status', roles: 'Owner, Admin, Dispatcher, Driver' },
		{ capability: 'Read analytics', roles: 'Owner, Admin, Fleet manager, Dispatcher, Finance' },
		{ capability: 'Manage team and invitations', roles: 'Owner, Admin' },
		{ capability: 'Read the audit log', roles: 'Owner, Admin' }
	];

	const jsonLd = $derived(JSON.stringify({
		'@context': 'https://schema.org',
		'@type': 'WebPage',
		name: 'FleetFlow features',
		description:
			'Dispatch with eligibility checks, a strict shipment lifecycle, tracking history, invoicing guardrails and tenant isolation.',
		url: canonical
	}));
</script>

<svelte:head>
	<title>Features · FleetFlow</title>
	<meta
		name="description"
		content="Explore FleetFlow features: constraint-aware dispatch, a strict shipment lifecycle, delivery tracking history, invoicing guardrails, role-based access and tenant isolation."
	/>
	<link rel="canonical" href={canonical} />
	<meta property="og:type" content="website" />
	<meta property="og:title" content="Features · FleetFlow" />
	<meta
		property="og:description"
		content="Constraint-aware dispatch, tracking history, invoicing guardrails and tenant isolation in one operations workspace."
	/>
	<meta property="og:url" content={canonical} />
	{@html `<script type="application/ld+json">${jsonLd}</script>`}
</svelte:head>

<section class="relative overflow-hidden border-b border-navy-200 bg-white">
	<div class="surface-grid pointer-events-none absolute inset-0 opacity-50 mask-fade-b"></div>
	<div class="relative mx-auto max-w-7xl px-5 pt-16 pb-14 lg:px-8 lg:pt-20">
		<div class="max-w-3xl">
			<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Features</p>
			<h1 class="mt-3 text-4xl leading-[1.1] font-semibold tracking-[-0.03em] text-navy-950 sm:text-5xl">
				The operating surface for real delivery days
			</h1>
			<p class="mt-5 max-w-2xl text-[16px] leading-relaxed text-navy-600">
				FleetFlow is not a dashboard bolted onto a spreadsheet. Each screen is backed by a backend rule: who may
				do it, what is eligible, which state comes next and what the audit trail will say.
			</p>
			<div class="mt-7 flex flex-wrap items-center gap-3">
				<Button href="/register" size="lg">
					Create a workspace
					<Icon name="arrowRight" size={16} />
				</Button>
				<Button href="/security" variant="secondary" size="lg">Read the security model</Button>
			</div>
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
	<div class="grid gap-4 md:grid-cols-2">
		{#each pillars as pillar (pillar.title)}
			<article class="card p-6">
				<div class="flex items-start gap-4">
					<div class="flex size-10 shrink-0 items-center justify-center rounded-lg bg-brand-50 text-brand-700 ring-1 ring-brand-100">
						<Icon name={pillar.icon} size={19} />
					</div>
					<div>
						<h2 class="text-[16px] font-semibold text-navy-900">{pillar.title}</h2>
						<p class="mt-2 text-[13.5px] leading-relaxed text-navy-500">{pillar.body}</p>
					</div>
				</div>
				<ul class="mt-4 space-y-2 border-t border-navy-100 pt-4">
					{#each pillar.points as point (point)}
						<li class="flex items-start gap-2 text-[12.5px] text-navy-600">
							<Icon name="check" size={14} class="mt-0.5 shrink-0 text-success-600" />
							<span>{point}</span>
						</li>
					{/each}
				</ul>
			</article>
		{/each}
	</div>
</section>

<section id="roles" class="border-y border-navy-200 bg-navy-50/70">
	<div class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
		<div class="grid gap-10 lg:grid-cols-[0.85fr_1.15fr]">
			<div>
				<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Roles</p>
				<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950">A permission model you can explain</h2>
				<p class="mt-4 text-[14.5px] leading-relaxed text-navy-600">
					Every role maps to a short list of capabilities. The API enforces them, and the UI hides what the role
					cannot do — while still explaining why an action is unavailable.
				</p>
				<div class="mt-5 flex flex-wrap gap-2">
					{#each ['COMPANY_OWNER', 'COMPANY_ADMIN', 'FLEET_MANAGER', 'DISPATCHER', 'FINANCE_MANAGER', 'DRIVER', 'CUSTOMER_USER'] as role (role)}
						<Badge tone="neutral" label={role.replaceAll('_', ' ').toLowerCase()} dot={false} />
					{/each}
				</div>
			</div>
			<div class="card overflow-hidden">
				<table class="table">
					<thead>
						<tr>
							<th>Capability</th>
							<th>Roles</th>
						</tr>
					</thead>
					<tbody>
						{#each matrix as row (row.capability)}
							<tr>
								<td class="text-[12.5px] font-medium text-navy-800">{row.capability}</td>
								<td class="text-[12px] text-navy-500">{row.roles}</td>
							</tr>
						{/each}
					</tbody>
				</table>
			</div>
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
	<div class="grid gap-8 lg:grid-cols-3">
		<div>
			<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Honest scope</p>
			<h2 class="mt-3 text-2xl font-semibold tracking-[-0.02em] text-navy-950">What this build does not pretend to be</h2>
			<p class="mt-3 text-[13.5px] leading-relaxed text-navy-500">
				FleetFlow is a working operations product, not a marketing prototype. It also has a clear boundary:
			</p>
		</div>
		<div class="card p-5">
			<h3 class="text-[13.5px] font-semibold text-navy-900">No fake map or chart layer</h3>
			<p class="mt-2 text-[12.5px] leading-relaxed text-navy-500">
				Analytics come from your tenant's real data. Driver location is shown as recorded coordinates with a map
				link — not a simulated route.
			</p>
		</div>
		<div class="card p-5">
			<h3 class="text-[13.5px] font-semibold text-navy-900">No demo data in your workspace</h3>
			<p class="mt-2 text-[12.5px] leading-relaxed text-navy-500">
				Registering creates an empty company. You add your own fleet, customers and shipments; nothing is seeded
				into your tenant.
			</p>
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 pb-20 lg:px-8">
	<div class="rounded-2xl border border-brand-200 bg-brand-50 px-6 py-10 text-center sm:px-10">
		<h2 class="text-2xl font-semibold tracking-[-0.02em] text-navy-950">See it against your own workflow</h2>
		<p class="mx-auto mt-2 max-w-xl text-[14px] leading-relaxed text-navy-600">
			Start with a free workspace, or talk to us about your fleet size, roles and billing process.
		</p>
		<div class="mt-6 flex flex-wrap justify-center gap-3">
			<Button href="/register" size="lg">Start free</Button>
			<Button href="/contact" variant="secondary" size="lg">Talk to us</Button>
		</div>
	</div>
</section>
