<script lang="ts">
	import { createQuery } from '@tanstack/svelte-query';
	import { getAudit } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import { can } from '#lib/contract';
	import { formatDateTime, relativeTime } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import SearchInput from '#lib/components/ui/SearchInput.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import type { Tone } from '#lib/contract';

	let page = $state(0);
	const size = 30;
	let search = $state('');

	const allowed = $derived(can(session.role, 'audit:read'));

	const query = createQuery(() => ({
		queryKey: qk.audit(page),
		queryFn: () => getAudit({ page, size }),
		enabled: allowed
	}));

	const rows = $derived.by(() => {
		const content = query.data?.content ?? [];
		const needle = search.trim().toLowerCase();
		if (!needle) return content;
		return content.filter((entry) =>
			[entry.action, entry.targetType, entry.targetId, entry.details ?? '', entry.actorUserId ?? '']
				.join(' ')
				.toLowerCase()
				.includes(needle)
		);
	});

	function toneFor(action: string): Tone {
		if (action.includes('CANCELLED') || action.includes('REVOKED') || action.includes('SUSPENDED')) return 'danger';
		if (action.includes('CREATED') || action.includes('ACCEPTED') || action.includes('ISSUED')) return 'success';
		if (action.includes('UPDATED') || action.includes('ASSIGNED')) return 'brand';
		if (action.includes('INVITED')) return 'warning';
		return 'neutral';
	}
</script>

<svelte:head>
	<title>Audit log · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Audit log"
	eyebrow="Admin"
	description="An append-only record of significant changes in this workspace, newest first."
>
	{#if allowed}
		<Button variant="secondary" size="sm" onclick={() => query.refetch()} loading={query.isFetching}>
			<Icon name="refresh" size={14} /> Refresh
		</Button>
	{/if}
</PageHeader>

{#if !allowed}
	<Card>
		<Alert tone="neutral" icon="lock" title="Audit access is restricted">
			Only company owners and admins can read the audit log. Ask an admin if you need a specific event reviewed.
		</Alert>
	</Card>
{:else}
	<Card padded={false}>
		<div class="flex flex-wrap items-center justify-between gap-3 border-b border-navy-100 px-4 py-3">
			<SearchInput bind:value={search} placeholder="Search action, target or details…" class="w-full sm:w-80" />
			<p class="text-[11.5px] text-navy-400">
				{search.trim() ? `Filtering ${query.data?.content.length ?? 0} loaded events` : `${query.data?.totalElements ?? 0} events`}
			</p>
		</div>

		{#if query.isPending}
			<div class="p-5"><Skeleton rows={8} /></div>
		{:else if query.isError}
			<div class="p-5"><ErrorState error={query.error} retry={() => query.refetch()} /></div>
		{:else if rows.length === 0}
			<EmptyState
				icon="file"
				title={search.trim() ? 'No events match' : 'No audit events yet'}
				description={search.trim()
					? 'Try a different action or target.'
					: 'Events are recorded as people create, change and complete work.'}
			>
				{#snippet action()}
					{#if search.trim()}
						<Button variant="secondary" size="sm" onclick={() => (search = '')}>Clear search</Button>
					{/if}
				{/snippet}
			</EmptyState>
		{:else}
			<div class="table-wrap">
				<table class="table">
					<thead>
						<tr>
							<th>When</th>
							<th>Action</th>
							<th>Target</th>
							<th>Details</th>
							<th>Actor</th>
						</tr>
					</thead>
					<tbody>
						{#each rows as entry (entry.id)}
							<tr>
								<td class="whitespace-nowrap">
									<p class="text-[12px] text-navy-800">{relativeTime(entry.createdAt)}</p>
									<p class="text-[10.5px] text-navy-400" title={formatDateTime(entry.createdAt)}>
										{formatDateTime(entry.createdAt)}
									</p>
								</td>
								<td>
									<Badge tone={toneFor(entry.action)} label={entry.action.replaceAll('_', ' ').toLowerCase()} dot={false} />
								</td>
								<td class="whitespace-nowrap">
									<p class="text-[12px] font-medium text-navy-800">{entry.targetType}</p>
									<p class="mono text-[10.5px] text-navy-400">{entry.targetId.slice(0, 12)}{entry.targetId.length > 12 ? '…' : ''}</p>
								</td>
								<td class="max-w-72">
									<p class="truncate text-[12px] text-navy-600" title={entry.details ?? ''}>{entry.details ?? '—'}</p>
								</td>
								<td class="whitespace-nowrap">
									{#if entry.actorUserId}
										<span class="mono text-[10.5px] text-navy-400">{entry.actorUserId.slice(0, 8)}…</span>
									{:else}
										<span class="text-[11.5px] text-navy-400">System</span>
									{/if}
								</td>
							</tr>
						{/each}
					</tbody>
				</table>
			</div>
			{#if query.data && query.data.totalPages > 1}
				<div class="flex items-center justify-between border-t border-navy-200 px-4 py-3 text-[12px] text-navy-500">
					<span>Page {query.data.page + 1} of {query.data.totalPages} · {query.data.totalElements} events</span>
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
{/if}
