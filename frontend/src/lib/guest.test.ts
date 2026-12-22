import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Me } from './api';

/** The browser's storage, kept across page loads within a test. */
let items: Map<string, string>;
/** The bodies the server got for new characters. */
let created: string[];

/** A fresh page load with the server answering /api/me as given. */
async function load(me: Me) {
	vi.resetModules();
	vi.stubGlobal('localStorage', {
		getItem: (key: string) => items.get(key) ?? null,
		setItem: (key: string, value: string) => items.set(key, value)
	});
	vi.stubGlobal('document', { cookie: 'XSRF-TOKEN=token' });
	vi.stubGlobal(
		'fetch',
		vi.fn((url: string, init?: RequestInit) => {
			if (url === '/api/me') {
				return Promise.resolve(Response.json(me));
			}
			if (url === '/api/characters' && init?.method === 'POST') {
				if ((init.body as string).length > 64 * 1024) {
					return Promise.resolve(new Response(null, { status: 413 }));
				}
				created.push(init.body as string);
				return Promise.resolve(Response.json({ id: `server-${created.length}` }, { status: 201 }));
			}
			return Promise.resolve(new Response(null, { status: 404 }));
		})
	);
	return import('./api');
}

const GUEST = { loginEnabled: true, id: null, name: null };

describe('guest mode', () => {
	beforeEach(() => {
		items = new Map();
		created = [];
	});
	afterEach(() => {
		vi.unstubAllGlobals();
	});

	it('keeps the characters of a guest in the browser', async () => {
		const api = await load(GUEST);

		const { id } = await api.createCharacter({ name: 'Thorn' });
		const thorn = await api.getCharacter(id);
		expect(thorn).toMatchObject({ name: 'Thorn', classes: [], coins: { gold: 0 } });
		await api.saveCharacter(id, JSON.stringify({ ...thorn, name: 'Thorn the Second' }));
		expect(await api.listCharacters()).toMatchObject([{ id, name: 'Thorn the Second' }]);
		expect(await api.pdfAvailable()).toBe(false);
		await api.deleteCharacter(id);

		expect(await api.listCharacters()).toEqual([]);
		expect(await api.getCharacter(id)).toBeNull();
		// The characters never go to the server, only to have their values calculated for reading offline.
		const urls = vi.mocked(fetch).mock.calls.map(([url]) => url);
		expect(urls.every((url) => url === '/api/me' || url === '/api/sheet')).toBe(true);
	});

	it('hands them to the account when the guest logs in', async () => {
		const asGuest = await load(GUEST);
		await asGuest.createCharacter({ name: 'Thorn' });
		await asGuest.createCharacter({ name: 'Briar' });

		const loggedIn = await load({ loginEnabled: true, id: 'discord:1', name: 'Alice' });
		await loggedIn.me();

		expect(created.map((body) => (JSON.parse(body) as { name: string }).name).sort()).toEqual([
			'Briar',
			'Thorn'
		]);
		expect(JSON.parse(items.get('charsheet.guest-characters') ?? '')).toEqual({});
	});

	it('keeps a guest character within the size the server takes', async () => {
		const api = await load(GUEST);
		const { id } = await api.createCharacter({ name: 'Thorn' });

		await expect(
			api.saveCharacter(id, JSON.stringify({ name: 'Thorn', backstory: 'x'.repeat(70_000) }))
		).rejects.toThrow();
		const loggedIn = await load({ loginEnabled: true, id: 'discord:1', name: 'Alice' });
		await loggedIn.me(); // so the takeover cannot get stuck on a character the server refuses

		expect(created).toHaveLength(1);
	});

	it('stores on the server where there is no login', async () => {
		const api = await load({ loginEnabled: false, id: 'local', name: null });

		expect(await api.createCharacter({ name: 'Thorn' })).toEqual({ id: 'server-1' });
		expect(items.size).toBe(0);
	});
});
