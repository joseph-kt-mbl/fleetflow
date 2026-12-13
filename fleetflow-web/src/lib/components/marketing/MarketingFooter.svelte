<script lang="ts">
	import { dev } from '$app/env';
	import Logo from '#lib/components/Logo.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';

	const year = new Date().getFullYear();
</script>

<footer class="border-t border-navy-800 bg-navy-950 text-navy-300">
	<div class="mx-auto max-w-7xl px-5 py-14 lg:px-8">
		<div class="grid gap-10 md:grid-cols-[1.4fr_1fr_1fr_1fr]">
			<div>
				<Logo dark />
				<p class="mt-4 max-w-xs text-[13px] leading-relaxed text-navy-400">
					The operations workspace for dispatch, fleet, delivery tracking and billing — built around strict
					tenant isolation.
				</p>
				<a
					href="/app/dashboard"
					class="mt-5 inline-flex items-center gap-1.5 text-[13px] font-medium text-brand-300 hover:text-brand-200"
				>
					Open the app
					<Icon name="arrowRight" size={14} />
				</a>
			</div>
			<div>
				<h3 class="text-[11px] font-semibold tracking-[0.09em] text-navy-500 uppercase">Product</h3>
				<ul class="mt-4 space-y-2.5 text-[13px]">
					<li><a class="hover:text-white" href="/features">Features</a></li>
					<li><a class="hover:text-white" href="/security">Security</a></li>
					<li><a class="hover:text-white" href="/pricing">Pricing</a></li>
					{#if dev}
						<li><a class="hover:text-white" href="/design">Design system</a></li>
						<li><a class="hover:text-white" href="/dev/inspector">Inspector</a></li>
					{/if}
				</ul>
			</div>
			<div>
				<h3 class="text-[11px] font-semibold tracking-[0.09em] text-navy-500 uppercase">Company</h3>
				<ul class="mt-4 space-y-2.5 text-[13px]">
					<li><a class="hover:text-white" href="/about">About</a></li>
					<li><a class="hover:text-white" href="/contact">Contact</a></li>
					<li><a class="hover:text-white" href="/legal/terms">Terms</a></li>
					<li><a class="hover:text-white" href="/legal/privacy">Privacy</a></li>
				</ul>
			</div>
			<div>
				<h3 class="text-[11px] font-semibold tracking-[0.09em] text-navy-500 uppercase">Workspace</h3>
				<ul class="mt-4 space-y-2.5 text-[13px]">
					<li><a class="hover:text-white" href="/login">Sign in</a></li>
					<li><a class="hover:text-white" href="/register">Create a company</a></li>
					<li><a class="hover:text-white" href="/select-workspace">Switch workspace</a></li>
				</ul>
			</div>
		</div>
		<div class="mt-12 flex flex-wrap items-center justify-between gap-3 border-t border-navy-800 pt-6 text-[12px] text-navy-500">
			<p>© {year} FleetFlow. All rights reserved.</p>
			<p>Built for real logistics operations — no demo data, no fake metrics.</p>
		</div>
	</div>
</footer>
