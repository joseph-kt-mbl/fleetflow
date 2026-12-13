<script lang="ts">
	import type { HTMLInputAttributes } from 'svelte/elements';
	import { cn } from '#lib/utils';

	let {
		value = $bindable(''),
		type = 'text',
		id,
		name,
		placeholder,
		disabled = false,
		required = false,
		autocomplete,
		min,
		max,
		step,
		maxlength,
		class: klass = '',
		oninput,
		onkeydown
	}: {
		value?: string | number;
		type?: string;
		id?: string;
		name?: string;
		placeholder?: string;
		disabled?: boolean;
		required?: boolean;
		autocomplete?: HTMLInputAttributes['autocomplete'];
		min?: string | number;
		max?: string | number;
		step?: string | number;
		maxlength?: number;
		class?: string;
		oninput?: (event: Event) => void;
		onkeydown?: (event: KeyboardEvent) => void;
	} = $props();
</script>

<input
	bind:value
	{type}
	{id}
	{name}
	{placeholder}
	{disabled}
	{required}
	{autocomplete}
	{min}
	{max}
	{step}
	{maxlength}
	{oninput}
	{onkeydown}
	class={cn('input', klass)}
/>
