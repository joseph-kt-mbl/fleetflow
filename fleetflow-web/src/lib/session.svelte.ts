import { ApiError, api } from './api';
import { clearSession, loadSession, saveSession } from './tokens';
import type { LoginResponse, Me, Role } from './contract';

class SessionStore {
	data = $state<LoginResponse | null>(null);
	me = $state<Me | null>(null);
	ready = $state(false);
	expired = $state(false);

	get role(): Role | null {
		return this.data?.role ?? null;
	}

	get platformAdmin(): boolean {
		return Boolean(this.data?.platformAdmin);
	}

	get tenantId(): string | null {
		return this.data?.tenantId ?? null;
	}

	get loggedIn(): boolean {
		return Boolean(this.data?.accessToken);
	}

	get workspaces() {
		return this.data?.workspaces ?? [];
	}

	get tenantName(): string {
		const match = this.workspaces.find((w) => w.tenantId === this.tenantId);
		return match?.tenantName ?? (this.platformAdmin ? 'FleetFlow platform' : 'Workspace');
	}

	get userName(): string {
		return this.me?.name ?? this.me?.email?.split('@')[0] ?? '';
	}

	get email(): string {
		return this.me?.email ?? '';
	}

	syncFromStorage() {
		const saved = loadSession();
		if (saved) this.data = saved;
	}

	async init() {
		if (this.ready) return;
		const saved = loadSession();
		if (!saved) {
			this.ready = true;
			return;
		}
		this.data = saved;
		try {
			this.me = await api.get<Me>('/me');
		} catch (err) {
			if (err instanceof ApiError && (err.status === 401 || err.status === 403)) {
				clearSession();
				this.data = null;
				this.me = null;
			}
		} finally {
			this.ready = true;
		}
	}

	async accept(response: LoginResponse) {
		saveSession(response);
		this.data = response;
		this.expired = false;
		this.me = null;
		try {
			this.me = await api.get<Me>('/me');
		} catch {
			/* /me is a convenience; token state remains valid */
		}
	}

	async signIn(email: string, password: string, tenantId?: string) {
		const response = await api.post<LoginResponse>('/auth/login', { email, password, tenantId });
		await this.accept(response);
		return response;
	}

	async selectWorkspace(tenantId: string) {
		const response = await api.post<LoginResponse>('/auth/select-tenant', { tenantId });
		await this.accept(response);
		return response;
	}

	async signOut() {
		const refreshToken = this.data?.refreshToken;
		try {
			await api.post('/auth/logout', { refreshToken });
		} catch {
			/* logout is idempotent */
		}
		this.reset();
	}

	async signOutEverywhere() {
		try {
			await api.post('/auth/logout-all');
		} finally {
			this.reset();
		}
	}

	reset() {
		clearSession();
		this.data = null;
		this.me = null;
		this.expired = false;
	}

	markExpired() {
		this.data = null;
		this.me = null;
		this.expired = true;
	}
}

export const session = new SessionStore();

if (typeof window !== 'undefined') {
	window.addEventListener('ff:session-expired', () => session.markExpired());
	window.addEventListener('ff:session', (event) => {
		const detail = (event as CustomEvent<LoginResponse>).detail;
		if (detail) session.data = detail;
	});
}
