<script lang="ts">
	import type { LayoutProps } from './$types';
	import Logo from '#lib/components/Logo.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import { page } from '$app/state';

	let { children }: LayoutProps = $props();

	const points = [
		{ icon: 'route', text: 'Dispatch with eligibility, capacity and overlap checks' },
		{ icon: 'package', text: 'An explicit shipment lifecycle, audited end to end' },
		{ icon: 'shield', text: 'Your workspace comes from the signed token — never the URL' }
	];
</script>

<div class="grid min-h-dvh bg-white lg:grid-cols-[0.9fr_1.1fr]">
	<aside class="relative hidden overflow-hidden bg-navy-950 lg:flex lg:flex-col lg:justify-between">
		<div class="absolute inset-0 opacity-[0.07]">
			<svg viewBox="0 0 600 900" class="h-full w-full" fill="none" aria-hidden="true">
				<path d="M-40 760C90 700 150 560 120 470S60 300 190 240s240-10 300 110 210 130 280 40" stroke="#93c5fd" stroke-width="2" />
				<path d="M-20 620c120-40 160-170 120-250S50 200 170 120s260 40 300 160 160 140 240 80" stroke="#60a5fa" stroke-width="1.4" stroke-dasharray="6 8" />
				<circle cx="120" cy="470" r="7" fill="#60a5fa" />
				<circle cx="490" cy="350" r="7" fill="#93c5fd" />
				<circle cx="450" cy="110" r="5" fill="#3b82f6" />
			</svg>
		</div>
		<div class="relative z-10 p-10 xl:p-14">
			<Logo dark />
			<div class="mt-20 max-w-md">
				<p class="text-[11px] font-semibold tracking-[0.12em] text-brand-300 uppercase">Calm control tower</p>
				<h2 class="mt-3 text-[32px] leading-tight font-semibold tracking-[-0.025em] text-white">
					The operating surface for your delivery day.
				</h2>
				<p class="mt-4 text-[14px] leading-relaxed text-navy-300">
					One workspace for dispatch, fleet, tracking and billing — with the rules of logistics built in.
				</p>
				<ul class="mt-8 space-y-4">
					{#each points as point (point.text)}
						<li class="flex items-start gap-3">
							<span class="mt-0.5 flex size-7 shrink-0 items-center justify-center rounded-md bg-white/8 text-brand-300 ring-1 ring-white/10">
								<Icon name={point.icon} size={14} />
							</span>
							<span class="text-[13px] leading-relaxed text-navy-300">{point.text}</span>
						</li>
					{/each}
				</ul>
			</div>
		</div>
		<div class="relative z-10 border-t border-white/8 px-10 py-6 xl:px-14">
			<p class="text-[11.5px] text-navy-500">
				No demo tenants. No injected shipments. Your workspace starts empty.
			</p>
		</div>
	</aside>

	<div class="flex min-h-dvh flex-col">
		<header class="flex items-center justify-between border-b border-navy-200 px-5 py-4 lg:hidden">
			<Logo />
			<a href="/" class="inline-flex items-center gap-1.5 text-[12.5px] font-medium text-navy-500 hover:text-navy-900">
				<Icon name="arrowLeft" size={14} />
				Back to site
			</a>
		</header>
		<div class="flex flex-1 items-center justify-center px-5 py-10 sm:px-8">
			<div class="w-full max-w-[430px]">
				{@render children()}
			</div>
		</div>
		<footer class="hidden items-center justify-between border-t border-navy-200 px-8 py-4 text-[11.5px] text-navy-400 lg:flex">
			<span>© {new Date().getFullYear()} FleetFlow</span>
			<div class="flex items-center gap-4">
				<a href="/legal/privacy" class="hover:text-navy-700">Privacy</a>
				<a href="/legal/terms" class="hover:text-navy-700">Terms</a>
				<a href="/security" class="hover:text-navy-700">Security</a>
			</div>
		</footer>
		{#if page.url.pathname !== '/'}
			<a href="/" class="hidden px-8 pb-4 text-[11.5px] text-navy-400 hover:text-navy-700 lg:block">← Back to marketing site</a>
		{/if}
	</div>
</div>
