<script lang="ts">
	import { cn } from '#lib/utils';

	let {
		value = $bindable(''),
		id,
		name,
		placeholder,
		rows = 3,
		disabled = false,
		required = false,
		class: klass = ''
	}: {
		value?: string;
		id?: string;
		name?: string;
		placeholder?: string;
		rows?: number;
		disabled?: boolean;
		required?: boolean;
		class?: string;
	} = $props();
</script>

<textarea
	bind:value
	{id}
	{name}
	{placeholder}
	{rows}
	{disabled}
	{required}
	class={cn('input resize-y', klass)}
></textarea>
