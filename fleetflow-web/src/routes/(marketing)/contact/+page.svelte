<script lang="ts">
	import { page } from '$app/state';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Textarea from '#lib/components/ui/Textarea.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import CopyButton from '#lib/components/ui/CopyButton.svelte';

	const CONTACT_EMAIL = 'hello@fleetflow.app';
	const canonical = $derived(`${page.url.origin}${page.url.pathname}`);

	let name = $state('');
	let company = $state('');
	let email = $state('');
	let fleetSize = $state('');
	let message = $state('');
	let errors = $state<Record<string, string>>({});
	let sent = $state(false);

	const fleetOptions = [
		{ value: '1-5', label: '1–5 vehicles' },
		{ value: '6-20', label: '6–20 vehicles' },
		{ value: '21-50', label: '21–50 vehicles' },
		{ value: '51-200', label: '51–200 vehicles' },
		{ value: '200+', label: '200+ vehicles' }
	];

	function submit(event: SubmitEvent) {
		event.preventDefault();
		const next: Record<string, string> = {};
		if (!name.trim()) next.name = 'Tell us your name.';
		if (!email.trim() || !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email.trim())) next.email = 'Enter a valid email address.';
		if (!message.trim() || message.trim().length < 20) next.message = 'Add a little more detail (at least 20 characters).';
		errors = next;
		if (Object.keys(next).length) return;

		const subject = `FleetFlow enquiry${company.trim() ? ` — ${company.trim()}` : ''}`;
		const body = [
			`Name: ${name.trim()}`,
			company.trim() ? `Company: ${company.trim()}` : null,
			`Email: ${email.trim()}`,
			fleetSize ? `Fleet size: ${fleetOptions.find((o) => o.value === fleetSize)?.label ?? fleetSize}` : null,
			'',
			message.trim()
		]
			.filter((line) => line !== null)
			.join('\n');

		sent = true;
		window.location.href = `mailto:${CONTACT_EMAIL}?subject=${encodeURIComponent(subject)}&body=${encodeURIComponent(body)}`;
	}

	const reasons = [
		{ icon: 'route', title: 'Operational fit', body: 'Walk through a real delivery day: queue, eligibility, exceptions and billing handoff.' },
		{ icon: 'shield', title: 'Security and deployment', body: 'Discuss identity, data residency, tenant isolation and the known gaps in this build.' },
		{ icon: 'receipt', title: 'Commercials', body: 'Pricing is a conversation until plans are published. Tell us about fleet size and roles.' }
	];

	const jsonLd = $derived(JSON.stringify({
		'@context': 'https://schema.org',
		'@type': 'ContactPage',
		name: 'Contact FleetFlow',
		description: 'Talk to FleetFlow about operations fit, security, deployment and commercial terms.',
		url: canonical
	}));
</script>

<svelte:head>
	<title>Contact · FleetFlow</title>
	<meta
		name="description"
		content="Talk to FleetFlow about dispatch operations, fleet size, security reviews, deployment and commercial terms. Pricing is a conversation."
	/>
	<link rel="canonical" href={canonical} />
	<meta property="og:type" content="website" />
	<meta property="og:title" content="Contact · FleetFlow" />
	<meta property="og:description" content="Talk to us about operations fit, security, deployment and commercial terms." />
	<meta property="og:url" content={canonical} />
	{@html `<script type="application/ld+json">${jsonLd}</script>`}
</svelte:head>

