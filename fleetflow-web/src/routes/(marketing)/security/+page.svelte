<script lang="ts">
	import { page } from '$app/state';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';

	const canonical = $derived(`${page.url.origin}${page.url.pathname}`);

	const model = [
		{
			n: '01',
			title: 'The workspace is a signed claim',
			body: 'Tenant context is read from the JWT issued at sign-in. No endpoint accepts a tenant id from the body, path or query string. A token without a tenant cannot reach tenant endpoints at all.'
		},
		{
			n: '02',
			title: 'Every request is re-checked',
			body: 'A request filter validates the session, user status, tenant status and active membership before a controller runs. Suspending a user or changing their role takes effect on the very next request — not when a token happens to expire.'
		},
		{
			n: '03',
			title: 'Queries are tenant-scoped',
			body: 'Repositories look records up by id and tenant together. The database backs this with composite (tenant_id, id) foreign keys, so a programming mistake cannot silently join across tenants.'
		},
		{
			n: '04',
			title: 'Cross-tenant access looks like nothing',
			body: 'A valid id from another workspace returns the same 404 as a missing record. The API does not confirm that another tenant’s data exists.'
		}
	];

	const sessions = [
		{ icon: 'key', title: 'Short-lived access tokens', body: 'Access tokens are bearer JWTs with a short lifetime. A single 401 triggers one shared refresh call and the original request is replayed once.' },
		{ icon: 'refresh', title: 'Rotating refresh tokens', body: 'Refresh tokens are single-use and rotated on every refresh. Reuse is detected and the session is revoked instead of silently continuing.' },
		{ icon: 'logout', title: 'Session revocation', body: 'Signing out revokes the refresh token. “Sign out everywhere” revokes every session for the account, including the current browser.' },
		{ icon: 'mail', title: 'Verified email for sensitive flows', body: 'Email verification is required for company registration and invitations carry one-time tokens. Reset tokens are hashed at rest and expire.' }
	];

	const boundaries = [
		'No tenant id is accepted from client input.',
		'Platform-admin tokens carry no tenant and cannot call tenant endpoints.',
		'Errors share one shape with a correlation id for support.',
		'Rate limits apply to login, refresh, registration, invitations and password flows.',
		'Driver locations are optional and recorded as reported coordinates.',
		'Invoice export requires invoice read permission and is scoped to the signed-in tenant.'
	];

	const jsonLd = $derived(JSON.stringify({
		'@context': 'https://schema.org',
		'@type': 'WebPage',
		name: 'FleetFlow security model',
		description:
			'How FleetFlow isolates tenants, validates sessions, rotates refresh tokens and limits sensitive endpoints.',
		url: canonical
	}));
</script>

<svelte:head>
	<title>Security · FleetFlow</title>
	<meta
		name="description"
		content="FleetFlow security model: tenant context from signed JWTs, per-request membership checks, tenant-scoped queries, rotating refresh tokens, rate limits and consistent error handling."
	/>
	<link rel="canonical" href={canonical} />
	<meta property="og:type" content="website" />
	<meta property="og:title" content="Security · FleetFlow" />
	<meta
		property="og:description"
		content="Tenant context from signed JWTs, per-request membership checks and rotating refresh tokens."
	/>
	<meta property="og:url" content={canonical} />
	{@html `<script type="application/ld+json">${jsonLd}</script>`}
</svelte:head>

