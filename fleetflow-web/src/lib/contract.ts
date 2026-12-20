/**
 * FleetFlow contract — the single frontend description of the backend API.
 * Verified against src/main/java/com/fleetflow (controllers, DTOs, Role/Perm, SecurityConfig).
 * If the backend changes, change this file first.
 */

export const API_BASE = '/api/v1';

/* ------------------------------------------------------------------ enums */

export type Role =
	| 'COMPANY_OWNER'
	| 'COMPANY_ADMIN'
	| 'FLEET_MANAGER'
	| 'DISPATCHER'
	| 'DRIVER'
	| 'FINANCE_MANAGER'
	| 'CUSTOMER_USER';

export type ShipmentStatus =
	| 'DRAFT'
	| 'PENDING_DISPATCH'
	| 'ASSIGNED'
	| 'PICKED_UP'
	| 'IN_TRANSIT'
	| 'DELIVERED'
	| 'CANCELLED'
	| 'DELIVERY_FAILED'
	| 'ON_HOLD';

export type AssignmentStatus =
	| 'PLANNED'
	| 'ACCEPTED'
	| 'IN_PROGRESS'
	| 'COMPLETED'
	| 'FAILED'
	| 'CANCELLED';

export type VehicleStatus = 'AVAILABLE' | 'ASSIGNED' | 'MAINTENANCE' | 'INACTIVE';
export type VehicleType = 'VAN' | 'TRUCK' | 'PICKUP' | 'TRAILER' | 'OTHER';
export type DriverStatus = 'ACTIVE' | 'ON_LEAVE' | 'INACTIVE';
export type CustomerStatus = 'ACTIVE' | 'ARCHIVED';
export type PaymentStatus = 'UNPAID' | 'PARTIALLY_PAID' | 'PAID';
export type AddressPurpose = 'PICKUP' | 'DELIVERY' | 'BOTH';
export type TenantStatus = 'ACTIVE' | 'SUSPENDED' | 'UNVERIFIED';
export type MembershipStatus = 'ACTIVE' | 'SUSPENDED';
export type InvitationStatus = 'PENDING' | 'ACCEPTED' | 'DECLINED' | 'REVOKED';

/* ------------------------------------------------------------------ DTOs */

export interface PageResponse<T> {
	content: T[];
	page: number;
	size: number;
	totalElements: number;
	totalPages: number;
}

export interface Place {
	address: string;
	city: string;
	country: string;
}

export interface Shipment {
	id: string;
	reference: string;
	customerId: string;
	pickup: Place;
	pickupAddressId: string | null;
	destination: Place;
	destinationAddressId: string | null;
	cargoDescription: string;
	weightKg: number | null;
	volume: number | null;
	requestedPickupAt: string;
	requestedDeliveryBy: string;
	status: ShipmentStatus;
	createdAt: string;
	updatedAt: string;
	deliveredAt: string | null;
}

export interface ShipmentRequest {
	customerId: string;
	pickup?: Place;
	pickupAddressId?: string;
	destination?: Place;
	destinationAddressId?: string;
	cargoDescription: string;
	weightKg?: number;
	volume?: number;
	requestedPickupAt: string;
	requestedDeliveryBy: string;
	submit?: boolean;
}

export type ShipmentUpdate = Partial<
	Pick<
		ShipmentRequest,
		| 'pickup'
		| 'pickupAddressId'
		| 'destination'
		| 'destinationAddressId'
		| 'cargoDescription'
		| 'weightKg'
		| 'volume'
		| 'requestedPickupAt'
		| 'requestedDeliveryBy'
	>
>;

export interface Assignment {
	id: string;
	shipmentId: string;
	driverId: string;
	vehicleId: string;
	plannedStart: string;
	plannedEnd: string;
	status: AssignmentStatus;
	assignedBy: string;
	assignedAt: string;
	cancelReason: string | null;
}

export interface MyAssignment {
	assignment: Assignment;
	shipment: Shipment;
}

export interface AssignmentHistoryItem extends Assignment {
	shipmentReference: string;
}

export interface EligibleResources {
	drivers: Driver[];
	vehicles: Vehicle[];
	ineligibleDrivers: IneligibleDriver[];
}

export type IneligibleDriverReason = 'INACTIVE' | 'LICENSE_EXPIRED' | 'OVERLAP';

export interface IneligibleDriver {
	id: string;
	firstName: string;
	lastName: string;
	licenseNumber: string;
	reason: IneligibleDriverReason;
}