<section class="relative overflow-hidden border-b border-navy-200 bg-white">
	<div class="surface-grid pointer-events-none absolute inset-0 opacity-50 mask-fade-b"></div>
	<div class="relative mx-auto max-w-7xl px-5 pt-16 pb-12 lg:px-8 lg:pt-20">
		<div class="max-w-3xl">
			<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Contact</p>
			<h1 class="mt-3 text-4xl leading-[1.1] font-semibold tracking-[-0.03em] text-navy-950 sm:text-5xl">
				Talk to us about your operation
			</h1>
			<p class="mt-5 max-w-2xl text-[16px] leading-relaxed text-navy-600">
				Tell us how your delivery day works, what breaks today and which roles need access. We will reply with a
				straight answer — including when FleetFlow is not the right fit.
			</p>
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 py-14 lg:px-8">
	<div class="grid gap-8 lg:grid-cols-[1.1fr_0.9fr] lg:items-start">
		<div class="card p-6 sm:p-8">
			<h2 class="text-[17px] font-semibold text-navy-900">Send an enquiry</h2>
			<p class="mt-1.5 text-[12.5px] leading-relaxed text-navy-500">
				This form composes an email in your mail app. FleetFlow does not store submissions from this page.
			</p>

			{#if sent}
				<div class="mt-5">
					<Alert tone="success" title="Your mail app should be opening">
						If nothing happened, email us directly at
						<a class="font-semibold underline" href={`mailto:${CONTACT_EMAIL}`}>{CONTACT_EMAIL}</a>.
					</Alert>
				</div>
			{/if}

			<form onsubmit={submit} class="mt-6 space-y-4" novalidate>
				<div class="grid gap-4 sm:grid-cols-2">
					<Field label="Your name" required error={errors.name} htmlFor="contact-name">
						<Input id="contact-name" bind:value={name} placeholder="Sam de Vries" autocomplete="name" />
					</Field>
					<Field label="Company" hint="Optional" htmlFor="contact-company">
						<Input id="contact-company" bind:value={company} placeholder="Northline Retail" autocomplete="organization" />
					</Field>
				</div>
				<div class="grid gap-4 sm:grid-cols-2">
					<Field label="Work email" required error={errors.email} htmlFor="contact-email">
						<Input id="contact-email" type="email" bind:value={email} placeholder="you@company.com" autocomplete="email" />
					</Field>
					<Field label="Fleet size" hint="Optional" htmlFor="contact-fleet">
						<Select id="contact-fleet" bind:value={fleetSize} options={fleetOptions} placeholder="Choose a range" />
					</Field>
				</div>
				<Field label="What would you like to solve?" required error={errors.message} htmlFor="contact-message">
					<Textarea
						id="contact-message"
						rows={5}
						bind:value={message}
						placeholder="Current tools, dispatch constraints, roles, billing flow, timeline…"
					/>
				</Field>
				<div class="flex flex-wrap items-center justify-between gap-3 border-t border-navy-100 pt-4">
					<p class="text-[11.5px] text-navy-400">We usually reply within two business days.</p>
					<Button type="submit" size="md">
						<Icon name="mail" size={15} /> Compose email
					</Button>
				</div>
			</form>
		</div>

		<div class="space-y-5">
			<div class="card p-5">
				<p class="text-[10.5px] font-semibold tracking-[0.08em] text-navy-400 uppercase">Email</p>
				<div class="mt-1.5 flex items-center gap-2">
					<a href={`mailto:${CONTACT_EMAIL}`} class="text-[15px] font-semibold text-navy-900 hover:text-brand-700">
						{CONTACT_EMAIL}
					</a>
					<CopyButton text={CONTACT_EMAIL} label="Copy" />
				</div>
				<p class="mt-2 text-[12px] leading-relaxed text-navy-500">
					For security reviews, include your deployment model and any procurement questionnaire.
				</p>
			</div>

			{#each reasons as reason (reason.title)}
				<div class="card flex items-start gap-3 p-5">
					<span class="flex size-9 shrink-0 items-center justify-center rounded-lg bg-brand-50 text-brand-700 ring-1 ring-brand-100">
						<Icon name={reason.icon} size={17} />
					</span>
					<div>
						<h3 class="text-[13.5px] font-semibold text-navy-900">{reason.title}</h3>
						<p class="mt-1 text-[12.5px] leading-relaxed text-navy-500">{reason.body}</p>
					</div>
				</div>
			{/each}

			<div class="rounded-xl border border-navy-200 bg-navy-50 px-5 py-4">
				<p class="text-[12.5px] font-semibold text-navy-900">Prefer to try it first?</p>
				<p class="mt-1 text-[12px] leading-relaxed text-navy-500">
					Create a company workspace and invite your team. No demo data is injected; you start with your real
					fleet.
				</p>
				<Button href="/register" variant="secondary" size="sm" class="mt-3">Create a workspace</Button>
			</div>
		</div>
	</div>
</section>
