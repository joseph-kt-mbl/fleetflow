import { QueryClient } from '@tanstack/svelte-query';
import { ApiError } from './api';

export const queryClient = new QueryClient({
	defaultOptions: {
		queries: {
			staleTime: 20_000,
			gcTime: 10 * 60_000,
			refetchOnWindowFocus: true,
			retry: (failureCount, error) => {
				if (error instanceof ApiError) {
					if (error.status >= 400 && error.status < 500) return false;
					if (error.code === 'NETWORK_ERROR') return failureCount < 1;
				}
				return failureCount < 1;
			}
		},
		mutations: { retry: false }
	}
});

export const qk = {
	me: ['me'] as const,
	tenant: ['tenant'] as const,
	members: ['members'] as const,
	invitations: (page = 0, size = 20) => ['invitations', page, size] as const,
	vehicles: (params: unknown) => ['vehicles', params] as const,
	vehicle: (id: string) => ['vehicle', id] as const,
	drivers: (params: unknown) => ['drivers', params] as const,
	driver: (id: string) => ['driver', id] as const,
	customers: (params: unknown) => ['customers', params] as const,
	customer: (id: string) => ['customer', id] as const,
	contacts: (id: string) => ['customer', id, 'contacts'] as const,
	addresses: (id: string) => ['customer', id, 'addresses'] as const,
	shipments: (params: unknown) => ['shipments', params] as const,
	shipment: (id: string) => ['shipment', id] as const,
	tracking: (id: string) => ['shipment', id, 'tracking'] as const,
	assignmentOfShipment: (id: string) => ['shipment', id, 'assignments'] as const,
	assignments: (params: unknown) => ['assignments', params] as const,
	myAssignments: ['assignments', 'my'] as const,
	myHistory: (params: unknown) => ['assignments', 'my', 'history', params] as const,
	driverHistory: (id: string, page: number) => ['driver', id, 'assignments', page] as const,
	vehicleHistory: (id: string, page: number) => ['vehicle', id, 'assignments', page] as const,
	invoices: (params: unknown) => ['invoices', params] as const,
	invoice: (id: string) => ['invoice', id] as const,
	notifications: (params: unknown) => ['notifications', params] as const,
	analyticsShipments: (params: unknown) => ['analytics', 'shipments', params] as const,
	analyticsFleet: ['analytics', 'fleet'] as const,
	analyticsPerformance: (params: unknown) => ['analytics', 'performance', params] as const,
	audit: (page: number) => ['audit', page] as const,
	tenants: (page: number) => ['platform', 'tenants', page] as const
};

/** Mutations change related aggregates; refresh the domain reads. */
export function invalidateAll() {
	return queryClient.invalidateQueries();
}
