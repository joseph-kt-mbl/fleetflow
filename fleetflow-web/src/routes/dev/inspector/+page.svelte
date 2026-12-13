<script lang="ts">
	import { onMount } from 'svelte';
	import { clearCalls, subscribeCalls, type CallEntry } from '#lib/api';
	import { session } from '#lib/session.svelte';
	import { ROLE_LABEL } from '#lib/contract';
	import { formatTime, relativeTime } from '#lib/utils';
	import Card from '#lib/components/ui/Card.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import SearchInput from '#lib/components/ui/SearchInput.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';

	let entries = $state<CallEntry[]>([]);
	let filter = $state('');
	let onlyErrors = $state(false);

	onMount(() => {
		const unsubscribe = subscribeCalls((next) => (entries = next));
		session.init();
		return unsubscribe;
	});

	const rows = $derived.by(() => {
		const needle = filter.trim().toLowerCase();
		return entries.filter((entry) => {
			if (onlyErrors && !entry.errorCode) return false;
			if (!needle) return true;
			return [entry.method, entry.path, entry.errorCode ?? '', String(entry.status ?? '')]
				.join(' ')
				.toLowerCase()
				.includes(needle);
		});
	});

	const stats = $derived.by(() => {
		const total = entries.length;
		const errors = entries.filter((e) => e.errorCode).length;
		const avg = total ? Math.round(entries.reduce((sum, e) => sum + e.ms, 0) / total) : 0;
		return { total, errors, avg };
	});
</script>

<svelte:head>
	<title>Inspector · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

