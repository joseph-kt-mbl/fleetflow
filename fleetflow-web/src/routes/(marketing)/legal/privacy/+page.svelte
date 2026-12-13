<script lang="ts">
	import { page } from '$app/state';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';

	const canonical = $derived(`${page.url.origin}${page.url.pathname}`);
	const updated = '13 December 2026';

	const sections = [
		{
			id: 'roles',
			title: '1. Who is responsible',
			body: [
				'For account and workspace administration data, FleetFlow acts as the controller. For the business records a company enters — customers, contacts, drivers, shipments, tracking and invoices — the company is the controller and FleetFlow processes that data on its instructions.',
				'This notice describes the product’s default behaviour. A signed data-processing agreement may add terms for a specific deployment.'
			]
		},
		{
			id: 'data',
			title: '2. Data the service handles',
			body: [
				'Account data: name, email address, password hash, verification state, memberships and role. Company data: workspace name, contact email and phone. Operational data: customers and contacts, saved addresses, shipments and route snapshots, vehicles, drivers, licence details, assignments, status history and invoices.',
				'Technical data: session and refresh tokens, request correlation ids, rate-limit counters and audit events. Driver location is recorded only when a driver or dispatcher explicitly submits coordinates; it is optional.'
			]
		},
		{
			id: 'why',
			title: '3. Why we process it',
			body: [
				'To create and secure accounts, authenticate sessions, enforce workspace separation and apply role permissions. To operate the features you use: dispatch eligibility, assignment, tracking, notifications, invoicing and exports. To keep an audit trail of significant changes.',
				'To protect the service through rate limits, abuse prevention and incident investigation. To communicate about verification, password reset, invitations and support.'
			]
		},
		{
			id: 'basis',
			title: '4. Legal bases',
			body: [
				'Where the GDPR or similar law applies, we rely on performance of a contract for account and operational processing, legitimate interests for security, audit and service integrity, and consent where a specific optional feature requires it. Legal obligations may require retention of certain records.',
				'Workspace administrators are responsible for the lawful basis of the customer, driver and contact data they upload.'
			]
		},
		{
			id: 'storage',
			title: '5. Cookies and browser storage',
			body: [
				'The application does not set advertising cookies and does not include third-party analytics scripts in this build. Access and refresh tokens are kept in browser session storage for the signed-in tab; they are not written to a long-lived cookie by the front end.',
				'OAuth sign-in redirects through the configured Google identity provider. That provider processes the authentication interaction under its own terms.'
			]
		},
		{
			id: 'sharing',
			title: '6. Sharing',
			body: [
				'Data is visible only to members of the same workspace, according to their role. Platform administration can see workspace metadata such as company name and status, not tenant business records through tenant endpoints.',
				'We share data with infrastructure and email providers only as needed to run the service, and with authorities where legally required. We do not sell personal data or use customer records for advertising.'
			]
		},
		{
			id: 'retention',
			title: '7. Retention',
			body: [
				'Operational records are retained while the workspace is active. Audit events are append-only and retained to support security and accountability. Session refresh tokens expire or are revoked; expired tokens are cleaned up.',
				'After termination, data is deleted or returned according to the commercial agreement and legal retention duties. Export the records you need before access ends.'
			]
		},
		{
			id: 'security',
			title: '8. Security',
			body: [
				'Passwords are stored as adaptive hashes. Access tokens are short-lived; refresh tokens rotate and are revoked on sign-out. Tenant context comes from the signed token and is re-checked on every request. Database queries are tenant-scoped.',
				'No system is perfectly secure. Report a suspected vulnerability or data issue to hello@fleetflow.app so we can investigate.'
			]
		},
		{
			id: 'rights',
			title: '9. Your rights',
			body: [
					'Depending on your jurisdiction, you may request access, correction, deletion, restriction, portability or objection, and you may withdraw consent where processing relies on it. Contact the workspace administrator first for data inside a company workspace; they control that record.',
				'You can update account details through workspace administration and revoke sessions from settings. Identity verification may be required before we act on a request.'
			]
		},
		{
			id: 'contact',
			title: '10. Contact',
			body: [
				'Privacy questions and requests: hello@fleetflow.app. Include the workspace name and the nature of the request. If a data-processing agreement applies, use the contact named in that agreement.'
			]
		}
	];
</script>

<svelte:head>
	<title>Privacy notice · FleetFlow</title>
	<meta
		name="description"
		content="How FleetFlow handles account, workspace, shipment, driver, tracking and audit data, including retention, sharing, browser storage and your rights."
	/>
	<link rel="canonical" href={canonical} />
	<meta name="robots" content="index, follow" />
	<meta property="og:type" content="article" />
	<meta property="og:title" content="Privacy notice · FleetFlow" />
	<meta property="og:url" content={canonical} />
</svelte:head>

<section class="border-b border-navy-200 bg-navy-50/60">
	<div class="mx-auto max-w-4xl px-5 py-12 lg:px-8 lg:py-16">
		<a href="/legal/terms" class="text-[12px] font-medium text-brand-700 hover:underline">Legal</a>
		<h1 class="mt-2 text-3xl font-semibold tracking-[-0.02em] text-navy-950 sm:text-4xl">Privacy notice</h1>
		<p class="mt-3 text-[13px] text-navy-500">Last updated {updated}</p>
		<div class="mt-5 rounded-lg border border-warning-200 bg-warning-50 px-4 py-3 text-[12.5px] leading-relaxed text-warning-800">
			This notice describes the product’s default data behaviour. It is a template, not legal advice. Review it for
			your jurisdiction and add your company’s registered details before a commercial launch.
		</div>
	</div>
</section>

<div class="mx-auto max-w-4xl px-5 py-12 lg:px-8">
	<div class="grid gap-10 lg:grid-cols-[1fr_220px]">
		<article class="space-y-8">
			{#each sections as section (section.id)}
				<section id={section.id} class="scroll-mt-24">
					<h2 class="text-[17px] font-semibold text-navy-900">{section.title}</h2>
					{#each section.body as paragraph (paragraph)}
						<p class="mt-3 text-[13.5px] leading-relaxed text-navy-600">{paragraph}</p>
					{/each}
				</section>
			{/each}
		</article>

		<aside class="lg:sticky lg:top-24 lg:self-start">
			<p class="text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">On this page</p>
			<nav class="mt-3 space-y-1.5" aria-label="Privacy sections">
				{#each sections as section (section.id)}
					<a href={`#${section.id}`} class="block text-[12px] text-navy-500 hover:text-brand-700">{section.title}</a>
				{/each}
			</nav>
			<div class="mt-5 border-t border-navy-100 pt-4">
				<a href="/legal/terms" class="inline-flex items-center gap-1.5 text-[12px] font-medium text-brand-700 hover:underline">
					<Icon name="arrowRight" size={13} /> Terms of service
				</a>
			</div>
		</aside>
	</div>

	<div class="mt-12 flex flex-wrap items-center justify-between gap-3 border-t border-navy-200 pt-6">
		<p class="text-[12px] text-navy-400">Need a data-processing agreement?</p>
		<Button href="/contact" variant="secondary" size="sm">Contact us</Button>
	</div>
</div>
