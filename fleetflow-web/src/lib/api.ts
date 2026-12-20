import { API_BASE, type LoginResponse } from './contract';
import { clearSession, loadSession, saveSession } from './tokens';

export class ApiError extends Error {
	readonly status: number;
	readonly code: string;
	readonly correlationId: string | null;
	readonly details: string[];
	readonly retryAfter: number | null;

	constructor(opts: {
		status: number;
		code: string;
		message: string;
		correlationId?: string | null;
		details?: string[];
		retryAfter?: number | null;
	}) {
		super(opts.message);
		this.name = 'ApiError';
		this.status = opts.status;
		this.code = opts.code;
		this.correlationId = opts.correlationId ?? null;
		this.details = opts.details ?? [];
		this.retryAfter = opts.retryAfter ?? null;
	}

	get isRateLimited() {
		return this.status === 429 || this.code === 'RATE_LIMIT_EXCEEDED';
	}

	get isUnavailable() {
		return this.status === 503 || this.code === 'RATE_LIMIT_UNAVAILABLE';
	}

	get isAuth() {
		return this.status === 401;
	}
}

export type CallEntry = {
	id: number;
	at: number;
	method: string;
	path: string;
	status: number | null;
	ms: number;
	correlationId: string | null;
	errorCode: string | null;
};

let callId = 0;
const callEntries: CallEntry[] = [];
const callListeners = new Set<(entries: CallEntry[]) => void>();

export function subscribeCalls(fn: (entries: CallEntry[]) => void) {
	callListeners.add(fn);
	fn([...callEntries]);
	return () => callListeners.delete(fn);
}

function logCall(entry: Omit<CallEntry, 'id'>) {
	callEntries.unshift({ id: ++callId, ...entry });
	if (callEntries.length > 120) callEntries.length = 120;
	for (const fn of callListeners) fn([...callEntries]);
}

export function clearCalls() {
	callEntries.length = 0;
	for (const fn of callListeners) fn([]);
}

type Options = {
	method?: string;
	body?: unknown;
	auth?: boolean;
	retry?: boolean;
	headers?: Record<string, string>;
	signal?: AbortSignal;
};

function parseRetryAfter(res: Response): number | null {
	const raw = res.headers.get('Retry-After') ?? res.headers.get('retry-after');
	if (!raw) return null;
	const seconds = Number(raw);
	if (Number.isFinite(seconds)) return Math.max(0, Math.ceil(seconds));
	const date = new Date(raw).getTime();
	if (Number.isNaN(date)) return null;
	return Math.max(0, Math.ceil((date - Date.now()) / 1000));
}

async function toApiError(res: Response): Promise<ApiError> {
	let body: Record<string, unknown> = {};
	try {
		body = (await res.json()) as Record<string, unknown>;
	} catch {
		/* proxies and 5xx can return html */
	}
	const details = Array.isArray(body.details)
		? body.details.map((d) => (typeof d === 'string' ? d : JSON.stringify(d)))
		: [];
	const code =
		typeof body.code === 'string'
			? body.code
			: res.status === 401
				? 'AUTHENTICATION_REQUIRED'
				: res.status === 403
					? 'ACCESS_DENIED'
					: res.status === 404
						? 'RESOURCE_NOT_FOUND'
						: res.status === 429
							? 'RATE_LIMIT_EXCEEDED'
							: `HTTP_${res.status}`;
	const message =
		typeof body.message === 'string'
			? body.message
			: res.status === 503
				? 'The service is temporarily unavailable. Please retry shortly.'
				: `Request failed (${res.status})`;
	return new ApiError({
		status: res.status,
		code,
		message,
		correlationId:
			(typeof body.correlationId === 'string' ? body.correlationId : null) ??
			res.headers.get('X-Correlation-Id'),
		details,
		retryAfter: parseRetryAfter(res)
	});
}

let refreshPromise: Promise<LoginResponse> | null = null;

export async function refreshSession(): Promise<LoginResponse> {
	if (refreshPromise) return refreshPromise;
	const current = loadSession();
	if (!current?.refreshToken) throw new ApiError({ status: 401, code: 'SESSION_EXPIRED', message: 'Session ended' });

	refreshPromise = (async () => {
		const res = await request<LoginResponse>('/auth/refresh', {
			method: 'POST',
			body: { refreshToken: current.refreshToken },
			auth: false,
			retry: false
		});
		saveSession(res);
		if (typeof window !== 'undefined') {
			window.dispatchEvent(new CustomEvent('ff:session', { detail: res }));
		}
		return res;
	})()
		.catch((err) => {
			if (err instanceof ApiError && (err.status === 401 || err.status === 403)) expireSession();
			throw err;
		})
		.finally(() => {
			refreshPromise = null;
		});

	return refreshPromise;
}