<section class="bg-navy-950 py-16 text-white lg:py-20">
	<div class="mx-auto max-w-7xl px-5 lg:px-8">
		<div class="max-w-3xl">
			<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-300 uppercase">Security</p>
			<h1 class="mt-3 text-4xl leading-[1.1] font-semibold tracking-[-0.03em] text-white sm:text-5xl">
				Tenant isolation is the product
			</h1>
			<p class="mt-5 max-w-2xl text-[16px] leading-relaxed text-navy-300">
				Logistics data is commercially sensitive: who ships what, where, for which customer and at what price. The
				architecture treats workspace separation as a core invariant rather than a filter added at the end.
			</p>
			<div class="mt-7 flex flex-wrap gap-3">
				<Button href="/contact" size="lg">Ask a security question</Button>
				<Button href="/legal/privacy" variant="secondary" size="lg" class="border-navy-700 bg-white/5 text-white hover:bg-white/10">
					Read the privacy notice
				</Button>
			</div>
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
	<div class="grid gap-10 lg:grid-cols-[0.8fr_1.2fr]">
		<div>
			<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">The request path</p>
			<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950">What happens before a query runs</h2>
			<p class="mt-4 text-[14px] leading-relaxed text-navy-600">
				Tenant and permission checks are not left to individual controllers. A request has to survive the same
				sequence every time, and a failure at any step stops it before business data is touched.
			</p>
		</div>
		<div class="space-y-3">
			{#each model as step (step.n)}
				<div class="card flex gap-4 p-5">
					<span class="mono mt-0.5 text-[12px] font-semibold text-brand-600">{step.n}</span>
					<div>
						<h3 class="text-[14px] font-semibold text-navy-900">{step.title}</h3>
						<p class="mt-1.5 text-[12.5px] leading-relaxed text-navy-500">{step.body}</p>
					</div>
				</div>
			{/each}
		</div>
	</div>
</section>

<section class="border-y border-navy-200 bg-navy-50/70">
	<div class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
		<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Sessions and accounts</p>
		<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950">Credentials with a short memory</h2>
		<div class="mt-8 grid gap-4 sm:grid-cols-2">
			{#each sessions as item (item.title)}
				<article class="card p-5">
					<div class="flex items-center gap-2.5">
						<span class="flex size-8 items-center justify-center rounded-lg bg-white text-brand-600 ring-1 ring-navy-200">
							<Icon name={item.icon} size={16} />
						</span>
						<h3 class="text-[13.5px] font-semibold text-navy-900">{item.title}</h3>
					</div>
					<p class="mt-2.5 text-[12.5px] leading-relaxed text-navy-500">{item.body}</p>
				</article>
			{/each}
		</div>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 py-16 lg:px-8">
	<div class="grid gap-10 lg:grid-cols-2 lg:items-start">
		<div>
			<p class="text-[11px] font-semibold tracking-[0.1em] text-brand-700 uppercase">Boundaries</p>
			<h2 class="mt-3 text-3xl font-semibold tracking-[-0.02em] text-navy-950">What we can state precisely</h2>
			<p class="mt-4 text-[14px] leading-relaxed text-navy-600">
				Security claims are only useful when they are specific. These are the guarantees this build implements and
				the gaps it admits.
			</p>
			<div class="mt-6 rounded-xl border border-warning-200 bg-warning-50 p-4">
				<p class="text-[12.5px] font-semibold text-warning-800">Known gap</p>
				<p class="mt-1 text-[12.5px] leading-relaxed text-warning-700">
					This build does not send email. Invitation, verification and password-reset links are generated by
					the API and shown in the interface, so the person who needs the link has to receive it another way.
				</p>
			</div>
		</div>
		<ul class="space-y-3">
			{#each boundaries as item (item)}
				<li class="flex items-start gap-2.5 rounded-lg border border-navy-200 bg-white px-4 py-3 text-[12.5px] leading-relaxed text-navy-600">
					<Icon name="check" size={15} class="mt-0.5 shrink-0 text-success-600" />
					<span>{item}</span>
				</li>
			{/each}
		</ul>
	</div>
</section>

<section class="mx-auto max-w-7xl px-5 pb-20 lg:px-8">
	<div class="rounded-2xl border border-navy-200 bg-white px-6 py-10 sm:px-10">
		<div class="grid gap-6 lg:grid-cols-[1fr_auto] lg:items-center">
			<div>
				<h2 class="text-2xl font-semibold tracking-[-0.02em] text-navy-950">Need a security review?</h2>
				<p class="mt-2 max-w-2xl text-[14px] leading-relaxed text-navy-600">
					Tell us about your deployment model, data residency and identity requirements. We will walk through the
					request path and the known gaps rather than send a generic questionnaire.
				</p>
			</div>
			<Button href="/contact" size="lg">Talk to us</Button>
		</div>
	</div>
</section>
