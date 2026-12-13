import type { LoginResponse } from './contract';

const KEY = 'ff.auth.v1';

let memory: LoginResponse | null = null;

function storage(): Storage | null {
	try {
		if (typeof window === 'undefined') return null;
		return window.sessionStorage;
	} catch {
		return null;
	}
}

export function loadSession(): LoginResponse | null {
	if (memory) return memory;
	const raw = storage()?.getItem(KEY);
	if (!raw) return null;
	try {
		const parsed = JSON.parse(raw) as LoginResponse;
		if (!parsed?.accessToken) return null;
		memory = parsed;
		return parsed;
	} catch {
		storage()?.removeItem(KEY);
		return null;
	}
}

export function saveSession(session: LoginResponse): void {
	memory = session;
	try {
		storage()?.setItem(KEY, JSON.stringify(session));
	} catch {
		/* storage can be unavailable in private mode */
	}
}

export function clearSession(): void {
	memory = null;
	try {
		storage()?.removeItem(KEY);
	} catch {
		/* ignore */
	}
}
