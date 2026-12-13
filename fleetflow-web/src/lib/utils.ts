import { clsx, type ClassValue } from 'clsx';
import { twMerge } from 'tailwind-merge';

export function cn(...inputs: ClassValue[]) {
	return twMerge(clsx(inputs));
}

const DATE_FMT = new Intl.DateTimeFormat('en-GB', {
	day: '2-digit',
	month: 'short',
	year: 'numeric'
});
const DATETIME_FMT = new Intl.DateTimeFormat('en-GB', {
	day: '2-digit',
	month: 'short',
	year: 'numeric',
	hour: '2-digit',
	minute: '2-digit',
	hour12: false
});
const SHORT_FMT = new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short' });
const TIME_FMT = new Intl.DateTimeFormat('en-GB', {
	hour: '2-digit',
	minute: '2-digit',
	hour12: false
});

export function formatDate(value: string | number | Date | null | undefined): string {
	if (!value) return '—';
	const d = new Date(value);
	return Number.isNaN(d.getTime()) ? '—' : DATE_FMT.format(d);
}

export function formatDateTime(value: string | number | Date | null | undefined): string {
	if (!value) return '—';
	const d = new Date(value);
	return Number.isNaN(d.getTime()) ? '—' : DATETIME_FMT.format(d);
}

export function formatShort(value: string | number | Date | null | undefined): string {
	if (!value) return '—';
	return SHORT_FMT.format(new Date(value));
}

export function formatTime(value: string | number | Date | null | undefined): string {
	if (!value) return '—';
	return TIME_FMT.format(new Date(value));
}

export function formatDateOnly(value: string | null | undefined): string {
	if (!value) return '—';
	const [y, m, d] = value.split('-').map(Number);
	if (!y || !m || !d) return value;
	return DATE_FMT.format(new Date(y, m - 1, d));
}

export function relativeTime(value: string | number | Date | null | undefined): string {
	if (!value) return '—';
	const then = new Date(value).getTime();
	const diff = then - Date.now();
	const abs = Math.abs(diff);
	const units: [Intl.RelativeTimeFormatUnit, number][] = [
		['year', 31_536_000_000],
		['month', 2_592_000_000],
		['day', 86_400_000],
		['hour', 3_600_000],
		['minute', 60_000]
	];
	const rtf = new Intl.RelativeTimeFormat('en', { numeric: 'auto' });
	for (const [unit, ms] of units) {
		if (abs >= ms) return rtf.format(Math.round(diff / ms), unit);
	}
	return 'just now';
}

export function money(amount: number | string | null | undefined, currency = 'USD'): string {
	const n = typeof amount === 'string' ? Number(amount) : (amount ?? 0);
	try {
		return new Intl.NumberFormat('en-US', {
			style: 'currency',
			currency: currency || 'USD'
		}).format(n);
	} catch {
		return `${currency} ${n.toFixed(2)}`;
	}
}

export function compactNumber(value: number | null | undefined): string {
	return new Intl.NumberFormat('en', { notation: 'compact', maximumFractionDigits: 1 }).format(
		value ?? 0
	);
}

export function initials(name: string | null | undefined): string {
	if (!name) return '?';
	return name
		.trim()
		.split(/\s+/)
		.slice(0, 2)
		.map((p) => p[0]?.toUpperCase())
		.join('');
}

export function titleCase(value: string | null | undefined): string {
	if (!value) return '—';
	return value
		.toLowerCase()
		.split(/[_\s-]+/)
		.filter(Boolean)
		.map((w) => w[0]?.toUpperCase() + w.slice(1))
		.join(' ');
}

export function truncate(value: string | null | undefined, max = 80): string {
	if (!value) return '—';
	return value.length > max ? `${value.slice(0, max - 1)}…` : value;
}

export function qs(params: Record<string, string | number | boolean | null | undefined>): string {
	const search = new URLSearchParams();
	for (const [key, value] of Object.entries(params)) {
		if (value === null || value === undefined || value === '') continue;
		search.set(key, String(value));
	}
	const out = search.toString();
	return out ? `?${out}` : '';
}

/** ISO instant for the API from a local datetime-local value. */
export function isoFromLocal(value: string | null | undefined): string | null {
	if (!value) return null;
	const d = new Date(value);
	return Number.isNaN(d.getTime()) ? null : d.toISOString();
}

/** datetime-local value from an ISO instant, in the browser timezone. */
export function localFromIso(value: string | null | undefined): string {
	if (!value) return '';
	const d = new Date(value);
	const pad = (n: number) => String(n).padStart(2, '0');
	return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function localInput(daysFromNow = 0, hour = 9): string {
	const d = new Date();
	d.setDate(d.getDate() + daysFromNow);
	d.setHours(hour, 0, 0, 0);
	return localFromIso(d.toISOString());
}

export function todayInput(): string {
	const d = new Date();
	const pad = (n: number) => String(n).padStart(2, '0');
	return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function addDaysInput(days: number): string {
	const d = new Date();
	d.setDate(d.getDate() + days);
	const pad = (n: number) => String(n).padStart(2, '0');
	return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function isOverdue(value: string | null | undefined, status?: string): boolean {
	if (!value) return false;
	if (status === 'DELIVERED' || status === 'CANCELLED') return false;
	return new Date(value).getTime() < Date.now();
}

export function daysUntil(value: string | null | undefined): number | null {
	if (!value) return null;
	const d = new Date(value);
	if (Number.isNaN(d.getTime())) return null;
	return Math.ceil((d.getTime() - Date.now()) / 86_400_000);
}

export function download(blob: Blob, filename: string) {
	const url = URL.createObjectURL(blob);
	const a = document.createElement('a');
	a.href = url;
	a.download = filename;
	document.body.appendChild(a);
	a.click();
	a.remove();
	URL.revokeObjectURL(url);
}

export function copyText(text: string): Promise<void> {
	return navigator.clipboard.writeText(text);
}

export function pluralize(count: number, singular: string, plural = `${singular}s`): string {
	return `${count} ${count === 1 ? singular : plural}`;
}

export function mapsUrl(lat: number, lon: number): string {
	return `https://www.google.com/maps/search/?api=1&query=${lat},${lon}`;
}

export function placeQuery(address: string, city: string, country: string): string {
	return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(
		`${address}, ${city}, ${country}`
	)}`;
}

export function percent(value: number | null | undefined): string {
	return `${Math.round((value ?? 0) * 10) / 10}%`;
}

export function rangeText(from: string, to: string): string {
	return `${formatDate(from)} – ${formatDate(to)}`;
}

export function pageWindow(page: number, totalPages: number): (number | 'gap')[] {
	if (totalPages <= 7) return Array.from({ length: totalPages }, (_, i) => i);
	const out: (number | 'gap')[] = [0];
	const start = Math.max(1, page - 1);
	const end = Math.min(totalPages - 2, page + 1);
	if (start > 1) out.push('gap');
	for (let i = start; i <= end; i++) out.push(i);
	if (end < totalPages - 2) out.push('gap');
	out.push(totalPages - 1);
	return out;
}
