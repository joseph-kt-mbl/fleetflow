<script lang="ts">
	import { createMutation, createQuery, useQueryClient } from '@tanstack/svelte-query';
	import { toast } from 'svelte-sonner';
	import { createDriver, getDrivers, getMembers, updateDriver } from '#lib/data';
	import { qk } from '#lib/queries';
	import { session } from '#lib/session.svelte';
	import {
		DRIVER_STATUS_LABEL,
		DRIVER_STATUS_TONE,
		can,
		type Driver,
		type DriverStatus
	} from '#lib/contract';
	import { daysUntil, formatDateOnly } from '#lib/utils';
	import PageHeader from '#lib/components/ui/PageHeader.svelte';
	import Card from '#lib/components/ui/Card.svelte';
	import Button from '#lib/components/ui/Button.svelte';
	import Icon from '#lib/components/ui/Icon.svelte';
	import Tabs from '#lib/components/ui/Tabs.svelte';
	import Badge from '#lib/components/ui/Badge.svelte';
	import Avatar from '#lib/components/ui/Avatar.svelte';
	import SearchInput from '#lib/components/ui/SearchInput.svelte';
	import EmptyState from '#lib/components/ui/EmptyState.svelte';
	import ErrorState from '#lib/components/ui/ErrorState.svelte';
	import Skeleton from '#lib/components/ui/Skeleton.svelte';
	import Pagination from '#lib/components/ui/Pagination.svelte';
	import Modal from '#lib/components/ui/Modal.svelte';
	import Field from '#lib/components/ui/Field.svelte';
	import Input from '#lib/components/ui/Input.svelte';
	import Select from '#lib/components/ui/Select.svelte';
	import Alert from '#lib/components/ui/Alert.svelte';
	import FleetTabs from '#lib/components/app/FleetTabs.svelte';

	let status = $state<DriverStatus | ''>('');
	let page = $state(0);
	let search = $state('');
	const size = 20;

	const queryClient = useQueryClient();
	const canWrite = $derived(can(session.role, 'driver:create'));
	const canEdit = $derived(can(session.role, 'driver:update'));
	const canLinkLogin = $derived(can(session.role, 'membership:manage'));

	const searching = $derived(search.trim().length > 0);
	const requestSize = $derived(searching ? 100 : size);

	const query = createQuery(() => ({
		queryKey: qk.drivers({ page: searching ? 0 : page, size: requestSize, status: status || null }),
		queryFn: () =>
			getDrivers({
				page: searching ? 0 : page,
				size: requestSize,
				status: status ? (status as DriverStatus) : undefined
			})
	}));

	const rows = $derived.by(() => {
		const content = query.data?.content ?? [];
		const needle = search.trim().toLowerCase();
		if (!needle) return content;
		return content.filter((d) =>
			[d.firstName, d.lastName, d.email ?? '', d.phone ?? '', d.licenseNumber]
				.join(' ')
				.toLowerCase()
				.includes(needle)
		);
	});

	let formOpen = $state(false);
	let editTarget = $state<Driver | null>(null);
	let firstName = $state('');
	let lastName = $state('');
	let phone = $state('');
	let email = $state('');
	let licenseNumber = $state('');
	let licenseExpiry = $state('');
	let editStatus = $state<DriverStatus>('ACTIVE');
	let linkedUserId = $state('');
	let errors = $state<Record<string, string>>({});
	let serverError = $state<unknown>(null);

	const members = createQuery(() => ({
		queryKey: qk.members,
		queryFn: getMembers,
		enabled: formOpen && canLinkLogin
	}));

	const loginOptions = $derived.by(() => {
		if (!canLinkLogin) return [];
		const linkedElsewhere = new Set(
			(query.data?.content ?? [])
				.filter((d) => d.userId && d.id !== editTarget?.id)
				.map((d) => d.userId as string)
		);
		return [
			...(members.data ?? [])
				.filter(
					(m) =>
						m.role === 'DRIVER' &&
						(m.status === 'ACTIVE' || m.userId === editTarget?.userId) &&
						!linkedElsewhere.has(m.userId)
				)
				.map((m) => ({ value: m.userId, label: `${m.name} · ${m.email}` }))
		];
	});

	function openCreate() {
		editTarget = null;
		firstName = '';
		lastName = '';
		phone = '';
		email = '';
		licenseNumber = '';
		licenseExpiry = '';
		linkedUserId = '';
		errors = {};
		serverError = null;
		formOpen = true;
	}

	function openEdit(driver: Driver) {
		editTarget = driver;
		firstName = driver.firstName;
		lastName = driver.lastName;
		phone = driver.phone ?? '';
		email = driver.email ?? '';
		licenseNumber = driver.licenseNumber;
		licenseExpiry = driver.licenseExpiry;
		editStatus = driver.status;
		linkedUserId = driver.userId ?? '';
		errors = {};
		serverError = null;
		formOpen = true;
	}

	const save = createMutation(() => ({
		mutationFn: async () => {
			if (editTarget) {
				return updateDriver(editTarget.id, {
					firstName: firstName.trim(),
					lastName: lastName.trim(),
					phone: phone.trim() || null,
					email: email.trim() || null,
					...(editTarget.provisionalLicense ? { licenseNumber: licenseNumber.trim() } : {}),
					licenseExpiry,
					status: editStatus,
					userId: linkedUserId || null
				});
			}
			return createDriver({
				firstName: firstName.trim(),
				lastName: lastName.trim(),
				phone: phone.trim() || null,
				email: email.trim() || null,
				licenseNumber: licenseNumber.trim(),
				licenseExpiry,
				userId: linkedUserId || null
			});
		},
		onSuccess: () => {
			toast.success(editTarget ? 'Driver updated' : 'Driver added');
			formOpen = false;
			queryClient.invalidateQueries({ queryKey: ['drivers'] });
			queryClient.invalidateQueries({ queryKey: ['driver'] });
			queryClient.invalidateQueries({ queryKey: ['analytics'] });
		},
		onError: (err) => (serverError = err)
	}));

	function runSave() {
		serverError = null;
		const next: Record<string, string> = {};
		if (!firstName.trim()) next.firstName = 'Enter the first name.';
		if (!lastName.trim()) next.lastName = 'Enter the last name.';
		if (!editTarget && !licenseNumber.trim()) next.licenseNumber = 'Enter the licence number.';
		if (editTarget?.provisionalLicense && !licenseNumber.trim()) next.licenseNumber = 'Replace the placeholder licence.';
		if (!licenseExpiry) next.licenseExpiry = 'Choose the licence expiry.';
		errors = next;
		if (Object.keys(next).length) return;
		save.mutate();
	}

	function submit(event: SubmitEvent) {
		event.preventDefault();
		runSave();
	}

	const statusTabs = [
		{ value: '', label: 'All' },
		{ value: 'ACTIVE', label: 'Active' },
		{ value: 'ON_LEAVE', label: 'On leave' },
		{ value: 'INACTIVE', label: 'Inactive' }
	];

	function expiryTone(driver: Driver): 'danger' | 'warning' | 'neutral' {
		const days = daysUntil(driver.licenseExpiry);
		if (days == null) return 'neutral';
		if (days < 0) return 'danger';
		if (days <= 30) return 'warning';
		return 'neutral';
	}
