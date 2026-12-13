<script lang="ts">
	import { page } from '$app/state';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';

	const canonical = $derived(`${page.url.origin}${page.url.pathname}`);

	const included = [
		'Company workspace with tenant isolation',
		'Shipment lifecycle, customers and saved addresses',
		'Fleet records, drivers and dispatch eligibility',
		'Assignment queue with conflict detection',
		'Delivery tracking history and driver status updates',
		'Invoicing with payment recording and CSV export',
		'Role-aware workspace for seven job roles',
		'Invitations, audit log and in-app notifications'
	];

	const questions = [
		{
			q: 'Why is there no price list?',
			a: 'FleetFlow is deployed as a working operations product with a small number of real customers. Commercial terms depend on fleet size, roles, support expectations and deployment model, so we quote after a short conversation.'
		},
		{
			q: 'Can we start without a contract?',
			a: 'Yes. You can create a company workspace and invite your team immediately. Pricing is discussed when you need a production agreement, support commitment or a specific deployment.'
		},
		{
			q: 'Is there a free plan forever?',
			a: 'There is currently no published free-forever plan. We would rather be explicit than lure teams into a trial that changes terms later. Ask us what a pilot looks like for your fleet.'
		},
		{
			q: 'What about per-driver or per-vehicle pricing?',
			a: 'Those are the natural dimensions. We will discuss the right unit for your operation rather than force a seat model that does not match how dispatchers and drivers actually work.'
		},
		{
			q: 'Do you support self-hosting?',
			a: 'The application is packaged for container deployment with PostgreSQL. Self-hosting and data residency can be part of the conversation, including the operational responsibilities on both sides.'
		}
	];
</script>

<svelte:head>
	<title>Pricing · FleetFlow</title>
	<meta
		name="description"
		content="FleetFlow pricing is a conversation. Talk to us about fleet size, roles, deployment model and support. No invented plans or hidden trial terms."
	/>
	<link rel="canonical" href={canonical} />
	<meta property="og:type" content="website" />
	<meta property="og:title" content="Pricing · FleetFlow" />
	<meta property="og:description" content="Pricing is a conversation. Tell us about your fleet, roles and deployment model." />
	<meta property="og:url" content={canonical} />
</svelte:head>

<section class="relative overflow-hidden border-b border-navy-200 bg-white">
	<div class="surface-grid pointer-events-none absolute inset-0 opacity-50 mask-fade-b"></div>
	<div class="relative mx-auto max-w-7xl px-5 pt-16 pb-14 text-center lg:px-8 lg:pt-20">
		<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Pricing</p>
		<h1 class="mx-auto mt-3 max-w-2xl text-4xl leading-[1.1] font-semibold tracking-[-0.03em] text-navy-950 sm:text-5xl">
			Pricing is a conversation
		</h1>
		<p class="mx-auto mt-5 max-w-2xl text-[16px] leading-relaxed text-navy-600">
			No invented tiers, no per-seat arithmetic on the marketing site. Tell us about your fleet, your roles and how
			you want to deploy; we will send a clear proposal.
		</p>
		<div class="mt-8 flex flex-wrap justify-center gap-3">
			<Button href="/contact" size="lg">
				Talk to us
				<Icon name="arrowRight" size={16} />
			</Button>
			<Button href="/register" variant="secondary" size="lg">Start with a workspace</Button>
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
	<div class="grid gap-5 lg:grid-cols-[1.05fr_0.95fr] lg:items-stretch">
		<div class="card flex flex-col p-6 sm:p-8">
			<div class="flex items-center justify-between">
				<h2 class="text-[17px] font-semibold text-navy-900">Operations workspace</h2>
				<span class="pill bg-brand-100 text-brand-800">Talk to us</span>
			</div>
			<p class="mt-3 text-[13.5px] leading-relaxed text-navy-500">
				The complete FleetFlow surface for a company workspace, including dispatch, fleet, tracking and billing.
			</p>
			<ul class="mt-6 grid gap-2.5 border-t border-navy-100 pt-5 sm:grid-cols-2">
				{#each included as item (item)}
					<li class="flex items-start gap-2 text-[12.5px] leading-relaxed text-navy-600">
						<Icon name="check" size={14} class="mt-0.5 shrink-0 text-success-600" />
						<span>{item}</span>
					</li>
				{/each}
			</ul>
			<div class="mt-auto pt-6">
				<Button href="/contact" class="w-full">Request a proposal</Button>
				<p class="mt-2 text-center text-[11px] text-navy-400">Typical reply within two business days.</p>
			</div>
		</div>

		<div class="space-y-5">
			<div class="card p-6">
				<h2 class="text-[15px] font-semibold text-navy-900">What shapes the proposal</h2>
				<ul class="mt-4 space-y-3">
					{#each [{ icon: 'truck', t: 'Fleet size', b: 'Vehicles and drivers in active use, not dormant records.' }, { icon: 'users', t: 'Roles in the workspace', b: 'How many people dispatch, drive, manage fleet and handle finance.' }, { icon: 'server', t: 'Deployment', b: 'Managed or self-hosted, including data residency requirements.' }, { icon: 'shield', t: 'Support level', b: 'Response expectations, onboarding help and security review needs.' }] as row (row.t)}
						<li class="flex items-start gap-2.5">
							<span class="flex size-8 shrink-0 items-center justify-center rounded-lg bg-navy-50 text-navy-600">
								<Icon name={row.icon} size={15} />
							</span>
							<div>
								<p class="text-[12.5px] font-semibold text-navy-900">{row.t}</p>
								<p class="mt-0.5 text-[11.5px] leading-relaxed text-navy-500">{row.b}</p>
							</div>
						</li>
					{/each}
				</ul>
			</div>
			<div class="rounded-xl border border-brand-200 bg-brand-50 px-5 py-4">
				<p class="text-[12.5px] font-semibold text-brand-900">No fake urgency</p>
				<p class="mt-1 text-[12px] leading-relaxed text-brand-800">
					There is no countdown, no “offer ends tonight” and no hidden trial conversion. Ask questions first.
				</p>
			</div>
		</div>
	</div>
</section>

<section class="border-y border-navy-200 bg-navy-50/70">
	<div class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
		<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Questions</p>
		<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950">Straight answers</h2>
		<div class="mt-8 grid gap-4 md:grid-cols-2">
			{#each questions as item (item.q)}
				<article class="card p-5">
					<h3 class="text-[13.5px] font-semibold text-navy-900">{item.q}</h3>
					<p class="mt-2 text-[12.5px] leading-relaxed text-navy-500">{item.a}</p>
				</article>
			{/each}
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
	<div class="rounded-2xl border border-navy-200 bg-white px-6 py-10 text-center sm:px-10">
		<h2 class="text-2xl font-semibold tracking-[-0.02em] text-navy-950">Tell us about the delivery day</h2>
		<p class="mx-auto mt-2 max-w-xl text-[14px] leading-relaxed text-navy-600">
			A short conversation is more useful than a generic quote. Bring your fleet size, roles and the part of the
			process that hurts most.
		</p>
		<div class="mt-6 flex flex-wrap justify-center gap-3">
			<Button href="/contact" size="lg">Talk to us</Button>
			<Button href="/features" variant="secondary" size="lg">See the features</Button>
		</div>
	</div>
</section>
