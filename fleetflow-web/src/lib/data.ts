import { api, downloadBlob } from './api';
import type {
	Assignment,
	AssignmentHistoryItem,
	AssignmentStatus,
	AuditEntry,
	Contact,
	Customer,
	DeliveryPerformance,
	Driver,
	DriverStatus,
	EligibleResources,
	FleetUtilization,
	Invitation,
	InvitationCreated,
	Invoice,
	LoginResponse,
	Me,
	Member,
	MembershipStatus,
	MyAssignment,
	Notification,
	PageResponse,
	PaymentStatus,
	Shipment,
	ShipmentCounts,
	ShipmentRequest,
	ShipmentStatus,
	ShipmentUpdate,
	Tenant,
	Tracking,
	Vehicle,
	VehicleStatus
} from './contract';
import { qs } from './utils';

type Paging = { page?: number; size?: number };

export const getMe = () => api.get<Me>('/me');
export const getLinkedAccounts = () =>
	api.get<import('./contract').LinkedOAuthAccount[]>('/me/oauth-accounts');
export const startGoogleLink = () =>
	api.post<import('./contract').OAuthLinkStart>('/me/oauth-accounts/google/link');
export const getTenant = () => api.get<Tenant>('/tenant');
export const updateTenant = (body: { name: string; contactEmail?: string | null; contactPhone?: string | null }) =>
	api.put<Tenant>('/tenant', body);
export const getMembers = () => api.get<Member[]>('/memberships');
export const updateMember = (id: string, body: { role?: string; status?: MembershipStatus }) =>
	api.patch<Member>(`/memberships/${id}`, body);
export const getInvitations = (p: Paging = {}) =>
	api.get<PageResponse<Invitation>>(`/invitations${qs({ page: p.page ?? 0, size: p.size ?? 20 })}`);
export const invite = (body: { email: string; role: string }) =>
	api.post<InvitationCreated>('/invitations', body);
export const revokeInvitation = (id: string) => api.delete<void>(`/invitations/${id}`);
export const acceptInvitation = (body: { token: string; name?: string; password: string }) =>
	api.post<LoginResponse>('/invitations/accept', body);
export const declineInvitation = (token: string) => api.post<void>('/invitations/decline', { token });

export const getVehicles = (p: Paging & { status?: VehicleStatus } = {}) =>
	api.get<PageResponse<Vehicle>>(`/vehicles${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20 })}`);
export const getVehicle = (id: string) => api.get<Vehicle>(`/vehicles/${id}`);
export const createVehicle = (body: {
	registrationNumber: string;
	make: string;
	model: string;
	type: string;
	capacityKg: number;
	capacityVolume?: number | null;
}) => api.post<Vehicle>('/vehicles', body);
export const updateVehicle = (
	id: string,
	body: {
		make?: string;
		model?: string;
		type?: string;
		capacityKg?: number;
		capacityVolume?: number | null;
		status?: VehicleStatus;
	}
) => api.patch<Vehicle>(`/vehicles/${id}`, body);

export const getDrivers = (p: Paging & { status?: DriverStatus } = {}) =>
	api.get<PageResponse<Driver>>(`/drivers${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20 })}`);
export const getDriver = (id: string) => api.get<Driver>(`/drivers/${id}`);
export const createDriver = (body: {
	firstName: string;
	lastName: string;
	phone?: string | null;
	email?: string | null;
	licenseNumber: string;
	licenseExpiry: string;
	userId?: string | null;
}) => api.post<Driver>('/drivers', body);
export const updateDriver = (
	id: string,
	body: {
		firstName?: string;
		lastName?: string;
		phone?: string | null;
		email?: string | null;
		licenseNumber?: string;
		licenseExpiry?: string;
		status?: DriverStatus;
		userId?: string | null;
	}
) => api.patch<Driver>(`/drivers/${id}`, body);

export const getCustomers = (p: Paging & { status?: string } = {}) =>
	api.get<PageResponse<Customer>>(`/customers${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20 })}`);