<div class="min-h-dvh bg-navy-50">
	<header class="border-b border-navy-800 bg-navy-950 text-white">
		<div class="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-5 py-5 lg:px-8">
			<div>
				<p class="text-[10.5px] font-semibold tracking-[0.1em] text-brand-300 uppercase">Dev only · hidden</p>
				<h1 class="mt-1 text-xl font-semibold">Request inspector</h1>
			</div>
			<div class="flex flex-wrap items-center gap-2">
				<Button href="/app/dashboard" variant="secondary" size="sm">Workspace</Button>
				<Button href="/design" variant="secondary" size="sm">Design system</Button>
				<Button variant="secondary" size="sm" onclick={clearCalls}>
					<Icon name="x" size={13} /> Clear
				</Button>
			</div>
		</div>
	</header>

	<main class="mx-auto max-w-7xl space-y-5 px-5 py-6 lg:px-8">
		<div class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
			<div class="card p-4">
				<p class="text-[11.5px] text-navy-500">Recorded calls</p>
				<p class="mt-1 text-2xl font-semibold text-navy-900">{stats.total}</p>
			</div>
			<div class="card p-4">
				<p class="text-[11.5px] text-navy-500">Errors</p>
				<p class="mt-1 text-2xl font-semibold {stats.errors > 0 ? 'text-danger-600' : 'text-navy-900'}">{stats.errors}</p>
			</div>
			<div class="card p-4">
				<p class="text-[11.5px] text-navy-500">Average latency</p>
				<p class="mt-1 text-2xl font-semibold text-navy-900">{stats.avg} ms</p>
			</div>
			<div class="card p-4">
				<p class="text-[11.5px] text-navy-500">Session</p>
				<div class="mt-1.5">
					{#if session.loggedIn}
						<Badge tone="success" label="Signed in" />
					{:else}
						<Badge tone="neutral" label="No session" />
					{/if}
				</div>
			</div>
		</div>

		<div class="grid gap-5 lg:grid-cols-[1fr_320px]">
			<Card padded={false}>
				<div class="flex flex-wrap items-center justify-between gap-3 border-b border-navy-200 px-4 py-3">
					<SearchInput bind:value={filter} placeholder="Filter method, path, status, error…" class="w-full sm:w-80" />
					<label class="flex items-center gap-2 text-[12px] text-navy-600">
						<input type="checkbox" bind:checked={onlyErrors} class="size-4 rounded border-navy-300" />
						Errors only
					</label>
				</div>

				{#if rows.length === 0}
					<EmptyState
						icon="server"
						title={entries.length === 0 ? 'No API calls recorded yet' : 'No calls match'}
						description={entries.length === 0
							? 'Use the workspace in this tab. Every API request is logged here with its status and correlation id.'
							: 'Clear the filter or turn off “errors only”.'}
					/>
				{:else}
					<div class="table-wrap">
						<table class="table">
							<thead>
								<tr>
									<th>Time</th>
									<th>Method</th>
									<th>Path</th>
									<th>Status</th>
									<th class="text-right">Latency</th>
									<th>Error / correlation</th>
								</tr>
							</thead>
							<tbody>
								{#each rows as entry (entry.id)}
									<tr>
										<td class="whitespace-nowrap">
											<p class="text-[12px] text-navy-700">{formatTime(entry.at)}</p>
											<p class="text-[10.5px] text-navy-400">{relativeTime(entry.at)}</p>
										</td>
										<td>
											<span class="mono text-[11px] font-semibold text-navy-700">{entry.method}</span>
										</td>
										<td class="max-w-72">
											<p class="mono truncate text-[11.5px] text-navy-800" title={entry.path}>{entry.path}</p>
										</td>
										<td>
											{#if entry.status == null}
												<Badge tone="danger" label="network" dot={false} />
											{:else if entry.status >= 500}
												<Badge tone="danger" label={String(entry.status)} dot={false} />
											{:else if entry.status >= 400}
												<Badge tone="warning" label={String(entry.status)} dot={false} />
											{:else}
												<Badge tone="success" label={String(entry.status)} dot={false} />
											{/if}
										</td>
										<td class="whitespace-nowrap text-right">
											<span class="text-[11.5px] {entry.ms > 800 ? 'font-semibold text-warning-600' : 'text-navy-500'}">{entry.ms} ms</span>
										</td>
										<td class="max-w-56">
											{#if entry.errorCode}
												<p class="mono truncate text-[10.5px] font-semibold text-danger-600">{entry.errorCode}</p>
											{/if}
											{#if entry.correlationId}
												<p class="mono truncate text-[10px] text-navy-400" title={entry.correlationId}>{entry.correlationId}</p>
											{/if}
											{#if !entry.errorCode && !entry.correlationId}
												<span class="text-[11px] text-navy-400">—</span>
											{/if}
										</td>
									</tr>
								{/each}
							</tbody>
						</table>
					</div>
				{/if}
			</Card>

			<div class="space-y-5">
				<Card title="Session snapshot">
					<dl class="space-y-2.5 text-[12px]">
						<div class="flex items-center justify-between gap-3">
							<dt class="text-navy-500">User</dt>
							<dd class="truncate font-medium text-navy-900">{session.userName || '—'}</dd>
						</div>
						<div class="flex items-center justify-between gap-3">
							<dt class="text-navy-500">Email</dt>
							<dd class="truncate font-medium text-navy-900">{session.email || '—'}</dd>
						</div>
						<div class="flex items-center justify-between gap-3">
							<dt class="text-navy-500">Role</dt>
							<dd class="font-medium text-navy-900">{session.role ? ROLE_LABEL[session.role] : '—'}</dd>
						</div>
						<div class="flex items-center justify-between gap-3">
							<dt class="text-navy-500">Workspace</dt>
							<dd class="truncate font-medium text-navy-900">{session.tenantName}</dd>
						</div>
						<div class="flex items-center justify-between gap-3">
							<dt class="text-navy-500">Tenant id</dt>
							<dd class="mono text-[10px] text-navy-400">{session.tenantId?.slice(0, 12) ?? '—'}…</dd>
						</div>
						<div class="flex items-center justify-between gap-3">
							<dt class="text-navy-500">Access token</dt>
							<dd class="mono text-[10px] text-navy-400">{session.loggedIn ? 'present (hidden)' : 'none'}</dd>
						</div>
					</dl>
				</Card>

				<Card title="How to use">
					<ul class="space-y-2.5 text-[12px] leading-relaxed text-navy-500">
						<li class="flex gap-2"><Icon name="check" size={13} class="mt-0.5 shrink-0 text-success-600" /> Open the workspace in the same tab to record calls.</li>
						<li class="flex gap-2"><Icon name="check" size={13} class="mt-0.5 shrink-0 text-success-600" /> Copy a correlation id when reporting an error.</li>
						<li class="flex gap-2"><Icon name="check" size={13} class="mt-0.5 shrink-0 text-success-600" /> Tokens are never displayed, only their presence.</li>
						<li class="flex gap-2"><Icon name="check" size={13} class="mt-0.5 shrink-0 text-success-600" /> This page is not part of production builds.</li>
					</ul>
				</Card>
			</div>
		</div>
	</main>
</div>
