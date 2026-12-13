<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { toast } from 'svelte-sonner';
	import {
		getInvitations,
		getMembers,
		invite,
		revokeInvitation,
		updateMember
	} from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		INVITATION_STATUS_LABEL,
		MEMBERSHIP_STATUS_LABEL,
		ROLE_DESCRIPTION,
		ROLE_LABEL,
		type InvitationCreated,
		type Member,
		type MembershipStatus,
		type Role
	} from '#lib/contract';
	import { formatDate, formatDateTime } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Avatar from '#lib/components/ui/Avatar.svelte';
	import SearchInput from '#lib/components/ui/SearchInput.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import CopyButton from '#lib/components/ui/CopyButton.svelte';

	const queryClient = useQueryClient();
	const meId = $derived(session.me?.userId ?? '');

	let search = $state('');
	let invitePage = $state(0);
	const pageSize = 20;

	const members = createQuery(() => ({
		queryKey: qk.members,
		queryFn: getMembers
	}));

	const invitations = createQuery(() => ({
		queryKey: qk.invitations(invitePage, pageSize),
		queryFn: () => getInvitations({ page: invitePage, size: pageSize })
	}));

	const filteredMembers = $derived.by(() => {
		const list = members.data ?? [];
		const needle = search.trim().toLowerCase();
		if (!needle) return list;
		return list.filter((m) =>
			[m.name, m.email, ROLE_LABEL[m.role]].join(' ').toLowerCase().includes(needle)
		);
	});

	const pendingInvites = $derived(
		(invitations.data?.content ?? []).filter((i) => i.status === 'PENDING')
	);

	/* ------------------------------------------------------------- invite */

	let inviteOpen = $state(false);
	let inviteEmail = $state('');
	let inviteRole = $state<Role>('DISPATCHER');
	let inviteError = $state<unknown>(null);
	let inviteFieldError = $state('');
	let created = $state<InvitationCreated | null>(null);

	const roleOptions = $derived(
		(Object.entries(ROLE_LABEL) as [Role, string][])
			.filter(([value]) => value !== 'COMPANY_OWNER' || session.role === 'COMPANY_OWNER')
			.map(([value, label]) => ({ value, label }))
	);

	function openInvite() {
		inviteEmail = '';
		inviteRole = 'DISPATCHER';
		inviteError = null;
		inviteFieldError = '';
		created = null;
		inviteOpen = true;
	}

	const sendInvite = createMutation(() => ({
		mutationFn: () => invite({ email: inviteEmail.trim(), role: inviteRole }),
		onSuccess: (result) => {
			created = result;
			queryClient.invalidateQueries({ queryKey: ['invitations'] });
		},
		onError: (err) => (inviteError = err)
	}));

	function runInvite() {
		inviteError = null;
		if (!inviteEmail.trim() || !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(inviteEmail.trim())) {
			inviteFieldError = 'Enter a valid email address.';
			return;
		}
		inviteFieldError = '';
		sendInvite.mutate();
	}

	const inviteLink = $derived(
		created ? `${typeof window !== 'undefined' ? window.location.origin : ''}/accept-invitation?token=${created.token}` : ''
	);

	/* ------------------------------------------------------------- member actions */

	let roleTarget = $state<Member | null>(null);
	let roleOpen = $state(false);
	let roleValue = $state<Role>('DISPATCHER');

	function openRole(member: Member) {
		roleTarget = member;
		roleValue = member.role;
		roleOpen = true;
	}

	const changeRole = createMutation(() => ({
		mutationFn: () => updateMember(roleTarget!.id, { role: roleValue }),
		onSuccess: () => {
			toast.success('Role updated');
			roleOpen = false;
			roleTarget = null;
			queryClient.invalidateQueries({ queryKey: qk.members });
			queryClient.invalidateQueries({ queryKey: ['me'] });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not change the role')
	}));

	let statusTarget = $state<Member | null>(null);
	let statusOpen = $state(false);
	let nextStatus = $state<MembershipStatus>('SUSPENDED');

	function openStatus(member: Member) {
		statusTarget = member;
		nextStatus = member.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
		statusOpen = true;
	}

	const changeStatus = createMutation(() => ({
		mutationFn: () => updateMember(statusTarget!.id, { status: nextStatus }),
		onSuccess: () => {
			toast.success(nextStatus === 'ACTIVE' ? 'Membership reactivated' : 'Membership suspended');
			statusOpen = false;
			statusTarget = null;
			queryClient.invalidateQueries({ queryKey: qk.members });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not update the membership')
	}));

	/* ------------------------------------------------------------- revoke */

	let revokeTarget = $state<{ id: string; email: string } | null>(null);
	let revokeOpen = $state(false);
	const revoke = createMutation(() => ({
		mutationFn: () => revokeInvitation(revokeTarget!.id),
		onSuccess: () => {
			toast.success('Invitation revoked');
			revokeOpen = false;
			revokeTarget = null;
			queryClient.invalidateQueries({ queryKey: ['invitations'] });
		},
		onError: (err) => toast.error(err instanceof Error ? err.message : 'Could not revoke the invitation')
	}));

	/** Only an owner can modify an owner; nobody can modify their own membership. */
	function canManage(member: Member): boolean {
		if (member.userId === meId) return false;
		if (member.role === 'COMPANY_OWNER' && session.role !== 'COMPANY_OWNER') return false;
		return true;
	}
</script>

<svelte:head>
	<title>Team · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Team"
	eyebrow="Admin"
	description="People with access to this workspace. Roles decide what each person can see and do."
>
	<Button variant="secondary" size="sm" onclick={() => { members.refetch(); invitations.refetch(); }} loading={members.isFetching}>
		<Icon name="refresh" size={14} /> Refresh
	</Button>
	<Button size="sm" onclick={openInvite}>
		<Icon name="plus" size={15} /> Invite someone
	</Button>
</PageHeader>

<div class="grid gap-5 lg:grid-cols-3">
	<div class="lg:col-span-2">
		<Card title="Members" description={`${members.data?.length ?? 0} people in this workspace`} padded={false}>
			<div class="border-b border-navy-100 px-4 py-3">
				<SearchInput bind:value={search} placeholder="Search by name, email or role…" class="w-full sm:w-72" />
			</div>
			{#if members.isPending}
				<div class="p-5"><Skeleton rows={6} /></div>
			{:else if members.isError}
				<div class="p-5"><ErrorState error={members.error} retry={() => members.refetch()} /></div>
			{:else if filteredMembers.length === 0}
				<EmptyState icon="users" title="No members match" description="Try a different search." />
			{:else}
				<div class="table-wrap">
					<table class="table">
						<thead>
							<tr>
								<th>Member</th>
								<th>Role</th>
								<th>Status</th>
								<th class="text-right">Actions</th>
							</tr>
						</thead>
						<tbody>
							{#each filteredMembers as member (member.id)}
								<tr>
									<td>
										<div class="flex items-center gap-2.5">
											<Avatar name={member.name || member.email} size="sm" />
											<div class="min-w-0">
												<p class="truncate text-[12.5px] font-medium text-navy-900">
													{member.name || member.email.split('@')[0]}
													{#if member.userId === meId}<span class="ml-1.5 text-[11px] font-normal text-navy-400">you</span>{/if}
												</p>
												<p class="truncate text-[11.5px] text-navy-400">{member.email}</p>
											</div>
										</div>
									</td>
									<td>
										<div class="flex items-center gap-2">
											<Badge tone={member.role === 'COMPANY_OWNER' ? 'dark' : 'neutral'} label={ROLE_LABEL[member.role]} dot={false} />
										</div>
									</td>
									<td>
										<Badge
											tone={member.status === 'ACTIVE' ? 'success' : 'warning'}
											label={MEMBERSHIP_STATUS_LABEL[member.status]}
										/>
									</td>
									<td class="text-right">
										{#if canManage(member)}
											<div class="flex justify-end gap-1.5">
												<Button variant="secondary" size="sm" onclick={() => openRole(member)}>
													<Icon name="shield" size={13} /> Role
												</Button>
												<Button
													variant={member.status === 'ACTIVE' ? 'danger-soft' : 'secondary'}
													size="sm"
													onclick={() => openStatus(member)}
												>
													{member.status === 'ACTIVE' ? 'Suspend' : 'Reactivate'}
												</Button>
											</div>
										{:else}
											<span class="text-[11.5px] text-navy-400">
												{member.userId === meId ? 'Your account' : 'Owner-managed'}
											</span>
										{/if}
									</td>
								</tr>
							{/each}
						</tbody>
					</table>
				</div>
			{/if}
		</Card>
	</div>

	<div class="space-y-5">
		<Card title="Role guide">
			<dl class="space-y-3">
				{#each Object.entries(ROLE_LABEL) as [role, label] (role)}
					<div>
						<dt class="text-[12px] font-semibold text-navy-900">{label}</dt>
						<dd class="mt-0.5 text-[11.5px] leading-relaxed text-navy-500">{ROLE_DESCRIPTION[role as Role]}</dd>
					</div>
				{/each}
			</dl>
		</Card>

		<Card title="Invitations" description="Pending and recent invitations" padded={false}>
			{#if invitations.isPending}
				<div class="p-5"><Skeleton rows={4} /></div>
			{:else if invitations.isError}
				<div class="p-5"><ErrorState error={invitations.error} retry={() => invitations.refetch()} /></div>
			{:else if (invitations.data?.content.length ?? 0) === 0}
				<EmptyState compact icon="mail" title="No invitations yet" description="Invite a colleague to join the workspace." />
			{:else}
				<ul class="divide-y divide-navy-100">
					{#each invitations.data?.content ?? [] as invitation (invitation.id)}
						<li class="px-4 py-3">
							<div class="flex items-start justify-between gap-3">
								<div class="min-w-0">
									<p class="truncate text-[12.5px] font-medium text-navy-900">{invitation.email}</p>
									<p class="mt-0.5 text-[11.5px] text-navy-400">
										{ROLE_LABEL[invitation.role]} · sent {formatDate(invitation.createdAt)}
									</p>
								</div>
								<Badge
									tone={invitation.status === 'PENDING' ? 'warning' : invitation.status === 'ACCEPTED' ? 'success' : 'neutral'}
									label={INVITATION_STATUS_LABEL[invitation.status]}
								/>
							</div>
							{#if invitation.status === 'PENDING'}
								<div class="mt-2 flex items-center justify-between">
									<p class="text-[11px] text-navy-400">Expires {formatDateTime(invitation.expiresAt)}</p>
									<Button
										variant="ghost"
										size="sm"
										onclick={() => { revokeTarget = invitation; revokeOpen = true; }}
									>
										Revoke
									</Button>
								</div>
							{/if}
						</li>
					{/each}
				</ul>
				{#if invitations.data && invitations.data.totalPages > 1}
					<div class="flex items-center justify-between border-t border-navy-200 px-4 py-3 text-[12px] text-navy-500">
						<span>Page {invitations.data.page + 1} of {invitations.data.totalPages}</span>
						<div class="flex gap-2">
							<Button variant="secondary" size="sm" disabled={invitePage === 0} onclick={() => (invitePage -= 1)}>
								<Icon name="chevronLeft" size={13} />
							</Button>
							<Button variant="secondary" size="sm" disabled={invitePage + 1 >= invitations.data.totalPages} onclick={() => (invitePage += 1)}>
								<Icon name="chevronRight" size={13} />
							</Button>
						</div>
					</div>
				{/if}
			{/if}
		</Card>

		{#if pendingInvites.length > 0}
			<Alert tone="neutral" icon="mail">
				{pendingInvites.length} invitation{pendingInvites.length === 1 ? '' : 's'} still pending. Delivery by email
				is not configured in this build, so share the link from the invite dialog manually.
			</Alert>
		{/if}
	</div>
</div>

<!-- invite -->
<Modal
	bind:open={inviteOpen}
	title={created ? 'Invitation created' : 'Invite someone'}
	description={created ? 'Share this link with the invitee. It can be used once.' : 'They will join this workspace with the role you choose.'}
	size="md"
>
	{#if created}
		<div class="space-y-4">
			<div class="rounded-lg border border-success-200 bg-success-50 px-3 py-2.5 text-[12px] text-success-800">
				Invitation sent to <span class="font-semibold">{created.email}</span> as {ROLE_LABEL[created.role]}.
			</div>
			<div>
				<p class="mb-1.5 text-[11px] font-semibold tracking-wide text-navy-400 uppercase">Invitation link</p>
				<div class="flex items-start gap-2">
					<code class="mono block flex-1 break-all rounded-md border border-navy-200 bg-navy-50 px-3 py-2 text-[11.5px] text-navy-700">
						{inviteLink}
					</code>
					<CopyButton text={inviteLink} />
				</div>
				<p class="mt-2 text-[11.5px] text-navy-400">Expires {formatDateTime(created.expiresAt)}.</p>
			</div>
		</div>
	{:else}
		<div class="space-y-4">
			<Field label="Email address" required error={inviteFieldError} htmlFor="invite-email">
				<Input id="invite-email" type="email" bind:value={inviteEmail} placeholder="colleague@company.com" disabled={sendInvite.isPending} />
			</Field>
			<Field label="Role" required htmlFor="invite-role">
				<Select id="invite-role" bind:value={inviteRole} options={roleOptions} disabled={sendInvite.isPending} />
			</Field>
			<p class="rounded-md bg-navy-50 px-3 py-2 text-[11.5px] leading-relaxed text-navy-500">
				<span class="font-medium text-navy-700">{ROLE_LABEL[inviteRole]}:</span>
				{ROLE_DESCRIPTION[inviteRole]}
			</p>
			{#if inviteError}<ErrorState error={inviteError} />{/if}
		</div>
	{/if}
	{#snippet footer()}
		{#if created}
			<Button onclick={() => (inviteOpen = false)}>Done</Button>
		{:else}
			<Button variant="secondary" onclick={() => (inviteOpen = false)}>Cancel</Button>
			<Button onclick={runInvite} loading={sendInvite.isPending} disabled={sendInvite.isPending}>
				Send invitation
			</Button>
		{/if}
	{/snippet}
</Modal>

<!-- role -->
<Modal bind:open={roleOpen} title="Change role" description={roleTarget ? `${roleTarget.name || roleTarget.email}` : ''} size="sm">
	<div class="space-y-4">
		<Field label="Role" required htmlFor="member-role">
			<Select
				id="member-role"
				bind:value={roleValue}
				options={(Object.entries(ROLE_LABEL) as [Role, string][])
					.filter(([value]) => value !== 'COMPANY_OWNER' || session.role === 'COMPANY_OWNER')
					.map(([value, label]) => ({ value, label }))}
				disabled={changeRole.isPending}
			/>
		</Field>
		<p class="text-[11.5px] leading-relaxed text-navy-500">{ROLE_DESCRIPTION[roleValue]}</p>
		<Alert tone="neutral">Role changes take effect on the member's next request.</Alert>
	</div>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (roleOpen = false)}>Cancel</Button>
		<Button
			loading={changeRole.isPending}
			disabled={changeRole.isPending || roleValue === roleTarget?.role}
			onclick={() => changeRole.mutate()}
		>
			Save role
		</Button>
	{/snippet}
</Modal>

<!-- status -->
<Modal
	bind:open={statusOpen}
	title={nextStatus === 'ACTIVE' ? 'Reactivate membership?' : 'Suspend membership?'}
	description={statusTarget ? `${statusTarget.name || statusTarget.email}` : ''}
	size="sm"
>
	{#if nextStatus === 'ACTIVE'}
		<p class="text-[13px] leading-relaxed text-navy-600">
			The member regains access to the workspace with their existing role.
		</p>
	{:else}
		<Alert tone="warning">
			Suspended members cannot sign in to this workspace. Their history and audit entries are kept.
		</Alert>
	{/if}
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (statusOpen = false)}>Cancel</Button>
		<Button
			variant={nextStatus === 'ACTIVE' ? 'primary' : 'danger'}
			loading={changeStatus.isPending}
			disabled={changeStatus.isPending}
			onclick={() => changeStatus.mutate()}
		>
			{nextStatus === 'ACTIVE' ? 'Reactivate' : 'Suspend'}
		</Button>
	{/snippet}
</Modal>

<!-- revoke -->
<Modal bind:open={revokeOpen} title="Revoke this invitation?" description={revokeTarget?.email} size="sm">
	<Alert tone="warning">The link stops working immediately. You can send a new invitation afterwards.</Alert>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (revokeOpen = false)}>Keep invitation</Button>
		<Button variant="danger" loading={revoke.isPending} disabled={revoke.isPending} onclick={() => revoke.mutate()}>
			Revoke
		</Button>
	{/snippet}
</Modal>
