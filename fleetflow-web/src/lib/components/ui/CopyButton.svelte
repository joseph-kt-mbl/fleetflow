<script lang="ts">
	import { toast } from 'svelte-sonner';
	import { copyText } from '#lib/utils';
	import Icon from './Icon.svelte';

	let {
		text,
		label = 'Copy',
		size = 14,
		class: klass = ''
	}: { text: string; label?: string; size?: number; class?: string } = $props();

	let copied = $state(false);

	async function run() {
		try {
			await copyText(text);
			copied = true;
			toast.success('Copied to clipboard');
			setTimeout(() => (copied = false), 1800);
		} catch {
			toast.error('Could not copy — select the text manually');
		}
	}
</script>

<button
	type="button"
	class="inline-flex items-center gap-1.5 rounded-md text-xs font-medium text-navy-500 transition-colors hover:text-brand-700 {klass}"
	onclick={run}
	aria-label={label}
	title={label}
>
	<Icon name={copied ? 'check' : 'copy'} size={size} />
	{#if label !== 'Copy'}{label}{/if}
</button>