export const getCustomer = (id: string) => api.get<Customer>(`/customers/${id}`);
export const createCustomer = (body: {
	name: string;
	contactName: string;
	jobTitle?: string | null;
	email?: string | null;
	phone?: string | null;
	userId?: string | null;
}) => api.post<Customer>('/customers', body);
export const updateCustomer = (id: string, body: { name?: string; userId?: string | null }) =>
	api.patch<Customer>(`/customers/${id}`, body);
export const archiveCustomer = (id: string) => api.post<Customer>(`/customers/${id}/archive`);
export const getContacts = (customerId: string) => api.get<Contact[]>(`/customers/${customerId}/contacts`);
export const createContact = (
	customerId: string,
	body: { name: string; jobTitle?: string | null; email?: string | null; phone?: string | null; primary?: boolean | null }
) => api.post<Contact>(`/customers/${customerId}/contacts`, body);
export const updateContact = (
	customerId: string,
	contactId: string,
	body: { name?: string; jobTitle?: string | null; email?: string | null; phone?: string | null; primary?: boolean }
) => api.patch<Contact>(`/customers/${customerId}/contacts/${contactId}`, body);
export const deleteContact = (customerId: string, contactId: string) =>
	api.delete<void>(`/customers/${customerId}/contacts/${contactId}`);
export const getAddresses = (customerId: string, includeArchived = false) =>
	api.get<import('./contract').Address[]>(
		`/customers/${customerId}/addresses${qs({ includeArchived })}`
	);
export const createAddress = (
	customerId: string,
	body: { label: string; purpose: string; address: string; city: string; country: string }
) => api.post<import('./contract').Address>(`/customers/${customerId}/addresses`, body);
export const updateAddress = (
	customerId: string,
	addressId: string,
	body: { label?: string; purpose?: string; address?: string; city?: string; country?: string }
) => api.patch<import('./contract').Address>(`/customers/${customerId}/addresses/${addressId}`, body);
export const archiveAddress = (customerId: string, addressId: string) =>
	api.delete<void>(`/customers/${customerId}/addresses/${addressId}`);

export const getShipments = (p: Paging & { status?: ShipmentStatus } = {}) =>
	api.get<PageResponse<Shipment>>(`/shipments${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20 })}`);
export const getShipment = (id: string) => api.get<Shipment>(`/shipments/${id}`);
export const createShipment = (body: ShipmentRequest) => api.post<Shipment>('/shipments', body);
export const updateShipment = (id: string, body: ShipmentUpdate) => api.patch<Shipment>(`/shipments/${id}`, body);
export const submitShipment = (id: string) => api.post<Shipment>(`/shipments/${id}/submit`);
export const holdShipment = (id: string, reason: string) => api.post<Shipment>(`/shipments/${id}/hold`, { reason });
export const releaseShipment = (id: string) => api.post<Shipment>(`/shipments/${id}/release`);
export const cancelShipment = (id: string, reason: string) =>
	api.post<Shipment>(`/shipments/${id}/cancel`, { reason });

export const getAssignments = (p: Paging & { status?: AssignmentStatus } = {}) =>
	api.get<PageResponse<Assignment>>(`/assignments${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20 })}`);
export const getAssignment = (id: string) => api.get<Assignment>(`/assignments/${id}`);
export const assign = (body: {
	shipmentId: string;
	driverId: string;
	vehicleId: string;
	plannedStart: string;
	plannedEnd: string;
}) => api.post<Assignment>('/assignments', body);
export const cancelAssignment = (id: string, reason: string) =>
	api.post<Assignment>(`/assignments/${id}/cancel`, { reason });
export const reassign = (
	id: string,
	body: { driverId: string; vehicleId: string; plannedStart: string; plannedEnd: string; reason: string }
) => api.post<Assignment>(`/assignments/${id}/reassign`, body);
export const acceptAssignment = (id: string) => api.post<Assignment>(`/assignments/${id}/accept`);
export const getEligible = (shipmentId: string, start: string, end: string) =>
	api.get<EligibleResources>(`/dispatch/eligible${qs({ shipmentId, start, end })}`);
