<script lang="ts">
	import { createQuery } from '@tanstack/svelte-query';
	import { qk } from '#lib/queries';
	import { unreadCount } from '#lib/data';
	import { session } from '#lib/session.svelte';
	import { ROLE_LABEL } from '#lib/contract';
	import Avatar from '#lib/components/ui/Avatar.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Button from '#lib/components/ui/Button.svelte';

	let {
		onmenu,
		onsignout,
		showSearch = true
	}: { onmenu: () => void; onsignout: () => void; showSearch?: boolean } = $props();

	const notifications = createQuery(() => ({
		queryKey: [...qk.notifications({}), 'unread-count'],
		queryFn: unreadCount,
		refetchInterval: 60_000
	}));

	let menuOpen = $state(false);
</script>

<header class="sticky top-0 z-30 flex h-16 items-center justify-between gap-4 border-b border-navy-200 bg-white/92 px-4 backdrop-blur-md lg:px-6">
	<div class="flex min-w-0 items-center gap-3">
		<button
			type="button"
			class="rounded-lg p-2 text-navy-600 hover:bg-navy-100 lg:hidden"
			onclick={onmenu}
			aria-label="Open navigation"
		>
			<Icon name="menu" size={20} />
		</button>
		<div class="hidden min-w-0 sm:block">
			<p class="text-[11px] font-medium text-navy-400">Operations workspace</p>
			<p class="truncate text-[13px] font-semibold text-navy-900">{session.tenantName}</p>
		</div>
	</div>

	<div class="flex items-center gap-1.5">
		{#if showSearch}
			<Button href="/app/search" variant="ghost" size="sm" class="hidden text-navy-500 md:inline-flex" title="Search">
				<Icon name="search" size={16} />
				<span class="hidden lg:inline">Search</span>
				<kbd class="ml-1 hidden rounded border border-navy-200 bg-navy-50 px-1.5 py-0.5 text-[10px] font-medium text-navy-400 lg:inline">
					/
				</kbd>
			</Button>
		{/if}

		<a
			href="/app/inbox"
			class="relative rounded-lg p-2 text-navy-500 transition-colors hover:bg-navy-100 hover:text-navy-900"
			title="Inbox"
			aria-label="Inbox{notifications.data ? `, ${notifications.data} unread` : ''}"
		>
			<Icon name="bell" size={18} />
			{#if (notifications.data ?? 0) > 0}
				<span class="absolute top-1 right-1 flex min-w-4 items-center justify-center rounded-full bg-danger-600 px-1 text-[9px] font-bold text-white">
					{(notifications.data ?? 0) > 9 ? '9+' : notifications.data}
				</span>
			{/if}
		</a>

		<div class="relative">
			<button
				type="button"
				class="flex items-center gap-2 rounded-lg px-1.5 py-1.5 transition-colors hover:bg-navy-100"
				onclick={() => (menuOpen = !menuOpen)}
				aria-expanded={menuOpen}
				aria-haspopup="menu"
			>
				<Avatar name={session.userName || session.email} size="sm" />
				<span class="hidden text-left md:block">
					<span class="block max-w-36 truncate text-[12.5px] font-semibold text-navy-900">
						{session.userName || session.email}
					</span>
					<span class="block text-[10.5px] text-navy-400">
						{session.role ? ROLE_LABEL[session.role] : session.platformAdmin ? 'Platform admin' : ''}
					</span>
				</span>
				<Icon name="chevronDown" size={14} class="hidden text-navy-400 md:block" />
			</button>

			{#if menuOpen}
				<button
					type="button"
					class="fixed inset-0 z-10 cursor-default"
					aria-label="Close menu"
					onclick={() => (menuOpen = false)}
				></button>
				<div
					class="absolute right-0 z-20 mt-2 w-60 overflow-hidden rounded-xl border border-navy-200 bg-white shadow-pop"
					role="menu"
				>
					<div class="border-b border-navy-100 px-4 py-3">
						<p class="truncate text-[13px] font-semibold text-navy-900">{session.userName || 'Signed in'}</p>
						<p class="truncate text-[11.5px] text-navy-500">{session.email}</p>
					</div>
					<div class="p-1.5">
						<a href="/app/settings" class="flex items-center gap-2 rounded-md px-2.5 py-2 text-[12.5px] font-medium text-navy-700 hover:bg-navy-50" role="menuitem">
							<Icon name="settings" size={15} /> Workspace settings
						</a>
						<a href="/select-workspace" class="flex items-center gap-2 rounded-md px-2.5 py-2 text-[12.5px] font-medium text-navy-700 hover:bg-navy-50" role="menuitem">
							<Icon name="layers" size={15} /> Switch workspace
						</a>
						<a href="/app/audit" class="flex items-center gap-2 rounded-md px-2.5 py-2 text-[12.5px] font-medium text-navy-700 hover:bg-navy-50" role="menuitem">
							<Icon name="file" size={15} /> Audit log
						</a>
						<div class="my-1 h-px bg-navy-100"></div>
						<button
							type="button"
							class="flex w-full items-center gap-2 rounded-md px-2.5 py-2 text-left text-[12.5px] font-medium text-danger-700 hover:bg-danger-50"
							role="menuitem"
							onclick={() => {
								menuOpen = false;
								onsignout();
							}}
						>
							<Icon name="logout" size={15} /> Sign out
						</button>
					</div>
				</div>
			{/if}
		</div>
	</div>
</header>
