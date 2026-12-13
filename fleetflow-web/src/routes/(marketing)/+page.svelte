<script lang="ts">
	import { page } from '$app/state';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';

	const canonical = $derived(`${page.url.origin}${page.url.pathname}`);

	const features = [
		{
			icon: 'route',
			title: 'Dispatch that respects physics',
			body: 'Eligible drivers and vehicles are evaluated for licence, capacity and time overlap before an assignment is created. Row locks make retries safe.'
		},
		{
			icon: 'package',
			title: 'A lifecycle, not a status dropdown',
			body: 'Every shipment moves through an explicit state machine. Illegal jumps are rejected; repeated driver updates are a safe no-op.'
		},
		{
			icon: 'navigation',
			title: 'Tracking with a real timeline',
			body: 'Status history and optional driver locations are recorded with who, when and why — not overwritten by the latest value.'
		},
		{
			icon: 'receipt',
			title: 'Invoicing that cannot double-bill',
			body: 'Only delivered shipments can be invoiced, and only once. Partial payments are validated against the invoice amount.'
		},
		{
			icon: 'shield',
			title: 'Tenant isolation by construction',
			body: 'The workspace comes from the signed JWT — never from a request body, path or query. Cross-tenant reads look like a 404.'
		},
		{
			icon: 'users',
			title: 'Roles that match the job',
			body: 'Owners, fleet managers, dispatchers, drivers, finance and customer users each get a focused workspace and the exact permissions they need.'
		}
	];

	const roles = [
		{ label: 'Dispatcher', body: 'Queue, assign, reassign and handle conflicts.', icon: 'route' },
		{ label: 'Fleet manager', body: 'Vehicles, drivers and assignment history.', icon: 'truck' },
		{ label: 'Finance', body: 'Issue invoices and record payments.', icon: 'receipt' },
		{ label: 'Driver', body: 'Accept work, report status, share location.', icon: 'packageCheck' }
	];

	const steps = [
		{ n: '01', title: 'Create the shipment', body: 'Pick a customer, cargo and route. Save a draft or submit it for dispatch.' },
		{ n: '02', title: 'Assign with confidence', body: 'See only eligible resources for the window, then assign without double-booking.' },
		{ n: '03', title: 'Deliver and bill', body: 'Drivers report progress. Finance invoices the delivered shipment once.' }
	];

	const jsonLd = JSON.stringify({
		'@context': 'https://schema.org',
		'@type': 'SoftwareApplication',
		name: 'FleetFlow',
		applicationCategory: 'BusinessApplication',
		operatingSystem: 'Web',
		description:
			'Logistics operations workspace for dispatch, fleet, delivery tracking and billing with strict tenant isolation.',
		offers: { '@type': 'Offer', price: '0', priceCurrency: 'USD', description: 'Talk to us' }
	});
</script>

<svelte:head>
	<title>FleetFlow — Dispatch, track and bill every shipment</title>
	<meta
		name="description"
		content="FleetFlow is the calm control tower for logistics teams: dispatch with conflict detection, a strict shipment lifecycle, driver tracking, fleet records and invoicing in one tenant-isolated workspace."
	/>
	<link rel="canonical" href={canonical} />
	<meta property="og:type" content="website" />
	<meta property="og:title" content="FleetFlow — Dispatch, track and bill every shipment" />
	<meta
		property="og:description"
		content="One workspace for dispatch, fleet, delivery tracking and billing. Built around strict tenant isolation."
	/>
	<meta property="og:url" content={canonical} />
	<meta name="twitter:card" content="summary_large_image" />
	{@html `<script type="application/ld+json">${jsonLd}</script>`}
</svelte:head>