</script>

<svelte:head>
	<title>Fleet · Drivers · FleetFlow</title>
</svelte:head>

<PageHeader
	title="Fleet"
	eyebrow="Resources"
	description="Drivers eligible for dispatch. An expired licence removes a driver from the eligible pool."
>
	{#if canWrite}
		<Button size="sm" onclick={openCreate}>
			<Icon name="plus" size={15} /> Add driver
		</Button>
	{/if}
</PageHeader>

<FleetTabs />

<Card padded={false}>
	<div class="border-b border-navy-200 px-4 pt-3">
		<Tabs bind:value={status} items={statusTabs} onchange={() => (page = 0)} ariaLabel="Filter drivers by status" />
	</div>
	<div class="flex flex-wrap items-center justify-between gap-3 border-b border-navy-100 px-4 py-3">
		<SearchInput bind:value={search} placeholder="Search name, email, phone or licence…" class="w-full sm:w-80" />
		<p class="text-[11.5px] text-navy-400">
			{searching ? `Searching ${query.data?.content.length ?? 0} loaded drivers` : `${query.data?.totalElements ?? 0} drivers`}
		</p>
	</div>

	{#if query.isPending}
		<div class="p-5"><Skeleton rows={6} /></div>
	{:else if query.isError}
		<div class="p-5"><ErrorState error={query.error} retry={() => query.refetch()} /></div>
	{:else if rows.length === 0}
		<EmptyState
			icon="users"
			title={search || status ? 'No drivers match' : 'No drivers yet'}
			description={search || status
				? 'Clear the filter to see the rest of the team.'
				: 'Add a driver so dispatch can assign work.'}
		>
			{#snippet action()}
				{#if canWrite && !search && !status}
					<Button size="sm" onclick={openCreate}>Add a driver</Button>
				{:else}
					<Button variant="secondary" size="sm" onclick={() => { search = ''; status = ''; page = 0; }}>Clear filters</Button>
				{/if}
			{/snippet}
		</EmptyState>
	{:else}
		<div class="table-wrap">
			<table class="table">
				<thead>
					<tr>
						<th>Driver</th>
						<th>Contact</th>
						<th>Licence</th>
						<th>Expiry</th>
						<th>Status</th>
						<th class="text-right">Actions</th>
					</tr>
				</thead>
				<tbody>
					{#each rows as driver (driver.id)}
						<tr>
							<td>
								<div class="flex items-center gap-2.5">
									<Avatar name={`${driver.firstName} ${driver.lastName}`} size="sm" />
									<a href={`/app/fleet/drivers/${driver.id}`} class="text-[12.5px] font-medium text-navy-900 hover:underline">
										{driver.firstName} {driver.lastName}
									</a>
								</div>
							</td>
							<td class="max-w-52">
								{#if driver.email}<p class="truncate text-[12px] text-navy-600">{driver.email}</p>{/if}
								{#if driver.phone}<p class="text-[11.5px] text-navy-400">{driver.phone}</p>{/if}
								{#if !driver.email && !driver.phone}<span class="text-[12px] text-navy-400">—</span>{/if}
							</td>
							<td class="mono text-[11.5px] text-navy-500">
								{driver.licenseNumber}
								{#if driver.provisionalLicense}<Badge tone="warning" label="Placeholder" class="ml-1.5" />{/if}
							</td>
							<td class="whitespace-nowrap">
								<span class="text-[12.5px] {expiryTone(driver) === 'danger' ? 'font-semibold text-danger-600' : expiryTone(driver) === 'warning' ? 'font-semibold text-warning-600' : 'text-navy-600'}">
									{formatDateOnly(driver.licenseExpiry)}
								</span>
								{#if expiryTone(driver) === 'warning'}<Badge tone="warning" label="Expiring" class="ml-1.5" />{/if}
								{#if expiryTone(driver) === 'danger'}<Badge tone="danger" label="Expired" class="ml-1.5" />{/if}
							</td>
							<td><Badge tone={DRIVER_STATUS_TONE[driver.status]} label={DRIVER_STATUS_LABEL[driver.status]} /></td>
							<td class="text-right">
								<div class="flex justify-end gap-1.5">
									<Button href={`/app/fleet/drivers/${driver.id}`} variant="ghost" size="sm">Open</Button>
									{#if canEdit}
										<Button variant="secondary" size="sm" onclick={() => openEdit(driver)}>
											<Icon name="pencil" size={13} /> Edit
										</Button>
									{/if}
								</div>
							</td>
						</tr>
					{/each}
				</tbody>
			</table>
		</div>
		{#if !searching && query.data}
			<Pagination
				page={query.data.page}
				totalPages={query.data.totalPages}
				totalElements={query.data.totalElements}
				{size}
				onchange={(p) => (page = p)}
			/>
		{/if}
	{/if}
</Card>

{#if !canWrite}
	<div class="mt-4">
		<Alert tone="neutral" icon="lock">Your role can read drivers but not add or change them.</Alert>
	</div>
{/if}

<Modal
	bind:open={formOpen}
	title={editTarget ? `Edit ${editTarget.firstName} ${editTarget.lastName}` : 'Add a driver'}
	description={editTarget
		? editTarget.provisionalLicense
			? 'This licence is a placeholder created with the driver login. Replace it with the real one.'
			: 'The licence number is immutable after creation.'
		: 'Drivers need a valid licence to be offered by dispatch.'}
	size="md"
>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (formOpen = false)}>Cancel</Button>
		<Button onclick={runSave} loading={save.isPending} disabled={save.isPending}>
			{editTarget ? 'Save changes' : 'Add driver'}
		</Button>
	{/snippet}
	<form onsubmit={submit} class="space-y-4" novalidate>
		<div class="grid gap-4 sm:grid-cols-2">
			<Field label="First name" required error={errors.firstName} htmlFor="driver-first">
				<Input id="driver-first" bind:value={firstName} disabled={save.isPending} />
			</Field>
			<Field label="Last name" required error={errors.lastName} htmlFor="driver-last">
				<Input id="driver-last" bind:value={lastName} disabled={save.isPending} />
			</Field>
			<Field label="Email" hint="Optional" htmlFor="driver-email">
				<Input id="driver-email" type="email" bind:value={email} disabled={save.isPending} />
			</Field>
			<Field label="Phone" hint="Optional" htmlFor="driver-phone">
				<Input id="driver-phone" type="tel" bind:value={phone} disabled={save.isPending} />
			</Field>
			{#if canLinkLogin}
				<Field
					label="Linked login"
					hint="Optional"
					htmlFor="driver-login"
					class="sm:col-span-2"
				>
					<Select
						id="driver-login"
						bind:value={linkedUserId}
						options={loginOptions}
						placeholder="No linked login"
						disabled={save.isPending}
					/>
					<p class="mt-1.5 text-[11.5px] text-navy-400">
						Lets this team member sign in as this driver and see their assignments under My work. Only driver-role
						members without a linked driver record are listed.
					</p>
				</Field>
			{/if}
			<Field
				label="Licence number"
				required
				error={errors.licenseNumber}
				hint={editTarget?.provisionalLicense ? 'Placeholder until you enter the real licence.' : undefined}
				htmlFor="driver-licence"
			>
				<Input
					id="driver-licence"
					bind:value={licenseNumber}
					disabled={save.isPending || (Boolean(editTarget) && !editTarget?.provisionalLicense)}
				/>
			</Field>
			<Field label="Licence expiry" required error={errors.licenseExpiry} htmlFor="driver-expiry">
				<Input id="driver-expiry" type="date" bind:value={licenseExpiry} disabled={save.isPending} />
			</Field>
			{#if editTarget}
				<Field label="Status" htmlFor="driver-status" class="sm:col-span-2">
					<Select
						id="driver-status"
						bind:value={editStatus}
						options={Object.entries(DRIVER_STATUS_LABEL).map(([value, label]) => ({ value, label }))}
						disabled={save.isPending}
					/>
				</Field>
			{/if}
		</div>
		{#if serverError}<ErrorState error={serverError} />{/if}
		{#if editTarget && editStatus === 'INACTIVE'}
			<Alert tone="warning">Inactive drivers are excluded from dispatch. Planned assignments are not cancelled automatically.</Alert>
		{/if}
	</form>
</Modal>
