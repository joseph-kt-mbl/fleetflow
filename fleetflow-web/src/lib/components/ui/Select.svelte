<script lang="ts">
	import { cn } from '#lib/utils';

	let {
		value = $bindable(''),
		id,
		name,
		options,
		placeholder = 'Select…',
		disabled = false,
		required = false,
		class: klass = '',
		onchange
	}: {
		value?: string;
		id?: string;
		name?: string;
		options: { value: string; label: string }[];
		placeholder?: string;
		disabled?: boolean;
		required?: boolean;
		class?: string;
		onchange?: (event: Event) => void;
	} = $props();
</script>

<select
	bind:value
	{id}
	{name}
	{disabled}
	{required}
	{onchange}
	class={cn('input cursor-pointer pr-8', klass)}
>
	<option value="">{placeholder}</option>
	{#each options as option (option.value)}
		<option value={option.value}>{option.label}</option>
	{/each}
</select>