export const INELIGIBLE_DRIVER_REASON_LABEL: Record<IneligibleDriverReason, string> = {
	INACTIVE: 'Not active',
	LICENSE_EXPIRED: 'Licence expires before the planned end',
	OVERLAP: 'Already assigned in this window'
};

export interface Driver {
	id: string;
	userId: string | null;
	firstName: string;
	lastName: string;
	phone: string | null;
	email: string | null;
	licenseNumber: string;
	licenseExpiry: string;
	status: DriverStatus;
	createdAt: string;
	/** The licence number is a placeholder generated with the driver login and must be replaced. */
	provisionalLicense: boolean;
}

export interface Vehicle {
	id: string;
	registrationNumber: string;
	make: string;
	model: string;
	type: VehicleType;
	capacityKg: number;
	capacityVolume: number | null;
	status: VehicleStatus;
	createdAt: string;
}

export interface CustomerContactRef {
	id: string;
	name: string;
	email: string | null;
	phone: string | null;
	jobTitle: string | null;
	isPrimary: boolean | null;
}

export interface Customer {
	id: string;
	userId: string | null;
	name: string;
	status: CustomerStatus;
	createdAt: string;
	contacts: CustomerContactRef[];
}

export interface Contact {
	id: string;
	customerId: string;
	name: string;
	jobTitle: string | null;
	email: string | null;
	phone: string | null;
	primary: boolean;
	createdAt: string;
}

export interface Address {
	id: string;
	customerId: string;
	label: string;
	purpose: AddressPurpose;
	address: string;
	city: string;
	country: string;
	active: boolean;
	createdAt: string;
}

export interface Invoice {
	id: string;
	invoiceNumber: string;
	shipmentId: string;
	currency: string;
	amount: number;
	paidAmount: number;
	issueDate: string;
	dueDate: string;
	paymentStatus: PaymentStatus;
	createdAt: string;
}

export interface WorkspaceRef {
	tenantId: string;
	tenantName: string;
	role: Role;
}

export interface LoginResponse {
	accessToken: string;
	refreshToken: string;
	tokenType: string;
	expiresInSeconds: number;
	tenantId: string | null;
	role: Role | null;
	platformAdmin: boolean;
	workspaces: WorkspaceRef[];
}

export interface Me {
	userId: string;
	email: string;
	name: string;
	tenantId: string | null;
	role: Role | null;
	platformAdmin: boolean;
}

export type OAuthProvider = 'GOOGLE' | 'APPLE' | 'MICROSOFT';

export interface LinkedOAuthAccount {
	provider: OAuthProvider;
	providerEmail: string | null;
	linkedAt: string;
}

export interface OAuthLinkStart {
	authorizationUrl: string;
}

export interface Member {
	id: string;
	userId: string;
	email: string;
	name: string;
	role: Role;
	status: MembershipStatus;
}

export interface Invitation {
	id: string;
	email: string;
	role: Role;
	status: InvitationStatus;
	expiresAt: string;
	createdAt: string;
}

export interface InvitationCreated extends Invitation {
	token: string;
}

export interface Tenant {
	id: string;
	name: string;
	contactEmail: string | null;
	contactPhone: string | null;
	status: TenantStatus;
	createdAt: string;
}

export interface PlatformTenant {
	id: string;
	name: string;
	status: TenantStatus;
	createdAt: string;
}

export interface Notification {
	id: string;
	type: string;
	title: string;
	message: string;
	read: boolean;
	referenceType: string | null;
	referenceId: string | null;
	createdAt: string;
}

export interface AuditEntry {
	id: string;
	actorUserId: string | null;
	action: string;
	targetType: string;
	targetId: string;
	details: string | null;
	createdAt: string;
}

export interface TrackingEntry {
	from: ShipmentStatus | null;
	to: ShipmentStatus;
	changedAt: string;
	note: string | null;
}

export interface Tracking {
	reference: string;
	status: ShipmentStatus;
	history: TrackingEntry[];
	lastLocation: { latitude: number; longitude: number; observedAt: string } | null;
	lastUpdatedAt: string;
}

export interface ShipmentCounts {
	from: string;
	to: string;
	total: number;
	byStatus: Record<string, number>;
}

export interface FleetUtilization {
	vehiclesByStatus: Record<string, number>;
	driversByStatus: Record<string, number>;
	activeAssignments: number;
	vehicleUtilizationPercent: number;
}

