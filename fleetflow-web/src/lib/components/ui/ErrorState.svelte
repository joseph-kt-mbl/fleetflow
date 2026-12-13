<script lang="ts">
	import { ApiError } from '#lib/api';
	import { ERROR_TITLE } from '#lib/contract';
	import Button from './Button.svelte';
	import Icon from './Icon.svelte';

	let {
		error,
		retry,
		compact = false
	}: { error: unknown; retry?: () => void; compact?: boolean } = $props();

	const apiError = $derived(error instanceof ApiError ? error : null);
	const code = $derived(apiError?.code ?? 'UNKNOWN_ERROR');
	const title = $derived(
		apiError?.status === 0
			? 'Cannot reach the server'
			: (ERROR_TITLE[code] ?? 'Something went wrong')
	);
	const message = $derived(
		apiError?.message ?? (error instanceof Error ? error.message : 'An unexpected error occurred.')
	);
	const icon = $derived(
		apiError?.status === 403
			? 'lock'
			: apiError?.status === 404
				? 'search'
				: apiError?.isRateLimited
					? 'clock'
					: apiError?.isUnavailable || apiError?.status === 0
						? 'server'
						: 'alertTriangle'
	);

	let remaining = $state(0);
	$effect(() => {
		remaining = apiError?.retryAfter ?? 0;
		if (remaining <= 0) return;
		const timer = setInterval(() => {
			remaining = Math.max(0, remaining - 1);
		}, 1000);
		return () => clearInterval(timer);
	});
</script>

<div
	class="rounded-xl border border-danger-100 bg-danger-50/60 {compact ? 'p-4' : 'p-6'}"
	role="alert"
	data-error-code={code}
>
	<div class="flex items-start gap-3">
		<div class="mt-0.5 flex size-9 shrink-0 items-center justify-center rounded-lg bg-white text-danger-600 ring-1 ring-danger-100">
			<Icon name={icon} size={18} />
		</div>
		<div class="min-w-0 flex-1">
			<h3 class="text-sm font-semibold text-navy-900">{title}</h3>
			<p class="mt-1 text-[13px] leading-relaxed text-navy-600">{message}</p>
			{#if apiError?.isRateLimited && remaining > 0}
				<p class="mt-2 text-[13px] font-medium text-warning-700">
					Try again in {remaining} second{remaining === 1 ? '' : 's'}.
				</p>
			{/if}
			{#if apiError?.details?.length}
				<ul class="mt-2 list-inside list-disc space-y-0.5 text-xs text-navy-600">
					{#each apiError.details as detail}
						<li>{detail}</li>
					{/each}
				</ul>
			{/if}
			<div class="mt-3 flex flex-wrap items-center gap-3">
				{#if retry}
					<Button size="sm" variant="secondary" onclick={retry} disabled={remaining > 0}>
						<Icon name="refresh" size={14} />
						Retry
					</Button>
				{/if}
				<span class="mono text-[11px] text-navy-400">{code}</span>
				{#if apiError?.correlationId}
					<span class="mono text-[11px] text-navy-400">· {apiError.correlationId.slice(0, 8)}</span>
				{/if}
			</div>
		</div>
	</div>
</div>
