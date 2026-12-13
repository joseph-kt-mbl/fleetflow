<script lang="ts">
	import { page } from '$app/state';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';

	const canonical = $derived(`${page.url.origin}${page.url.pathname}`);
	const updated = '13 December 2026';

	const sections = [
		{
			id: 'agreement',
			title: '1. Agreement',
			body: [
				'These terms govern access to the FleetFlow workspace and marketing site. By creating a workspace or using the service, the organisation you represent agrees to them. If you are accepting on behalf of a company, you confirm you have authority to do so.',
				'This page is a product-template agreement. It is written to match how the software actually behaves, but it is not legal advice. Replace it with terms reviewed for your jurisdiction before a commercial launch.'
			]
		},
		{
			id: 'accounts',
			title: '2. Workspaces and accounts',
			body: [
				'Access is organised into company workspaces. A workspace is created by a company owner and administered through memberships and invitations. Roles determine what each member can see and do.',
				'You are responsible for the accuracy of account details, for keeping credentials confidential and for activity performed through your workspace. Tell us promptly if you believe a credential has been compromised; you can revoke sessions from workspace settings.'
			]
		},
		{
			id: 'use',
			title: '3. Acceptable use',
			body: [
				'Use FleetFlow only for lawful logistics operations and the business purposes for which it was provided. Do not attempt to access another tenant’s data, probe the service for vulnerabilities without written permission, interfere with availability, or use the service to store unlawful content.',
				'Automated access must respect documented rate limits. We may suspend access that threatens the service or other customers, and will restore it when the risk is resolved.'
			]
		},
		{
			id: 'data',
			title: '4. Customer data',
			body: [
				'You retain ownership of the business records you enter: customers, contacts, addresses, shipments, fleet records, assignments, invoices and related notes. You grant us the limited right to process that data to operate the service and support you.',
				'You are responsible for having a lawful basis to process personal data about your customers, drivers and contacts, and for responding to requests from those individuals. Our privacy notice describes the data the service handles.'
			]
		},
		{
			id: 'availability',
			title: '5. Availability and changes',
			body: [
				'We work to keep the service available and to communicate planned maintenance. Unless a separate support agreement says otherwise, the service is provided without a guaranteed service level.',
				'Features may evolve. We will not remove a core capability without reasonable notice, and we do not silently change commercial terms. Marketing pages describe shipped behaviour, not speculative roadmap items.'
			]
		},
		{
			id: 'ip',
			title: '6. Intellectual property',
			body: [
				'The software, interface, documentation and branding are owned by FleetFlow or its licensors. These terms grant a limited, non-exclusive, non-transferable right to use the service during your subscription; they do not transfer ownership.',
				'Feedback you send may be used to improve the product without obligation, provided we do not publish your confidential business information.'
			]
		},
		{
			id: 'termination',
			title: '7. Suspension and termination',
			body: [
				'We may suspend a workspace for non-payment, a security risk or a material breach, and will explain the reason where practical. You may stop using the service at any time.',
				'On termination, access ends and data is handled according to the retention commitments in the privacy notice and any separate data-processing agreement. Export the records you need before access ends.'
			]
		},
		{
			id: 'liability',
			title: '8. Disclaimers and liability',
			body: [
				'FleetFlow supports operational decisions; it does not replace them. You remain responsible for dispatch choices, vehicle and driver compliance, delivery performance and the accuracy of invoiced amounts.',
				'To the extent permitted by law, the service is provided “as is” and neither party is liable for indirect or consequential loss. Any aggregate liability cap will be stated in the signed commercial agreement; this template does not invent one.'
			]
		},
		{
			id: 'contact',
			title: '9. Contact',
			body: [
				'Questions about these terms can be sent to hello@fleetflow.app. Include your workspace name so we can route the request correctly.'
			]
		}
	];
</script>

<svelte:head>
	<title>Terms of service · FleetFlow</title>
	<meta
		name="description"
		content="FleetFlow terms of service covering workspace accounts, acceptable use, customer data, availability, intellectual property, termination and liability."
	/>
	<link rel="canonical" href={canonical} />
	<meta name="robots" content="index, follow" />
	<meta property="og:type" content="article" />
	<meta property="og:title" content="Terms of service · FleetFlow" />
	<meta property="og:url" content={canonical} />
</svelte:head>

<section class="border-b border-navy-200 bg-navy-50/60">
	<div class="mx-auto max-w-4xl px-5 py-12 lg:px-8 lg:py-16">
		<a href="/legal/privacy" class="text-[12px] font-medium text-brand-700 hover:underline">Legal</a>
		<h1 class="mt-2 text-3xl font-semibold tracking-[-0.02em] text-navy-950 sm:text-4xl">Terms of service</h1>
		<p class="mt-3 text-[13px] text-navy-500">Last updated {updated}</p>
		<div class="mt-5 rounded-lg border border-warning-200 bg-warning-50 px-4 py-3 text-[12.5px] leading-relaxed text-warning-800">
			This is a product-template agreement provided for clarity, not legal advice. Have it reviewed for your
			jurisdiction and commercial model before relying on it.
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
			<nav class="mt-3 space-y-1.5" aria-label="Terms sections">
				{#each sections as section (section.id)}
					<a href={`#${section.id}`} class="block text-[12px] text-navy-500 hover:text-brand-700">{section.title}</a>
				{/each}
			</nav>
			<div class="mt-5 border-t border-navy-100 pt-4">
				<a href="/legal/privacy" class="inline-flex items-center gap-1.5 text-[12px] font-medium text-brand-700 hover:underline">
					<Icon name="arrowRight" size={13} /> Privacy notice
				</a>
			</div>
		</aside>
	</div>

	<div class="mt-12 flex flex-wrap items-center justify-between gap-3 border-t border-navy-200 pt-6">
		<p class="text-[12px] text-navy-400">Questions about these terms?</p>
		<Button href="/contact" variant="secondary" size="sm">Contact us</Button>
	</div>
</div>
