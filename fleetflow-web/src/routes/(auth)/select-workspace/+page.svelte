<script lang="ts">
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { session } from '#lib/session.svelte';
	import { authHome } from '#lib/auth';
	import { ROLE_DESCRIPTION, ROLE_LABEL } from '#lib/contract';
	import AuthHeading from '#lib/components/auth/AuthHeading.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Spinner from '#lib/components/ui/Spinner.svelte';

	let checking = $state(true);
	let selecting = $state<string | null>(null);
	let error = $state<unknown>(null);

	onMount(async () => {
		await session.init();
		if (!session.loggedIn) {
			await goto(`/login?next=${encodeURIComponent('/select-workspace')}`, { replace: true });
			return;
		}
		if (session.platformAdmin) {
			await goto('/platform/tenants', { replace: true });
			return;
		}
		checking = false;
	});

	async function choose(tenantId: string) {
		selecting = tenantId;
		error = null;
		try {
			const response = await session.selectWorkspace(tenantId);
			await goto(authHome(response), { replace: true });
		} catch (err) {
			error = err;
		} finally {
			selecting = null;
		}
	}
</script>

<svelte:head>
	<title>Choose a workspace · FleetFlow</title>
	<meta name="robots" content="noindex, nofollow" />
</svelte:head>

{#if checking}
	<div class="flex items-center gap-2.5 text-[13px] font-medium text-navy-500">
		<Spinner size={16} /> Loading your workspaces…
	</div>
{:else}
	<AuthHeading
		title="Choose a workspace"
		description="Your account belongs to more than one company. Pick the one to work in — the token carries exactly one tenant."
	/>

	{#if error}<div class="mb-4"><ErrorState {error} /></div>{/if}

	<div class="space-y-2.5">
		{#each session.workspaces as workspace (workspace.tenantId)}
			<button
				type="button"
				class="card flex w-full items-center gap-3 p-4 text-left transition-colors hover:border-brand-300 hover:bg-brand-50/40 disabled:opacity-60"
				onclick={() => choose(workspace.tenantId)}
				disabled={selecting !== null}
			>
				<span class="flex size-10 shrink-0 items-center justify-center rounded-lg bg-navy-900 text-[13px] font-semibold text-white">
					{workspace.tenantName.slice(0, 2).toUpperCase()}
				</span>
				<span class="min-w-0 flex-1">
					<span class="block truncate text-[14px] font-semibold text-navy-900">{workspace.tenantName}</span>
					<span class="block text-[12px] text-navy-500">{ROLE_LABEL[workspace.role]} · {ROLE_DESCRIPTION[workspace.role]}</span>
				</span>
				{#if selecting === workspace.tenantId}
					<Spinner size={16} />
				{:else}
					<Icon name="arrowRight" size={16} class="text-navy-400" />
				{/if}
			</button>
		{/each}
	</div>

	{#if session.workspaces.length === 0}
		<Alert tone="warning" title="No workspaces found">
			Your account is not an active member of a company workspace. Ask an owner for an invitation.
		</Alert>
	{/if}

	<div class="mt-6 flex items-center justify-between text-[12.5px]">
		<a href="/app/settings" class="font-medium text-brand-700 hover:underline">Account settings</a>
		<Button
			variant="ghost"
			size="sm"
			onclick={async () => {
				await session.signOut();
				await goto('/login');
			}}
		>
			<Icon name="logout" size={14} /> Sign out
		</Button>
	</div>
{/if}