export function expireSession() {
	clearSession();
	if (typeof window !== 'undefined') {
		window.dispatchEvent(new CustomEvent('ff:session-expired'));
	}
}

export async function request<T>(path: string, options: Options = {}): Promise<T> {
	const {
		method = 'GET',
		body,
		auth = true,
		retry = true,
		headers = {},
		signal
	} = options;
	const started = performance.now();
	const session = loadSession();
	const finalHeaders: Record<string, string> = {
		Accept: 'application/json',
		'X-Correlation-Id': crypto.randomUUID(),
		...headers
	};
	if (body !== undefined) finalHeaders['Content-Type'] = 'application/json';
	if (auth && session?.accessToken) finalHeaders.Authorization = `Bearer ${session.accessToken}`;

	let res: Response;
	try {
		res = await fetch(`${API_BASE}${path}`, {
			method,
			headers: finalHeaders,
			body: body === undefined ? undefined : JSON.stringify(body),
			signal,
			credentials: 'include'
		});
	} catch (err) {
		logCall({
			at: started,
			method,
			path,
			status: null,
			ms: Math.round(performance.now() - started),
			correlationId: null,
			errorCode: 'NETWORK_ERROR'
		});
		if ((err as Error)?.name === 'AbortError') throw err;
		throw new ApiError({
			status: 0,
			code: 'NETWORK_ERROR',
			message: 'Cannot reach the FleetFlow API. Check that the backend is running.'
		});
	}

	if (res.status === 401 && auth && retry && session?.refreshToken) {
		try {
			await refreshSession();
			return await request<T>(path, { ...options, retry: false });
		} catch {
			const error = await toApiError(res);
			logCall({
				at: started,
				method,
				path,
				status: res.status,
				ms: Math.round(performance.now() - started),
				correlationId: error.correlationId,
				errorCode: error.code
			});
			throw error;
		}
	}

	if (!res.ok) {
		const error = await toApiError(res);
		logCall({
			at: started,
			method,
			path,
			status: res.status,
			ms: Math.round(performance.now() - started),
			correlationId: error.correlationId,
			errorCode: error.code
		});
		throw error;
	}

	logCall({
		at: started,
		method,
		path,
		status: res.status,
		ms: Math.round(performance.now() - started),
		correlationId: res.headers.get('X-Correlation-Id'),
		errorCode: null
	});

	if (res.status === 204) return undefined as T;
	const text = await res.text();
	if (!text) return undefined as T;
	return JSON.parse(text) as T;
}

export const api = {
	get: <T>(path: string, signal?: AbortSignal) => request<T>(path, { signal }),
	post: <T>(path: string, body?: unknown) => request<T>(path, { method: 'POST', body }),
	patch: <T>(path: string, body?: unknown) => request<T>(path, { method: 'PATCH', body }),
	put: <T>(path: string, body?: unknown) => request<T>(path, { method: 'PUT', body }),
	delete: <T>(path: string) => request<T>(path, { method: 'DELETE' })
};

export async function downloadBlob(path: string): Promise<{ blob: Blob; filename: string }> {
	const session = loadSession();
	const res = await fetch(`${API_BASE}${path}`, {
		headers: {
			...(session?.accessToken ? { Authorization: `Bearer ${session.accessToken}` } : {}),
			'X-Correlation-Id': crypto.randomUUID()
		},
		credentials: 'include'
	});
	if (res.status === 401 && session?.refreshToken) {
		await refreshSession();
		return downloadBlob(path);
	}
	if (!res.ok) throw await toApiError(res);
	const disposition = res.headers.get('Content-Disposition') ?? '';
	const match = /filename="?([^";]+)"?/i.exec(disposition);
	const contentType = res.headers.get('Content-Type') ?? '';
	const extension = contentType.includes('pdf') ? 'pdf' : contentType.includes('csv') ? 'csv' : 'bin';
	return {
		blob: await res.blob(),
		filename: match?.[1] ?? `fleetflow-export.${extension}`
	};
}
