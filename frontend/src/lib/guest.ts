// The characters of a guest, kept in this browser only (ADR 16).
import type { CharacterSummary } from './api';

const KEY = 'charsheet.guest-characters';
/** The server's limit (ADR 16), so that every guest character can move into an account. */
const MAX_BYTES = 64 * 1024;

interface Stored {
	name: string;
	updatedAt: string;
	json: string;
}

function read(): Record<string, Stored> {
	return JSON.parse(localStorage.getItem(KEY) ?? '{}') as Record<string, Stored>;
}

function write(characters: Record<string, Stored>) {
	localStorage.setItem(KEY, JSON.stringify(characters));
}

/** Most recently changed first, as the server lists them. */
export function list(): CharacterSummary[] {
	return Object.entries(read())
		.map(([id, { name, updatedAt }]) => ({ id, name, updatedAt }))
		.sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
}

/** The document as JSON, or null if there is no such character. */
export function get(id: string): string | null {
	return read()[id]?.json ?? null;
}

export function save(id: string, json: string): CharacterSummary {
	if (new TextEncoder().encode(json).length > MAX_BYTES) {
		throw new Error('The character is larger than the server takes.');
	}
	const name = (JSON.parse(json) as { name?: string }).name ?? '';
	const updatedAt = new Date().toISOString();
	write({ ...read(), [id]: { name, updatedAt, json } });
	return { id, name, updatedAt };
}

export function remove(id: string) {
	const characters = read();
	delete characters[id];
	write(characters);
}