export const getMyAssignments = () => api.get<MyAssignment[]>('/assignments/my');
export const getMyHistory = (p: Paging & { status?: AssignmentStatus } = {}) =>
	api.get<PageResponse<AssignmentHistoryItem>>(
		`/assignments/my/history${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20 })}`
	);
export const getDriverAssignments = (driverId: string, p: Paging & { status?: AssignmentStatus } = {}) =>
	api.get<PageResponse<AssignmentHistoryItem>>(
		`/drivers/${driverId}/assignments${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20 })}`
	);
export const getVehicleAssignments = (vehicleId: string, p: Paging & { status?: AssignmentStatus } = {}) =>
	api.get<PageResponse<AssignmentHistoryItem>>(
		`/vehicles/${vehicleId}/assignments${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20 })}`
	);
export const getShipmentAssignments = (shipmentId: string) =>
	api.get<AssignmentHistoryItem[]>(`/shipments/${shipmentId}/assignments`);

export const getInvoices = (p: Paging & { paymentStatus?: PaymentStatus } = {}) =>
	api.get<PageResponse<Invoice>>(`/invoices${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20 })}`);
export const getInvoice = (id: string) => api.get<Invoice>(`/invoices/${id}`);
export const createInvoice = (body: {
	shipmentId: string;
	amount: number;
	currency: string;
	dueDate?: string | null;
}) => api.post<Invoice>('/invoices', body);
export const updatePayment = (id: string, body: { paymentStatus: PaymentStatus; paidAmount?: number }) =>
	api.patch<Invoice>(`/invoices/${id}/payment-status`, body);
export const exportInvoice = (id: string, format: 'pdf' | 'csv' = 'pdf') =>
	downloadBlob(`/export/invoices/${id}?format=${format.toUpperCase()}`);

export const getTracking = (shipmentId: string) => api.get<Tracking>(`/shipments/${shipmentId}/tracking`);
export const updateShipmentStatus = (
	shipmentId: string,
	body: { status: ShipmentStatus; note?: string; latitude?: number; longitude?: number }
) => api.post<Tracking>(`/shipments/${shipmentId}/status-updates`, body);
export const recordLocation = (
	shipmentId: string,
	body: { latitude: number; longitude: number; accuracyM?: number }
) => api.post<Tracking>(`/shipments/${shipmentId}/locations`, body);

export const getNotifications = (p: Paging & { unreadOnly?: boolean } = {}) =>
	api.get<PageResponse<Notification>>(
		`/notifications${qs({ ...p, page: p.page ?? 0, size: p.size ?? 20, unreadOnly: p.unreadOnly })}`
	);
export const markNotificationRead = (id: string) => api.post<Notification>(`/notifications/${id}/read`);
export const unreadCount = async (): Promise<number> => {
	const result = await getNotifications({ page: 0, size: 1, unreadOnly: true });
	return result.totalElements;
};

export const getShipmentCounts = (from?: string, to?: string) =>
	api.get<ShipmentCounts>(`/analytics/shipments${qs({ from, to })}`);
export const getFleetUtilization = () => api.get<FleetUtilization>('/analytics/fleet-utilization');
export const getDeliveryPerformance = (from?: string, to?: string) =>
	api.get<DeliveryPerformance>(`/analytics/delivery-performance${qs({ from, to })}`);

export const getAudit = (p: Paging = {}) =>
	api.get<PageResponse<AuditEntry>>(`/audit${qs({ page: p.page ?? 0, size: p.size ?? 20 })}`);

export const getPlatformTenants = (p: Paging = {}) =>
	api.get<PageResponse<import('./contract').PlatformTenant>>(
		`/platform/tenants${qs({ page: p.page ?? 0, size: p.size ?? 20 })}`
	);
export const suspendTenant = (id: string) =>
	api.post<import('./contract').PlatformTenant>(`/platform/tenants/${id}/suspend`);
export const reactivateTenant = (id: string) =>
	api.post<import('./contract').PlatformTenant>(`/platform/tenants/${id}/reactivate`);
