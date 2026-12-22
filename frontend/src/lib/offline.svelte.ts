// Copies of the player's characters with their values, to read the sheet without a connection (ADR 18).
import { online } from 'svelte/reactivity/window';
import type { Calculation, CharacterDocument, CharacterSummary, Me } from './api';

/** Set by every request: whether the last one found no server. */
export const connection = $state({ unreachable: false });

/** No network, or no server behind it: the pages are then read only. */
export function isOffline(): boolean {
	return connection.unreachable || online.current === false;
}

export interface Copy extends CharacterSummary {
	document: CharacterDocument;
	calculation: Calculation;
}

const CACHE = 'charsheet-offline';
const CHARACTER = '/offline/character/';
const CONTENT = '/offline/';
const ME = '/offline/me';

/** The Cache API exists on HTTPS and localhost only; elsewhere nothing is kept. */
async function store(): Promise<Cache | undefined> {
	return typeof caches === 'undefined' ? undefined : caches.open(CACHE);
}

async function read<T>(key: string): Promise<T | null> {
	const answer = await (await store())?.match(key);
	return answer ? ((await answer.json()) as T) : null;
}

async function write(key: string, value: unknown) {
	await (await store())?.put(key, Response.json(value));
}

export const copy = (id: string) => read<Copy>(CHARACTER + id);
export const keep = (kept: Copy) => write(CHARACTER + kept.id, kept);
/** Rules content a character uses, by kind and name: "spell/Shield". */
export const content = <T>(key: string) => read<T>(CONTENT + key);
export const keepContent = (key: string, kept: unknown) => write(CONTENT + key, kept);
export const lastMe = () => read<Me>(ME);
export const rememberMe = (me: Me) => write(ME, me);

/** Most recently changed first, as the server lists them. */
export async function copies(): Promise<Copy[]> {
	const keys = ((await (await store())?.keys()) ?? []).filter((key) => key.url.includes(CHARACTER));
	const kept = await Promise.all(keys.map((key) => read<Copy>(key.url)));
	return kept
		.filter((entry) => entry !== null)
		.sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
}

export async function forget(id: string) {
	await (await store())?.delete(CHARACTER + id);
}

/** When a player logs out, or someone else logs in: nothing of theirs stays in this browser. */
export async function forgetAll() {
	if (typeof caches !== 'undefined') {
		await caches.delete(CACHE);
	}
}