export interface DeliveryPerformance {
	from: string;
	to: string;
	delivered: number;
	onTime: number;
	onTimePercent: number;
	averageLeadTimeHours: number;
}

/* ------------------------------------------------------------- permissions */

export const PERMISSIONS = {
	COMPANY_OWNER: [
		'tenant:update',
		'membership:manage',
		'vehicle:read',
		'vehicle:create',
		'vehicle:update',
		'driver:read',
		'driver:create',
		'driver:update',
		'customer:read',
		'customer:create',
		'customer:update',
		'shipment:read',
		'shipment:create',
		'shipment:update',
		'shipment:cancel',
		'shipment:assign',
		'shipment:update_status',
		'dispatch:read',
		'invoice:read',
		'invoice:issue',
		'invoice:update_payment',
		'analytics:read',
		'audit:read'
	],
	COMPANY_ADMIN: [
		'tenant:update',
		'membership:manage',
		'vehicle:read',
		'vehicle:create',
		'vehicle:update',
		'driver:read',
		'driver:create',
		'driver:update',
		'customer:read',
		'customer:create',
		'customer:update',
		'shipment:read',
		'shipment:create',
		'shipment:update',
		'shipment:cancel',
		'shipment:assign',
		'shipment:update_status',
		'dispatch:read',
		'invoice:read',
		'invoice:issue',
		'invoice:update_payment',
		'analytics:read',
		'audit:read'
	],
	FLEET_MANAGER: [
		'vehicle:read',
		'vehicle:create',
		'vehicle:update',
		'driver:read',
		'driver:create',
		'driver:update',
		'customer:read',
		'shipment:read',
		'dispatch:read',
		'analytics:read'
	],
	DISPATCHER: [
		'shipment:read',
		'shipment:create',
		'shipment:update',
		'shipment:cancel',
		'shipment:assign',
		'shipment:update_status',
		'customer:read',
		'customer:create',
		'customer:update',
		'vehicle:read',
		'driver:read',
		'dispatch:read',
		'analytics:read'
	],
	DRIVER: ['shipment:update_status'],
	FINANCE_MANAGER: [
		'invoice:read',
		'invoice:issue',
		'invoice:update_payment',
		'shipment:read',
		'customer:read',
		'analytics:read'
	],
	CUSTOMER_USER: ['shipment:read']
} as const satisfies Record<Role, readonly string[]>;

export type Permission = (typeof PERMISSIONS)[Role][number];

export function can(role: Role | null | undefined, permission: Permission): boolean {
	if (!role) return false;
	return (PERMISSIONS[role] as readonly string[]).includes(permission);
}

export const ROLE_LABEL: Record<Role, string> = {
	COMPANY_OWNER: 'Company owner',
	COMPANY_ADMIN: 'Company admin',
	FLEET_MANAGER: 'Fleet manager',
	DISPATCHER: 'Dispatcher',
	DRIVER: 'Driver',
	FINANCE_MANAGER: 'Finance manager',
	CUSTOMER_USER: 'Customer user'
};

export const ROLE_DESCRIPTION: Record<Role, string> = {
	COMPANY_OWNER: 'Full access to the workspace, team and billing.',
	COMPANY_ADMIN: 'Full access to the workspace, team and billing.',
	FLEET_MANAGER: 'Manages vehicles and drivers, reads operations.',
	DISPATCHER: 'Runs shipments, customers and dispatch.',
	DRIVER: 'Sees own assignments and reports shipment status.',
	FINANCE_MANAGER: 'Issues invoices and records payments.',
	CUSTOMER_USER: 'Reads shipments of the linked customer.'
};

export const ROLE_HOME: Record<Role, string> = {
	COMPANY_OWNER: '/app/dashboard',
	COMPANY_ADMIN: '/app/dashboard',
	FLEET_MANAGER: '/app/fleet/vehicles',
	DISPATCHER: '/app/dispatch',
	DRIVER: '/app/my-work',
	FINANCE_MANAGER: '/app/billing',
	CUSTOMER_USER: '/app/shipments'
};

/* --------------------------------------------------------------- lifecycle */

