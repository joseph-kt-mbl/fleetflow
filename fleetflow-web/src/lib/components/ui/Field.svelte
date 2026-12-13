<script lang="ts">
	import type { Snippet } from 'svelte';

	let {
		label,
		hint,
		error,
		required = false,
		htmlFor,
		class: klass = '',
		children
	}: {
		label?: string;
		hint?: string;
		error?: string | null;
		required?: boolean;
		htmlFor?: string;
		class?: string;
		children?: Snippet;
	} = $props();
</script>

<div class={klass}>
	{#if label}
		<label class="label" for={htmlFor}>
			{label}
			{#if required}<span class="text-danger-600" aria-hidden="true"> *</span>{/if}
		</label>
	{/if}
	{@render children?.()}
	{#if error}
		<p class="err" role="alert">{error}</p>
	{:else if hint}
		<p class="hint">{hint}</p>
	{/if}
</div>
