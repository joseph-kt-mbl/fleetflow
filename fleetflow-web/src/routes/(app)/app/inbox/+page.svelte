<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { toast } from 'svelte-sonner';
	import { getNotifications, markNotificationRead } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import { can, type Notification } from '#lib/contract';
	import { relativeTime } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Tabs from '#lib/components/ui/Tabs.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';

	let tab = $state<'all' | 'unread'>('all');
	let page = $state(0);
	const size = 20;

	const queryClient = useQueryClient();

	const query = createQuery(() => ({
		queryKey: qk.notifications({ unreadOnly: tab === 'unread', page, size }),
		queryFn: () => getNotifications({ unreadOnly: tab === 'unread', page, size })
	}));

	const unread = createQuery(() => ({
		queryKey: [...qk.notifications({}), 'unread-count'],
		queryFn: () => getNotifications({ unreadOnly: true, page: 0, size: 1 }).then((r) => r.totalElements),
		refetchInterval: 60_000
	}));

	const markRead = createMutation(() => ({
		mutationFn: (id: string) => markNotificationRead(id),
		onSuccess: () => {
			queryClient.invalidateQueries({ queryKey: ['notifications'] });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not mark as read')
	}));

	const tabs = $derived([
		{ value: 'all', label: 'All' },
		{ value: 'unread', label: `Unread${unread.data ? ` (${unread.data})` : ''}` }
	]);

	function iconFor(n: Notification): string {
		switch (n.type) {
			case 'ASSIGNMENT_CREATED':
				return 'route';
			case 'ASSIGNMENT_CANCELLED':
				return 'ban';
			case 'SHIPMENT_STATUS':
				return 'package';
			default:
				return 'bell';
		}
	}

	function toneFor(n: Notification): 'brand' | 'success' | 'warning' | 'danger' | 'neutral' {
		if (n.type === 'ASSIGNMENT_CANCELLED') return 'danger';
		if (n.type === 'ASSIGNMENT_CREATED') return 'brand';
		if (/delivered/i.test(n.message)) return 'success';
		if (/failed|cancelled|on hold/i.test(n.message)) return 'warning';
		return 'neutral';
	}

	function linkFor(n: Notification): string | null {
		if (n.referenceType === 'Shipment' && n.referenceId && can(session.role, 'shipment:read')) {
			return `/app/shipments/${n.referenceId}`;
		}
		if (n.referenceType === 'Assignment') {
			if (session.role === 'DRIVER') return '/app/my-work';
			if (can(session.role, 'dispatch:read')) return '/app/dispatch';
		}
		if (n.referenceType === 'Shipment' && session.role === 'DRIVER') return '/app/my-work';
		return null;
	}
</script>

<svelte:head>
	<title>Inbox · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Inbox"
	eyebrow="Notifications"
	description="Assignment and shipment updates addressed to you. Only you see these messages."
>
	<Button variant="secondary" size="sm" onclick={() => { query.refetch(); unread.refetch(); }} loading={query.isFetching}>
		<Icon name="refresh" size={14} /> Refresh
	</Button>
</PageHeader>

<div class="mb-4 flex flex-wrap items-center gap-2">
	<Badge tone={(unread.data ?? 0) > 0 ? 'brand' : 'neutral'} label={`${unread.data ?? 0} unread`} />
	{#if tab === 'unread' && (query.data?.content.length ?? 0) > 0}
		<span class="text-[11.5px] text-navy-400">Showing unread only</span>
	{/if}
</div>

<Card padded={false}>
	<div class="border-b border-navy-200 px-4 pt-3">
		<Tabs bind:value={tab} items={tabs} onchange={() => (page = 0)} ariaLabel="Filter notifications" />
	</div>

	{#if query.isPending}
		<div class="p-5"><Skeleton rows={6} /></div>
	{:else if query.isError}
		<div class="p-5"><ErrorState error={query.error} retry={() => query.refetch()} /></div>
	{:else if (query.data?.content.length ?? 0) === 0}
		<EmptyState
			icon="inbox"
			title={tab === 'unread' ? 'You are all caught up' : 'No notifications yet'}
			description={tab === 'unread'
				? 'New assignment and shipment updates will appear here.'
				: 'When dispatch assigns work or a shipment changes status, you will be notified here.'}
		>
			{#snippet action()}
				{#if tab === 'unread'}
					<Button variant="secondary" size="sm" onclick={() => (tab = 'all')}>View all notifications</Button>
				{/if}
			{/snippet}
		</EmptyState>
	{:else}
		<ul class="divide-y divide-navy-100">
			{#each query.data?.content ?? [] as n (n.id)}
				{@const href = linkFor(n)}
				<li class="group relative px-4 py-3.5 {n.read ? 'bg-white' : 'bg-brand-50/40'}">
					<div class="flex items-start gap-3">
						<span
							class="mt-0.5 flex size-8 shrink-0 items-center justify-center rounded-lg {n.read
								? 'bg-navy-100 text-navy-500'
								: 'bg-brand-100 text-brand-700'}"
						>
							<Icon name={iconFor(n)} size={15} />
						</span>
						<div class="min-w-0 flex-1">
							<div class="flex flex-wrap items-center gap-2">
								<p class="text-[13px] font-semibold text-navy-900">{n.title}</p>
								<Badge tone={toneFor(n)} label={n.type.replaceAll('_', ' ').toLowerCase()} dot={false} />
								{#if !n.read}<span class="size-1.5 rounded-full bg-brand-600" aria-label="Unread"></span>{/if}
							</div>
							<p class="mt-1 text-[12.5px] leading-relaxed text-navy-600">{n.message}</p>
							<div class="mt-1.5 flex flex-wrap items-center gap-3 text-[11.5px] text-navy-400">
								<span>{relativeTime(n.createdAt)}</span>
								{#if href}
									<a href={href} class="font-medium text-brand-700 hover:underline">Open {n.referenceType?.toLowerCase()}</a>
								{/if}
							</div>
						</div>
						{#if !n.read}
							<Button
								variant="ghost"
								size="sm"
								class="shrink-0"
								loading={markRead.isPending}
								disabled={markRead.isPending}
								onclick={() => markRead.mutate(n.id)}
								title="Mark as read"
							>
								<Icon name="check" size={14} /> <span class="hidden sm:inline">Mark read</span>
							</Button>
						{/if}
					</div>
				</li>
			{/each}
		</ul>
		{#if query.data && query.data.totalPages > 1}
			<div class="flex items-center justify-between border-t border-navy-200 px-4 py-3 text-[12px] text-navy-500">
				<span>Page {query.data.page + 1} of {query.data.totalPages}</span>
				<div class="flex gap-2">
					<Button variant="secondary" size="sm" disabled={page === 0} onclick={() => (page -= 1)}>
						<Icon name="chevronLeft" size={13} /> Previous
					</Button>
					<Button variant="secondary" size="sm" disabled={page + 1 >= query.data.totalPages} onclick={() => (page += 1)}>
						Next <Icon name="chevronRight" size={13} />
					</Button>
				</div>
			</div>
		{/if}
	{/if}
</Card>

<p class="mt-4 text-[11.5px] text-navy-400">
	Notifications are generated by the backend when assignments are created or cancelled and when shipments change
	status. There is no email delivery in this build.
</p>
