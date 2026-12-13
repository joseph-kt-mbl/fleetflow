<script lang="ts">
	import { page } from '$app/state';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';

	const canonical = $derived(`${page.url.origin}${page.url.pathname}`);

	const principles = [
		{
			icon: 'shield',
			title: 'Correctness before decoration',
			body: 'A status is not a label; it is a transition with rules. An assignment is not a row; it is a checked reservation of a driver and a vehicle. The interface exists to make those rules legible.'
		},
		{
			icon: 'eye',
			title: 'Show the real state',
			body: 'No seeded charts, invented utilisation or decorative maps. If the workspace is empty, the interface says so and points at the next useful action.'
		},
		{
			icon: 'users',
			title: 'Respect the person doing the job',
			body: 'Dispatchers need density and keyboard reach. Drivers need large targets and a short list. Finance needs amounts, dates and status without noise. One product, different surfaces.'
		},
		{
			icon: 'layers',
			title: 'Keep the seams honest',
			body: 'FleetFlow is a modular monolith. Modules coordinate through services and in-transaction events, so behaviour stays consistent now and extraction remains possible later.'
		}
	];

	const facts = [
		{ label: 'Backend', value: 'Spring Boot · Java · PostgreSQL' },
		{ label: 'Interface', value: 'SvelteKit · Svelte 5 · TypeScript' },
		{ label: 'Data model', value: 'Tenant-scoped, Flyway-owned schema' },
		{ label: 'Design language', value: 'Calm control tower · blue, white, black' }
	];

	const jsonLd = $derived(JSON.stringify({
		'@context': 'https://schema.org',
		'@type': 'AboutPage',
		name: 'About FleetFlow',
		description:
			'Why FleetFlow exists: a calm operations workspace where logistics rules are enforced by the product.',
		url: canonical
	}));
</script>

<svelte:head>
	<title>About · FleetFlow</title>
	<meta
		name="description"
		content="FleetFlow is a logistics operations workspace built around correctness, honest data and role-specific surfaces. Learn the principles behind the product."
	/>
	<link rel="canonical" href={canonical} />
	<meta property="og:type" content="website" />
	<meta property="og:title" content="About · FleetFlow" />
	<meta property="og:description" content="A calm operations workspace where logistics rules are enforced by the product." />
	<meta property="og:url" content={canonical} />
	{@html `<script type="application/ld+json">${jsonLd}</script>`}
</svelte:head>

<section class="relative overflow-hidden border-b border-navy-200 bg-white">
	<div class="surface-grid pointer-events-none absolute inset-0 opacity-50 mask-fade-b"></div>
	<div class="relative mx-auto max-w-7xl px-5 pt-16 pb-14 lg:px-8 lg:pt-20">
		<div class="max-w-3xl">
			<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">About</p>
			<h1 class="mt-3 text-4xl leading-[1.1] font-semibold tracking-[-0.03em] text-navy-950 sm:text-5xl">
				A control tower should feel calm
			</h1>
			<p class="mt-5 max-w-2xl text-[16px] leading-relaxed text-navy-600">
				Most logistics software is either a spreadsheet with a login screen or an enterprise suite that hides the
				one constraint you need. FleetFlow is an attempt at the middle: a focused operations workspace where the
				rules are visible, the data is real and the next action is obvious.
			</p>
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
	<div class="grid gap-10 lg:grid-cols-[1fr_1fr]">
		<div>
			<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Why it exists</p>
			<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950">The spreadsheet always breaks somewhere</h2>
			<div class="mt-4 space-y-4 text-[14px] leading-relaxed text-navy-600">
				<p>
					Dispatch is a scheduling problem with hard constraints: a driver needs a valid licence, a vehicle needs
					capacity, and two jobs cannot occupy the same resource at the same time. In a spreadsheet those
					constraints live in someone's head until the day they are missed.
				</p>
				<p>
					The same is true of the shipment lifecycle and billing. A delivered shipment should be invoiced once.
					A cancelled assignment should free the resource. A status should not jump from draft to delivered
					because someone edited a cell.
				</p>
				<p>
					FleetFlow moves those rules into the backend and then gives each role a surface that surfaces them:
					what is eligible, what is blocked, what comes next and who changed it.
				</p>
			</div>
		</div>
		<div class="grid gap-3 sm:grid-cols-2">
			{#each facts as fact (fact.label)}
				<div class="card p-4">
					<p class="text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">{fact.label}</p>
					<p class="mt-1 text-[13px] font-medium text-navy-900">{fact.value}</p>
				</div>
			{/each}
		</div>
	</div>
</section>

<section class="border-y border-navy-200 bg-navy-50/70">
	<div class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
		<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Principles</p>
		<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950">How decisions get made</h2>
		<div class="mt-8 grid gap-4 sm:grid-cols-2">
			{#each principles as principle (principle.title)}
				<article class="card p-5">
					<div class="flex items-center gap-2.5">
						<span class="flex size-9 items-center justify-center rounded-lg bg-brand-50 text-brand-700 ring-1 ring-brand-100">
							<Icon name={principle.icon} size={17} />
						</span>
						<h3 class="text-[14px] font-semibold text-navy-900">{principle.title}</h3>
					</div>
					<p class="mt-3 text-[13px] leading-relaxed text-navy-500">{principle.body}</p>
				</article>
			{/each}
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
	<div class="grid gap-8 lg:grid-cols-[1.1fr_0.9fr] lg:items-center">
		<div>
			<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Where it is going</p>
			<h2 class="mt-3 text-2xl font-semibold tracking-[-0.02em] text-navy-950">A small product, deliberately</h2>
			<p class="mt-3 text-[14px] leading-relaxed text-navy-600">
				FleetFlow focuses on the operational core: customers, shipments, dispatch, fleet, tracking, billing and
				the people who do the work. Integrations, customer self-service portals and advanced routing are future
				work — and are not presented here as shipped features.
			</p>
			<div class="mt-6 flex flex-wrap gap-3">
				<Button href="/features">Explore the features</Button>
				<Button href="/contact" variant="secondary">Talk to us</Button>
			</div>
		</div>
		<div class="card p-6">
			<Icon name="route" size={24} class="text-brand-600" />
			<p class="mt-4 text-[15px] leading-relaxed font-medium text-navy-800">
				“Every shipment. One calm workspace.”
			</p>
			<p class="mt-2 text-[12.5px] leading-relaxed text-navy-500">
				The goal is not more dashboards. It is fewer surprises at the end of the delivery day.
			</p>
		</div>
	</div>
</section>
