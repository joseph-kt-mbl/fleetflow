<script lang="ts">
	import {
		ADDRESS_PURPOSE_LABEL,
		ASSIGNMENT_STATUS_LABEL,
		ASSIGNMENT_STATUS_TONE,
		CUSTOMER_STATUS_LABEL,
		DRIVER_STATUS_LABEL,
		DRIVER_STATUS_TONE,
		INVITATION_STATUS_LABEL,
		MEMBERSHIP_STATUS_LABEL,
		PAYMENT_STATUS_LABEL,
		PAYMENT_STATUS_TONE,
		SHIPMENT_STATUS_LABEL,
		SHIPMENT_STATUS_TONE,
		TENANT_STATUS_LABEL,
		TENANT_STATUS_TONE,
		VEHICLE_STATUS_LABEL,
		VEHICLE_STATUS_TONE,
		type Tone
	} from '#lib/contract';
	import Badge from './Badge.svelte';

	type Kind =
		| 'shipment'
		| 'assignment'
		| 'payment'
		| 'vehicle'
		| 'driver'
		| 'customer'
		| 'tenant'
		| 'membership'
		| 'invitation'
		| 'address-purpose';

	let { kind, value }: { kind: Kind; value: string } = $props();

	const resolved = $derived.by((): { label: string; tone: Tone } => {
		switch (kind) {
			case 'shipment':
				return {
					label: SHIPMENT_STATUS_LABEL[value as keyof typeof SHIPMENT_STATUS_LABEL] ?? value,
					tone: SHIPMENT_STATUS_TONE[value as keyof typeof SHIPMENT_STATUS_TONE] ?? 'neutral'
				};
			case 'assignment':
				return {
					label: ASSIGNMENT_STATUS_LABEL[value as keyof typeof ASSIGNMENT_STATUS_LABEL] ?? value,
					tone: ASSIGNMENT_STATUS_TONE[value as keyof typeof ASSIGNMENT_STATUS_TONE] ?? 'neutral'
				};
			case 'payment':
				return {
					label: PAYMENT_STATUS_LABEL[value as keyof typeof PAYMENT_STATUS_LABEL] ?? value,
					tone: PAYMENT_STATUS_TONE[value as keyof typeof PAYMENT_STATUS_TONE] ?? 'neutral'
				};
			case 'vehicle':
				return {
					label: VEHICLE_STATUS_LABEL[value as keyof typeof VEHICLE_STATUS_LABEL] ?? value,
					tone: VEHICLE_STATUS_TONE[value as keyof typeof VEHICLE_STATUS_TONE] ?? 'neutral'
				};
			case 'driver':
				return {
					label: DRIVER_STATUS_LABEL[value as keyof typeof DRIVER_STATUS_LABEL] ?? value,
					tone: DRIVER_STATUS_TONE[value as keyof typeof DRIVER_STATUS_TONE] ?? 'neutral'
				};
			case 'customer':
				return {
					label: CUSTOMER_STATUS_LABEL[value as keyof typeof CUSTOMER_STATUS_LABEL] ?? value,
					tone: value === 'ACTIVE' ? 'success' : 'neutral'
				};
			case 'tenant':
				return {
					label: TENANT_STATUS_LABEL[value as keyof typeof TENANT_STATUS_LABEL] ?? value,
					tone: TENANT_STATUS_TONE[value as keyof typeof TENANT_STATUS_TONE] ?? 'neutral'
				};
			case 'membership':
				return {
					label: MEMBERSHIP_STATUS_LABEL[value as keyof typeof MEMBERSHIP_STATUS_LABEL] ?? value,
					tone: value === 'ACTIVE' ? 'success' : 'warning'
				};
			case 'invitation':
				return {
					label: INVITATION_STATUS_LABEL[value as keyof typeof INVITATION_STATUS_LABEL] ?? value,
					tone:
						value === 'PENDING'
							? 'warning'
							: value === 'ACCEPTED'
								? 'success'
								: value === 'DECLINED'
									? 'danger'
									: 'neutral'
				};
			case 'address-purpose':
				return {
					label: ADDRESS_PURPOSE_LABEL[value as keyof typeof ADDRESS_PURPOSE_LABEL] ?? value,
					tone: 'neutral'
				};
		}
	});
</script>

<Badge tone={resolved.tone} label={resolved.label} />
