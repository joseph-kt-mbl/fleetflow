<script lang="ts">
	import type { Snippet } from 'svelte';
	import { cn } from '#lib/utils';
	import Spinner from './Spinner.svelte';

	type Variant = 'primary' | 'secondary' | 'ghost' | 'dark' | 'danger' | 'danger-soft' | 'link';
	type Size = 'sm' | 'md' | 'lg';

	let {
		variant = 'primary',
		size = 'md',
		type = 'button',
		href,
		disabled = false,
		loading = false,
		title,
		class: klass = '',
		onclick,
		children
	}: {
		variant?: Variant;
		size?: Size;
		type?: 'button' | 'submit' | 'reset';
		href?: string;
		disabled?: boolean;
		loading?: boolean;
		title?: string;
		class?: string;
		onclick?: (event: MouseEvent) => void;
		children?: Snippet;
	} = $props();

	const variants: Record<Variant, string> = {
		primary: 'btn-primary',
		secondary: 'btn-secondary',
		ghost: 'btn-ghost',
		dark: 'btn-dark',
		danger: 'btn-danger',
		'danger-soft': 'btn-danger-soft',
		link: 'btn-link px-0'
	};
	const sizes: Record<Size, string> = {
		sm: 'btn-sm',
		md: 'btn-md',
		lg: 'btn-lg'
	};
</script>

{#if href}
	<a
		{href}
		{title}
		class={cn('btn', sizes[size], variants[variant], klass)}
		aria-disabled={disabled || loading}
		onclick={(event) => {
			if (disabled || loading) {
				event.preventDefault();
				return;
			}
			onclick?.(event);
		}}
	>
		{#if loading}<Spinner />{/if}
		{@render children?.()}
	</a>
{:else}
	<button
		{type}
		{title}
		{disabled}
		class={cn('btn', sizes[size], variants[variant], klass)}
		{onclick}
	>
		{#if loading}<Spinner />{/if}
		{@render children?.()}
	</button>
{/if}
