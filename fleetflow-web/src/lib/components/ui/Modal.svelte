<script lang="ts">
	import type { Snippet } from 'svelte';
	import Icon from './Icon.svelte';
	import { cn } from '#lib/utils';

	let {
		open = $bindable(false),
		title,
		description,
		size = 'md',
		side = false,
		children,
		footer
	}: {
		open?: boolean;
		title: string;
		description?: string;
		size?: 'sm' | 'md' | 'lg' | 'xl';
		side?: boolean;
		children?: Snippet;
		footer?: Snippet;
	} = $props();

	let dialog: HTMLDialogElement;

	$effect(() => {
		if (!dialog) return;
		if (open && !dialog.open) dialog.showModal();
		if (!open && dialog.open) dialog.close();
	});

	const widths = {
		sm: 'sm:max-w-sm',
		md: 'sm:max-w-lg',
		lg: 'sm:max-w-2xl',
		xl: 'sm:max-w-4xl'
	};
</script>

<dialog
	bind:this={dialog}
	onclose={() => (open = false)}
	onclick={(event) => {
		if (event.target === dialog) open = false;
	}}
	class={cn(
		'm-0 max-h-[92dvh] w-full overflow-hidden rounded-none border-0 bg-transparent p-0 sm:m-auto',
		'sm:rounded-xl',
		side ? 'ml-auto h-dvh max-h-dvh sm:mr-0' : widths[size]
	)}
	aria-label={title}
>
	<div
		class={cn(
			'flex max-h-[92dvh] flex-col border border-navy-200 bg-white shadow-pop',
			side ? 'h-dvh max-h-dvh rounded-none border-y-0 border-r-0 sm:max-w-md' : 'rounded-none sm:rounded-xl'
		)}
	>
		<header class="flex items-start justify-between gap-4 border-b border-navy-200 px-5 py-4">
			<div>
				<h2 class="text-base font-semibold text-navy-900">{title}</h2>
				{#if description}<p class="mt-1 text-[13px] text-navy-500">{description}</p>{/if}
			</div>
			<button
				type="button"
				class="-mr-1 rounded-md p-1.5 text-navy-400 transition-colors hover:bg-navy-100 hover:text-navy-700"
				onclick={() => (open = false)}
				aria-label="Close dialog"
			>
				<Icon name="x" size={18} />
			</button>
		</header>
		<div class="scrollbar-thin flex-1 overflow-y-auto px-5 py-5">
			{@render children?.()}
		</div>
		{#if footer}
			<footer class="flex flex-wrap items-center justify-end gap-2 border-t border-navy-200 bg-navy-50/60 px-5 py-3.5">
				{@render footer()}
			</footer>
		{/if}
	</div>
</dialog>