<!-- Hero -->
<section class="relative overflow-hidden border-b border-navy-200 bg-white">
	<div class="surface-grid pointer-events-none absolute inset-0 opacity-60 mask-fade-b"></div>
	<div class="relative mx-auto max-w-7xl px-5 pt-16 pb-14 lg:px-8 lg:pt-24 lg:pb-20">
		<div class="grid items-center gap-12 lg:grid-cols-[1.05fr_1fr]">
			<div>
				<div class="mb-5 inline-flex items-center gap-2 rounded-full border border-brand-200 bg-brand-50 px-3 py-1 text-[12px] font-medium text-brand-800">
					<span class="size-1.5 rounded-full bg-brand-500"></span>
					Logistics operations, without the spreadsheet
				</div>
				<h1 class="max-w-xl text-4xl leading-[1.08] font-semibold tracking-[-0.03em] text-navy-950 sm:text-5xl lg:text-[56px]">
					Every shipment.<br />
					<span class="text-brand-600">One calm</span> workspace.
				</h1>
				<p class="mt-6 max-w-lg text-[16px] leading-relaxed text-navy-600">
					Dispatch, track and bill from a single operations surface. FleetFlow enforces the rules your
					logistics team already works by — eligibility, capacity, lifecycle and tenant isolation.
				</p>
				<div class="mt-8 flex flex-wrap items-center gap-3">
					<Button href="/register" size="lg">
						Start free
						<Icon name="arrowRight" size={16} />
					</Button>
					<Button href="/login" variant="secondary" size="lg">Sign in to your workspace</Button>
				</div>
				<div class="mt-8 flex flex-wrap items-center gap-x-6 gap-y-2 text-[12.5px] text-navy-500">
					<span class="inline-flex items-center gap-1.5"><Icon name="check" size={14} class="text-success-600" /> No credit card</span>
					<span class="inline-flex items-center gap-1.5"><Icon name="check" size={14} class="text-success-600" /> Google sign-in</span>
					<span class="inline-flex items-center gap-1.5"><Icon name="check" size={14} class="text-success-600" /> Email-verified workspaces</span>
				</div>
			</div>

			<!-- Product preview -->
			<div class="relative">
				<div class="absolute -inset-4 rounded-3xl bg-gradient-to-tr from-brand-100/70 via-white to-indigo-50 blur-2xl"></div>
				<div class="relative overflow-hidden rounded-xl border border-navy-200 bg-white shadow-pop">
					<div class="flex items-center justify-between border-b border-navy-200 bg-navy-50/70 px-4 py-2.5">
						<div class="flex items-center gap-1.5">
							<span class="size-2 rounded-full bg-danger-400"></span>
							<span class="size-2 rounded-full bg-warning-400"></span>
							<span class="size-2 rounded-full bg-success-400"></span>
						</div>
						<span class="mono text-[10.5px] text-navy-400">fleetflow / dispatch</span>
						<span class="pill bg-success-100 text-success-700">Live</span>
					</div>
					<div class="p-4">
						<div class="mb-3 flex items-center justify-between">
							<div>
								<p class="text-[13px] font-semibold text-navy-900">Dispatch queue</p>
								<p class="text-[11px] text-navy-500">3 shipments need a vehicle</p>
							</div>
							<span class="rounded-md bg-brand-600 px-2.5 py-1 text-[11px] font-semibold text-white">Assign</span>
						</div>
						<div class="space-y-2">
							{#each [{ ref: 'SHP-000184', route: 'Rotterdam → Utrecht', cargo: 'Palletised goods', st: 'Pending dispatch', tone: 'warning' }, { ref: 'SHP-000183', route: 'Antwerp → Ghent', cargo: 'Cold chain · 2–8°C', st: 'Assigned', tone: 'indigo' }, { ref: 'SHP-000181', route: 'Hamburg → Bremen', cargo: 'General freight', st: 'In transit', tone: 'brand' }] as row (row.ref)}
								<div class="flex items-center gap-3 rounded-lg border border-navy-200 bg-white px-3 py-2.5">
									<div class="flex size-8 shrink-0 items-center justify-center rounded-md bg-navy-100 text-navy-600">
										<Icon name="package" size={15} />
									</div>
									<div class="min-w-0 flex-1">
										<div class="flex items-center gap-2">
											<span class="mono text-[11.5px] font-semibold text-navy-900">{row.ref}</span>
											<Badge tone={row.tone as 'warning'} label={row.st} />
										</div>
										<p class="mt-0.5 truncate text-[11.5px] text-navy-500">{row.route} · {row.cargo}</p>
									</div>
								</div>
							{/each}
						</div>
						<div class="mt-3 grid grid-cols-3 gap-2">
							{#each [{ l: 'On time', v: '96.4%' }, { l: 'Active', v: '12' }, { l: 'Fleet use', v: '78%' }] as stat (stat.l)}
								<div class="rounded-lg bg-navy-50 px-3 py-2">
									<p class="text-[10px] font-medium text-navy-400 uppercase">{stat.l}</p>
									<p class="text-[15px] font-semibold text-navy-900">{stat.v}</p>
								</div>
							{/each}
						</div>
					</div>
				</div>
				<p class="mt-3 text-center text-[11px] text-navy-400">A product preview, not a live tenant.</p>
			</div>
		</div>
	</div>
</section>

<!-- Proof strip -->
<section class="border-b border-navy-200 bg-navy-50/60">
	<div class="mx-auto grid max-w-7xl grid-cols-2 gap-6 px-5 py-8 lg:grid-cols-4 lg:px-8">
		{#each [{ v: '9', l: 'explicit shipment states' }, { v: '7', l: 'job-specific roles' }, { v: '1', l: 'workspace per token' }, { v: '100%', l: 'tenant-scoped reads' }] as item (item.l)}
			<div>
				<p class="text-2xl font-semibold tracking-tight text-navy-900">{item.v}</p>
				<p class="mt-0.5 text-[12px] text-navy-500">{item.l}</p>
			</div>
		{/each}
	</div>
</section>

<!-- Features -->
<section id="product" class="mx-auto max-w-7xl px-5 py-20 lg:px-8">
	<div class="max-w-2xl">
		<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">The operating surface</p>
		<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950 sm:text-4xl">
			The rules are in the product, not in a spreadsheet
		</h2>
		<p class="mt-4 text-[15px] leading-relaxed text-navy-600">
			FleetFlow is built as a modular backend with a UI that surfaces every real constraint. If an action is not
			allowed, you see why — not a generic failure.
		</p>
	</div>
	<div class="mt-10 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
		{#each features as feature (feature.title)}
			<article class="card p-5 transition-shadow hover:shadow-pop">
				<div class="flex size-9 items-center justify-center rounded-lg bg-brand-50 text-brand-700 ring-1 ring-brand-100">
					<Icon name={feature.icon} size={18} />
				</div>
				<h3 class="mt-4 text-[15px] font-semibold text-navy-900">{feature.title}</h3>
				<p class="mt-2 text-[13px] leading-relaxed text-navy-500">{feature.body}</p>
			</article>
		{/each}
	</div>
</section>

<!-- Roles -->
<section class="border-y border-navy-200 bg-navy-50/70">
	<div class="mx-auto max-w-7xl px-5 py-20 lg:px-8">
		<div class="grid gap-10 lg:grid-cols-[0.9fr_1.1fr] lg:items-center">
			<div>
				<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Built for the whole team</p>
				<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950">
					One workspace.<br />Everyone sees their job.
				</h2>
				<p class="mt-4 max-w-md text-[15px] leading-relaxed text-navy-600">
					Navigation, landing pages and actions adapt to the signed-in role. Drivers get a mobile-first work
					list; finance gets invoices; owners keep the full picture.
				</p>
				<Button href="/features#roles" variant="secondary" class="mt-6">
					See the role matrix
					<Icon name="arrowRight" size={15} />
				</Button>
			</div>
			<div class="grid gap-3 sm:grid-cols-2">
				{#each roles as role (role.label)}
					<div class="card flex items-start gap-3 p-4">
						<div class="flex size-9 shrink-0 items-center justify-center rounded-lg bg-white text-brand-600 ring-1 ring-navy-200">
							<Icon name={role.icon} size={17} />
						</div>
						<div>
							<p class="text-[13.5px] font-semibold text-navy-900">{role.label}</p>
							<p class="mt-1 text-[12.5px] leading-relaxed text-navy-500">{role.body}</p>
						</div>
					</div>
				{/each}
			</div>
		</div>
	</div>
</section>

<!-- Steps -->
<section class="mx-auto max-w-7xl px-5 py-20 lg:px-8">
	<div class="max-w-2xl">
		<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">How it works</p>
		<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950">From request to invoice</h2>
	</div>
	<div class="mt-10 grid gap-6 md:grid-cols-3">
		{#each steps as step (step.n)}
			<div class="relative border-t-2 border-brand-600 pt-5">
				<span class="mono text-[12px] font-semibold text-brand-600">{step.n}</span>
				<h3 class="mt-2 text-[16px] font-semibold text-navy-900">{step.title}</h3>
				<p class="mt-2 text-[13px] leading-relaxed text-navy-500">{step.body}</p>
			</div>
		{/each}
	</div>
</section>

<!-- Security -->
<section class="bg-navy-950 py-20 text-white">
	<div class="mx-auto max-w-7xl px-5 lg:px-8">
		<div class="grid gap-10 lg:grid-cols-[1fr_1.1fr] lg:items-center">
			<div>
				<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-300 uppercase">Security by construction</p>
				<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-white sm:text-4xl">
					Your tenant comes from the token. Always.
				</h2>
				<p class="mt-4 max-w-lg text-[15px] leading-relaxed text-navy-300">
					FleetFlow does not accept a tenant id from the browser. Every request is re-checked against the
					session, user, workspace and membership before it touches business data.
				</p>
				<Button href="/security" variant="secondary" class="mt-7 border-navy-700 bg-white/5 text-white hover:bg-white/10">
					Read the security model
					<Icon name="arrowRight" size={15} />
				</Button>
			</div>
			<div class="grid gap-3">
				{#each [{ icon: 'shield', t: 'JWT-only workspace context', b: 'Signed claims drive tenant scoping; request input never does.' }, { icon: 'lock', t: 'Immediate membership revocation', b: 'Suspension or a role change applies on the very next request.' }, { icon: 'layers', t: 'Composite tenant keys', b: 'Database constraints keep tenant data separated even under mistakes.' }, { icon: 'key', t: 'Rotating refresh tokens', b: 'Single-use refresh tokens with reuse detection and revocation.' }] as item (item.t)}
					<div class="rounded-lg border border-navy-800 bg-navy-900/60 p-4">
						<div class="flex items-center gap-2.5">
							<Icon name={item.icon} size={17} class="text-brand-300" />
							<p class="text-[13.5px] font-semibold text-white">{item.t}</p>
						</div>
						<p class="mt-1.5 pl-7 text-[12.5px] leading-relaxed text-navy-400">{item.b}</p>
					</div>
				{/each}
			</div>
		</div>
	</div>
</section>

<!-- CTA -->
<section class="mx-auto max-w-7xl px-5 py-20 lg:px-8">
	<div class="relative overflow-hidden rounded-2xl border border-brand-200 bg-brand-50 px-6 py-12 text-center sm:px-12">
		<div class="absolute -top-24 left-1/2 h-48 w-[36rem] -translate-x-1/2 rounded-full bg-brand-200/50 blur-3xl"></div>
		<div class="relative">
			<h2 class="text-3xl font-semibold tracking-[-0.02em] text-navy-950">Run the next delivery day calmly</h2>
			<p class="mx-auto mt-3 max-w-xl text-[14.5px] leading-relaxed text-navy-600">
				Create a company workspace, invite your team and start with your real fleet. No demo data is injected
				into your account.
			</p>
			<div class="mt-7 flex flex-wrap items-center justify-center gap-3">
				<Button href="/register" size="lg">Create your workspace</Button>
				<Button href="/contact" variant="secondary" size="lg">Talk to us</Button>
			</div>
			<p class="mt-4 text-[12px] text-navy-500">Pricing is a conversation until plans are published.</p>
		</div>
	</div>
</section>
