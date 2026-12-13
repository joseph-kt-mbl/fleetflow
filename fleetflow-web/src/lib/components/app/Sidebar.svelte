<script lang="ts">
	import { page } from '$app/state';
	import { navFor, ROLE_LABEL } from '#lib/contract';
	import { session } from '#lib/session.svelte';
	import Logo from '#lib/components/Logo.svelte';
	import Avatar from '#lib/components/ui/Avatar.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Button from '#lib/components/ui/Button.svelte';

	let { open = $bindable(false), onsignout }: { open?: boolean; onsignout: () => void } = $props();

	const sections = $derived(navFor(session.role));
	const path = $derived(page.url.pathname);

	function isActive(href: string, exact?: boolean) {
		if (path === href) return true;
		if (exact) return false;
		return path.startsWith(`${href}/`);
	}
</script>

{#if open}
	<button
		type="button"
		class="fixed inset-0 z-40 bg-navy-950/45 backdrop-blur-[1px] lg:hidden"
		aria-label="Close navigation"
		onclick={() => (open = false)}
	></button>
{/if}

<aside
	class="fixed inset-y-0 left-0 z-50 flex w-[262px] flex-col bg-navy-950 text-navy-200 transition-transform duration-200 lg:z-30 lg:translate-x-0 {open
		? 'translate-x-0'
		: '-translate-x-full'}"
	aria-label="Workspace navigation"
>
	<div class="flex h-16 shrink-0 items-center justify-between px-4">
		<Logo dark href="/app/dashboard" />
		<button
			type="button"
			class="rounded-md p-1.5 text-navy-400 hover:bg-white/10 hover:text-white lg:hidden"
			onclick={() => (open = false)}
			aria-label="Close navigation"
		>
			<Icon name="x" size={18} />
		</button>
	</div>

	<div class="mx-3 mb-3 rounded-lg border border-white/8 bg-white/4 px-3 py-2.5">
		<p class="text-[10px] font-semibold tracking-[0.09em] text-navy-500 uppercase">Workspace</p>
		<p class="mt-0.5 truncate text-[13px] font-semibold text-white" title={session.tenantName}>
			{session.tenantName}
		</p>
		{#if session.role}
			<p class="mt-0.5 text-[11px] text-navy-400">{ROLE_LABEL[session.role]}</p>
		{/if}
	</div>

	<nav class="scrollbar-thin flex-1 overflow-y-auto px-3 pb-3">
		{#each sections as section (section.title)}
			<div class="mb-5">
				<p class="mb-1.5 px-3 text-[10px] font-semibold tracking-[0.1em] text-navy-500 uppercase">
					{section.title}
				</p>
				<ul class="space-y-0.5">
					{#each section.items as item (item.href)}
						<li>
							<a
								href={item.href}
								class="nav-link {isActive(item.href, item.exact) ? 'nav-link-active' : ''}"
								onclick={() => (open = false)}
								aria-current={isActive(item.href, item.exact) ? 'page' : undefined}
							>
								<Icon name={item.icon} size={17} />
								<span>{item.label}</span>
							</a>
						</li>
					{/each}
				</ul>
			</div>
		{/each}

		{#if sections.length === 0}
			<p class="px-3 text-[12px] leading-relaxed text-navy-400">
				Your role has no workspace sections. Use the links in the top bar.
			</p>
		{/if}
	</nav>

	<div class="border-t border-white/8 p-3">
		<div class="flex items-center gap-2.5 rounded-lg px-2 py-2">
			<Avatar name={session.userName || session.email} size="sm" />
			<div class="min-w-0 flex-1">
				<p class="truncate text-[12.5px] font-semibold text-white">{session.userName || 'Signed in'}</p>
				<p class="truncate text-[11px] text-navy-400">{session.email}</p>
			</div>
			<button
				type="button"
				class="rounded-md p-1.5 text-navy-400 transition-colors hover:bg-white/10 hover:text-white"
				title="Sign out"
				aria-label="Sign out"
				onclick={onsignout}
			>
				<Icon name="logout" size={16} />
			</button>
		</div>
		<div class="mt-1 flex gap-1">
			<Button href="/app/settings" variant="ghost" size="sm" class="flex-1 text-navy-300 hover:bg-white/6 hover:text-white">
				<Icon name="settings" size={14} />
				Settings
			</Button>
			<Button href="/app/inbox" variant="ghost" size="sm" class="flex-1 text-navy-300 hover:bg-white/6 hover:text-white">
				<Icon name="inbox" size={14} />
				Inbox
			</Button>
		</div>
	</div>
</aside>
