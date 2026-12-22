import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { CharacterSummary, Me } from './api';

/** The browser's Cache Storage, kept across page loads within a test. */
let cached: Map<string, string>;
/** What the fake server has; null while it cannot be reached. */
let server: { me: Me; characters: CharacterSummary[] } | null;
let requests: string[];

const THORN = { id: 'thorn', name: 'Thorn', updatedAt: '2026-12-21T10:00:00Z' };
const BRIAR = { id: 'briar', name: 'Briar', updatedAt: '2026-12-21T11:00:00Z' };
const ALICE = { loginEnabled: true, id: 'discord:1', name: 'Alice' };
/** Someone else: Discord's display names are not unique. */
const OTHER_ALICE = { ...ALICE, id: 'discord:2' };

const SLASHED = { name: 'Blindness/Deafness', level: 2 };
const FIEND = { name: 'The Fiend', features: [] };

function answer(url: string, init?: RequestInit): Response {
	if (server === null) {
		throw new TypeError('Failed to fetch');
	}
	const found = server.characters.find(({ id }) => url === `/api/characters/${id}`);
	if (url === '/api/me') {
		return Response.json(server.me);
	}
	if (url === '/logout') {
		return new Response(null, { status: 200 });
	}
	if (url === '/api/characters') {
		return Response.json(server.characters);
	}
	if (found) {
		return Response.json({
			name: found.name,
			spells: [{ name: SLASHED.name }, { name: 'Own' }],
			classes: [{ characterClass: { name: 'Warlock' }, subclass: { name: FIEND.name }, level: 1 }],
			race: { name: 'Own race' },
			background: null
		});
	}
	if (url === '/api/content/spells?name=Blindness%2FDeafness') {
		return Response.json(SLASHED);
	}
	if (url === '/api/content/subclasses?forClass=Warlock&name=The+Fiend') {
		return Response.json(FIEND);
	}
	if (
		url === '/api/sheet' &&
		(JSON.parse(init?.body as string) as { name: string }).name === 'Broken'
	) {
		return new Response(null, { status: 500 });
	}
	if (url === '/api/sheet') {
		return Response.json({
			proficiencyBonus: (JSON.parse(init?.body as string) as { name: string }).name
		});
	}
	return new Response(null, { status: 404 });
}

/** A fresh page load. */
async function load() {
	vi.resetModules();
	vi.stubGlobal('document', { cookie: 'XSRF-TOKEN=token' });
	vi.stubGlobal('localStorage', { getItem: () => null, setItem: () => undefined }); // no guest characters
	vi.stubGlobal(
		'fetch',
		vi.fn((url: string, init?: RequestInit) => {
			requests.push(url);
			return Promise.resolve().then(() => answer(url, init));
		})
	);
	vi.stubGlobal('caches', {
		open: () =>
			Promise.resolve({
				match: (key: string) => {
					const path = new URL(key, 'http://app').pathname;
					return Promise.resolve(cached.has(path) ? new Response(cached.get(path)) : undefined);
				},
				put: async (key: string, response: Response) => {
					cached.set(key, await response.text());
				},
				delete: (key: string) => Promise.resolve(cached.delete(key)),
				keys: () => Promise.resolve([...cached.keys()].map((key) => ({ url: `http://app${key}` })))
			}),
		delete: () => Promise.resolve(cached.clear())
	});
	return { api: await import('./api'), offline: await import('./offline.svelte') };
}

/** Lists the characters and waits until the copies are made in the background. */
async function list(api: typeof import('./api')) {
	const characters = await api.listCharacters();
	await new Promise((resolve) => setTimeout(resolve, 20)); // the fake server answers at once
	return characters;
}

describe('offline copies', () => {
	beforeEach(() => {
		cached = new Map();
		server = { me: ALICE, characters: [THORN, BRIAR] };
		requests = [];
	});
	afterEach(() => {
		vi.unstubAllGlobals();
	});

	it('keep every listed character with its values to read it without a connection', async () => {
		await list((await load()).api);

		server = null;
		const { api, offline } = await load();

		expect(await api.listCharacters()).toMatchObject([BRIAR, THORN]);
		// A copy kept before a field existed gets it empty, so the sheet does not fail on it.
		expect(await api.getCharacter('thorn')).toMatchObject({
			document: { name: 'Thorn', equipmentProficiencies: [], languages: [] },
			version: THORN.updatedAt
		});
		expect((await offline.copy('thorn'))?.calculation.sheet).toEqual({ proficiencyBonus: 'Thorn' });
		expect(await api.pdfAvailable()).toBe(false);
		expect(offline.isOffline()).toBe(true);
	});

	it('fetch again only what changed, and drop what is gone', async () => {
		await list((await load()).api);
		server = { me: ALICE, characters: [{ ...THORN, updatedAt: '2026-12-21T12:00:00Z' }] };
		requests = [];

		const { api, offline } = await load();
		await list(api);

		expect(requests).toEqual([
			'/api/me',
			'/api/characters',
			'/api/characters/thorn',
			'/api/sheet',
			'/api/content/spells?name=Blindness%2FDeafness',
			'/api/content/spells?name=Own',
			'/api/content/classes?name=Warlock',
			'/api/content/subclasses?forClass=Warlock&name=The+Fiend',
			'/api/content/races?name=Own+race'
		]);
		expect((await offline.copies()).map(({ id }) => id)).toEqual(['thorn']);
	});

	it('skip a character the server cannot calculate, and forget a deleted one', async () => {
		const broken = { id: 'broken', name: 'Broken', updatedAt: '2026-12-21T12:00:00Z' };
		server = { me: ALICE, characters: [broken, THORN, BRIAR] };
		const { api, offline } = await load();
		await list(api);
		expect((await offline.copies()).map(({ id }) => id)).toEqual(['briar', 'thorn']);

		await api.deleteCharacter('thorn');
		expect((await offline.copies()).map(({ id }) => id)).toEqual(['briar']);
	});

	it('bring the spells and features of the characters, to read them offline', async () => {
		await list((await load()).api);
		server = null;

		const { api } = await load();
		expect(await api.getSpell(SLASHED.name)).toEqual(SLASHED);
		await expect(api.getSpell('Own')).rejects.toBeInstanceOf(api.OfflineError);
		expect(await api.getSubclass('Warlock', FIEND.name)).toEqual(FIEND);
		await expect(api.getSubclass('Bard', FIEND.name)).rejects.toBeInstanceOf(api.OfflineError);

		server = { me: ALICE, characters: [] };
		expect(await api.getSpell('Own')).toBeNull(); // back online it asks again
		const asked = requests.length;
		await api.getSpell('Own');
		expect(requests).toHaveLength(asked); // and then only once per page load
	});

	it('are forgotten when someone else logs in, or the player logs out', async () => {
		await list((await load()).api);
		server = { me: OTHER_ALICE, characters: [] };

		const { api, offline } = await load();
		await api.me();
		expect(await offline.copies()).toEqual([]);

		await list((await load()).api); // the other Alice's own characters: none
		server = { me: ALICE, characters: [THORN] };
		const again = await load();
		await list(again.api);
		await again.api.logout();
		expect(cached.size).toBe(0);
	});
});