export const SHIPMENT_NEXT: Record<ShipmentStatus, ShipmentStatus[]> = {
	DRAFT: ['PENDING_DISPATCH', 'CANCELLED'],
	PENDING_DISPATCH: ['ASSIGNED', 'ON_HOLD', 'CANCELLED'],
	ASSIGNED: ['PICKED_UP', 'PENDING_DISPATCH', 'CANCELLED'],
	PICKED_UP: ['IN_TRANSIT', 'DELIVERY_FAILED'],
	IN_TRANSIT: ['DELIVERED', 'DELIVERY_FAILED'],
	ON_HOLD: ['PENDING_DISPATCH', 'CANCELLED'],
	DELIVERY_FAILED: ['PENDING_DISPATCH', 'CANCELLED'],
	DELIVERED: [],
	CANCELLED: []
};

export const EDITABLE_STATUSES: ShipmentStatus[] = ['DRAFT', 'PENDING_DISPATCH', 'ON_HOLD'];

/** Statuses the tracking endpoint accepts (drivers and staff). */
export const REPORTABLE_STATUSES: ShipmentStatus[] = [
	'PICKED_UP',
	'IN_TRANSIT',
	'DELIVERED',
	'DELIVERY_FAILED'
];

export function reportableFrom(current: ShipmentStatus): ShipmentStatus[] {
	return SHIPMENT_NEXT[current].filter((s) => REPORTABLE_STATUSES.includes(s));
}

/* ------------------------------------------------------------------ labels */

export const SHIPMENT_STATUS_LABEL: Record<ShipmentStatus, string> = {
	DRAFT: 'Draft',
	PENDING_DISPATCH: 'Pending dispatch',
	ASSIGNED: 'Assigned',
	PICKED_UP: 'Picked up',
	IN_TRANSIT: 'In transit',
	DELIVERED: 'Delivered',
	CANCELLED: 'Cancelled',
	DELIVERY_FAILED: 'Delivery failed',
	ON_HOLD: 'On hold'
};

export const ASSIGNMENT_STATUS_LABEL: Record<AssignmentStatus, string> = {
	PLANNED: 'Planned',
	ACCEPTED: 'Accepted',
	IN_PROGRESS: 'In progress',
	COMPLETED: 'Completed',
	FAILED: 'Failed',
	CANCELLED: 'Cancelled'
};

export const VEHICLE_STATUS_LABEL: Record<VehicleStatus, string> = {
	AVAILABLE: 'Available',
	ASSIGNED: 'Assigned',
	MAINTENANCE: 'Maintenance',
	INACTIVE: 'Inactive'
};

export const VEHICLE_TYPE_LABEL: Record<VehicleType, string> = {
	VAN: 'Van',
	TRUCK: 'Truck',
	PICKUP: 'Pickup',
	TRAILER: 'Trailer',
	OTHER: 'Other'
};

export const DRIVER_STATUS_LABEL: Record<DriverStatus, string> = {
	ACTIVE: 'Active',
	ON_LEAVE: 'On leave',
	INACTIVE: 'Inactive'
};

export const CUSTOMER_STATUS_LABEL: Record<CustomerStatus, string> = {
	ACTIVE: 'Active',
	ARCHIVED: 'Archived'
};

export const PAYMENT_STATUS_LABEL: Record<PaymentStatus, string> = {
	UNPAID: 'Unpaid',
	PARTIALLY_PAID: 'Partially paid',
	PAID: 'Paid'
};

export const ADDRESS_PURPOSE_LABEL: Record<AddressPurpose, string> = {
	PICKUP: 'Pickup',
	DELIVERY: 'Delivery',
	BOTH: 'Pickup & delivery'
};

export const TENANT_STATUS_LABEL: Record<TenantStatus, string> = {
	ACTIVE: 'Active',
	SUSPENDED: 'Suspended',
	UNVERIFIED: 'Unverified'
};

export const MEMBERSHIP_STATUS_LABEL: Record<MembershipStatus, string> = {
	ACTIVE: 'Active',
	SUSPENDED: 'Suspended'
};

export const INVITATION_STATUS_LABEL: Record<InvitationStatus, string> = {
	PENDING: 'Pending',
	ACCEPTED: 'Accepted',
	DECLINED: 'Declined',
	REVOKED: 'Revoked'
};

/* ------------------------------------------------------------------- tone */

export type Tone = 'neutral' | 'brand' | 'indigo' | 'success' | 'warning' | 'danger' | 'dark';

export const SHIPMENT_STATUS_TONE: Record<ShipmentStatus, Tone> = {
	DRAFT: 'neutral',
	PENDING_DISPATCH: 'warning',
	ASSIGNED: 'indigo',
	PICKED_UP: 'brand',
	IN_TRANSIT: 'indigo',
	DELIVERED: 'success',
	CANCELLED: 'danger',
	DELIVERY_FAILED: 'danger',
	ON_HOLD: 'warning'
};

