<script lang="ts">
	import { page } from '$app/state';
	import Logo from '#lib/components/Logo.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';

	const links = [
		{ href: '/features', label: 'Features' },
		{ href: '/security', label: 'Security' },
		{ href: '/pricing', label: 'Pricing' },
		{ href: '/about', label: 'About' },
		{ href: '/contact', label: 'Contact' }
	];

	let open = $state(false);
	const path = $derived(page.url.pathname);
</script>

<header class="sticky top-0 z-40 border-b border-navy-200/80 bg-white/90 backdrop-blur-md">
	<div class="mx-auto flex h-16 max-w-7xl items-center justify-between gap-6 px-5 lg:px-8">
		<div class="flex items-center gap-10">
			<Logo />
			<nav class="hidden items-center gap-1 md:flex" aria-label="Main">
				{#each links as link (link.href)}
					<a
						href={link.href}
						class="rounded-lg px-3 py-2 text-[13.5px] font-medium transition-colors {path === link.href
							? 'bg-brand-50 text-brand-700'
							: 'text-navy-600 hover:bg-navy-50 hover:text-navy-900'}"
					>
						{link.label}
					</a>
				{/each}
			</nav>
		</div>
		<div class="hidden items-center gap-2 md:flex">
			<Button href="/login" variant="ghost" size="sm">Sign in</Button>
			<Button href="/register" size="sm">
				Start free
				<Icon name="arrowRight" size={15} />
			</Button>
		</div>
		<button
			type="button"
			class="rounded-lg p-2 text-navy-600 hover:bg-navy-100 md:hidden"
			onclick={() => (open = !open)}
			aria-expanded={open}
			aria-label="Toggle menu"
		>
			<Icon name={open ? 'x' : 'menu'} size={21} />
		</button>
	</div>
	{#if open}
		<div class="border-t border-navy-200 bg-white px-5 py-4 md:hidden">
			<nav class="flex flex-col gap-1" aria-label="Mobile">
				{#each links as link (link.href)}
					<a
						href={link.href}
						class="rounded-lg px-3 py-2.5 text-sm font-medium text-navy-700 hover:bg-navy-50"
						onclick={() => (open = false)}
					>
						{link.label}
					</a>
				{/each}
			</nav>
			<div class="mt-4 grid grid-cols-2 gap-2">
				<Button href="/login" variant="secondary" size="md">Sign in</Button>
				<Button href="/register" size="md">Start free</Button>
			</div>
		</div>
	{/if}
</header>
