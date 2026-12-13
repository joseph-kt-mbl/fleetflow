import { MIN_PASSWORD_LENGTH, type LoginResponse, ROLE_HOME } from './contract';

export function authHome(response: LoginResponse): string {
	if (response.platformAdmin) return '/platform/tenants';
	if (!response.tenantId) return '/select-workspace';
	return response.role ? ROLE_HOME[response.role] : '/select-workspace';
}

export function validEmail(value: string): boolean {
	return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim());
}

export function required(value: string): boolean {
	return value.trim().length > 0;
}

export function passwordProblem(password: string): string | null {
	if (password.length < MIN_PASSWORD_LENGTH) {
		return `Use at least ${MIN_PASSWORD_LENGTH} characters.`;
	}
	if (password.length > 100) return 'Use at most 100 characters.';
	return null;
}

export function confirmProblem(password: string, confirm: string): string | null {
	if (password !== confirm) return 'Passwords do not match.';
	return null;
}

export function safeNext(raw: string | null): string | null {
	if (!raw) return null;
	if (!raw.startsWith('/') || raw.startsWith('//')) return null;
	return raw;
}