export const ASSIGNMENT_STATUS_TONE: Record<AssignmentStatus, Tone> = {
	PLANNED: 'warning',
	ACCEPTED: 'brand',
	IN_PROGRESS: 'indigo',
	COMPLETED: 'success',
	FAILED: 'danger',
	CANCELLED: 'neutral'
};

export const PAYMENT_STATUS_TONE: Record<PaymentStatus, Tone> = {
	UNPAID: 'warning',
	PARTIALLY_PAID: 'brand',
	PAID: 'success'
};

export const VEHICLE_STATUS_TONE: Record<VehicleStatus, Tone> = {
	AVAILABLE: 'success',
	ASSIGNED: 'indigo',
	MAINTENANCE: 'warning',
	INACTIVE: 'neutral'
};

export const DRIVER_STATUS_TONE: Record<DriverStatus, Tone> = {
	ACTIVE: 'success',
	ON_LEAVE: 'warning',
	INACTIVE: 'neutral'
};

export const TENANT_STATUS_TONE: Record<TenantStatus, Tone> = {
	ACTIVE: 'success',
	SUSPENDED: 'danger',
	UNVERIFIED: 'warning'
};

/* ------------------------------------------------------------------- nav */

export type NavItem = {
	label: string;
	href: string;
	icon: string;
	permission?: Permission;
	roles?: Role[];
	exact?: boolean;
};

export type NavSection = { title: string; items: NavItem[] };

export const NAV: NavSection[] = [
	{
		title: 'Operate',
		items: [
			{
				label: 'Dashboard',
				href: '/app/dashboard',
				icon: 'dashboard',
				permission: 'analytics:read'
			},
			{
				label: 'Shipments',
				href: '/app/shipments',
				icon: 'package',
				permission: 'shipment:read'
			},
			{
				label: 'Dispatch',
				href: '/app/dispatch',
				icon: 'route',
				permission: 'dispatch:read'
			},
			{
				label: 'My work',
				href: '/app/my-work',
				icon: 'truck',
				roles: ['DRIVER']
			}
		]
	},
	{
		title: 'Resources',
		items: [
			{
				label: 'Fleet',
				href: '/app/fleet/vehicles',
				icon: 'car',
				permission: 'vehicle:read'
			},
			{
				label: 'Customers',
				href: '/app/customers',
				icon: 'users',
				permission: 'customer:read'
			}
		]
	},
	{
		title: 'Money',
		items: [
			{
				label: 'Billing',
				href: '/app/billing',
				icon: 'receipt',
				permission: 'invoice:read'
			}
		]
	},
	{
		title: 'Admin',
		items: [
			{ label: 'Team', href: '/app/team', icon: 'shield', permission: 'membership:manage' },
			{ label: 'Inbox', href: '/app/inbox', icon: 'inbox' }
		]
	}
];

export function navFor(role: Role | null, platformAdmin = false): NavSection[] {
	if (platformAdmin) return [];
	return NAV.map((section) => ({
		...section,
		items: section.items.filter(
			(item) =>
				(!item.permission || can(role, item.permission)) &&
				(!item.roles || (role != null && item.roles.includes(role)))
		)
	})).filter((section) => section.items.length > 0);
}

/* ----------------------------------------------------------------- errors */

export const ERROR_TITLE: Record<string, string> = {
	VALIDATION_FAILED: 'Check the highlighted fields',
	RESOURCE_NOT_FOUND: 'Not found',
	ACCESS_DENIED: 'You do not have access',
	CONFLICT: 'This conflicts with existing data',
	BUSINESS_RULE_VIOLATION: 'This action is not allowed',
	TENANT_CONTEXT_REQUIRED: 'Choose a workspace first',
	EMAIL_NOT_VERIFIED: 'Verify your email first',
	AUTHENTICATION_REQUIRED: 'Sign in to continue',
	RATE_LIMIT_EXCEEDED: 'Too many attempts',
	RATE_LIMIT_UNAVAILABLE: 'Service temporarily unavailable',
	CLIENT_IP_UNAVAILABLE: 'Request could not be verified'
};

export const DAY_MS = 86_400_000;
export const MIN_PASSWORD_LENGTH = 10;
export const MAX_PAGE_SIZE = 100;
