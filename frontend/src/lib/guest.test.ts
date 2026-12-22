import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Me } from './api';

/** The browser's storage, kept across page loads within a test. */
let items: Map<string, string>;
/** The bodies the server got for new characters. */
let created: string[];
/** The status the server answers to a new character of that name instead of creating it. */
let refusals: Record<string, number>;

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
				const { name } = JSON.parse(init.body as string) as { name: string };
				if (refusals[name]) {
					return Promise.resolve(new Response(null, { status: refusals[name] }));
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
const ALICE = { loginEnabled: true, id: 'discord:1', name: 'Alice' };

describe('guest mode', () => {
	beforeEach(() => {
		items = new Map();
		created = [];
		refusals = {};
	});
	afterEach(() => {
		vi.unstubAllGlobals();
	});

	it('keeps the characters of a guest in the browser', async () => {
		const api = await load(GUEST);

		const { id } = await api.createCharacter({ name: 'Thorn' });
		const thorn = await api.getCharacter(id);
		expect(thorn?.document).toMatchObject({ name: 'Thorn', classes: [], coins: { gold: 0 } });
		const second = JSON.stringify({ ...thorn?.document, name: 'Thorn the Second' });
		await api.saveCharacter(id, second, thorn?.version ?? '', 'tab');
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

		const loggedIn = await load(ALICE);
		await loggedIn.me();

		expect(created.map((body) => (JSON.parse(body) as { name: string }).name).sort()).toEqual([
			'Briar',
			'Thorn'
		]);
		expect(JSON.parse(items.get('charsheet.guest-characters') ?? '')).toEqual({});
	});

	it('hands each of them over once when several tabs open after the login', async () => {
		await (await load(GUEST)).createCharacter({ name: 'Thorn' });
		let last = Promise.resolve();
		const request = (_name: string, work: () => Promise<void>) => (last = last.then(work));
		vi.stubGlobal('navigator', { locks: { request } });

		const tabs = [await load(ALICE), await load(ALICE)];
		await Promise.all(tabs.map((tab) => tab.me()));

		expect(created).toHaveLength(1);
	});

	it('does not overwrite what another tab saved, nor bring back what it deleted', async () => {
		const api = await load(GUEST);
		const { id } = await api.createCharacter({ name: 'Thorn' });
		const first = (await api.getCharacter(id))?.version ?? '';
		await new Promise((resolve) => setTimeout(resolve, 5)); // the versions are times

		const second = await api.saveCharacter(id, '{"name":"One"}', first, 'one');
		await expect(api.saveCharacter(id, '{"name":"Two"}', first, 'two')).rejects.toThrow(
			api.ChangedElsewhereError
		);
		expect((await api.getCharacter(id))?.document.name).toBe('One');
		await api.deleteCharacter(id);

		await expect(api.saveCharacter(id, '{}', second, 'one')).rejects.toThrow();
		expect(await api.listCharacters()).toEqual([]);
	});

	it('keeps a guest character within the size the server takes', async () => {
		const api = await load(GUEST);
		const { id, updatedAt } = await api.createCharacter({ name: 'Thorn' });
		const huge = JSON.stringify({ name: 'Thorn', backstory: 'x'.repeat(70_000) });

		await expect(api.saveCharacter(id, huge, updatedAt, 'tab')).rejects.toThrow('larger');
		const loggedIn = await load(ALICE);
		await loggedIn.me(); // so the takeover cannot get stuck on a character the server refuses

		expect(created).toHaveLength(1);
	});

	it('leaves a character the server refuses in the browser, and still moves the others', async () => {
		const asGuest = await load(GUEST);
		for (const name of ['Thorn', 'Broken', 'OneTooMany', 'Briar']) {
			await asGuest.createCharacter({ name });
		}
		refusals = { Broken: 400, OneTooMany: 409 };

		await (await load(ALICE)).me();

		expect(created).toHaveLength(2);
		const left = await (await load(GUEST)).listCharacters();
		expect(left.map(({ name }) => name).sort()).toEqual(['Broken', 'OneTooMany']);
	});

	it('tells why a character was not created', async () => {
		refusals = {
			NoSession: 401,
			Full: 409,
			BadNumber: 400,
			TooLarge: 413,
			NoServer: 503,
			Crash: 500
		};
		const api = await load(ALICE);
		const failure = (name: string) =>
			api.createCharacter({ name }).catch((error: unknown) => error);

		expect(await failure('NoSession')).toBeInstanceOf(api.LoggedOutError);
		expect(await failure('Full')).toBeInstanceOf(api.FullError);
		expect(await failure('BadNumber')).toBeInstanceOf(api.RefusedError);
		expect(await failure('BadNumber')).not.toBeInstanceOf(api.FullError);
		expect(await failure('TooLarge')).toBeInstanceOf(api.RefusedError);
		expect(await failure('NoServer')).toBeInstanceOf(api.OfflineError);
		const crash = await failure('Crash');
		expect(crash).toBeInstanceOf(Error);
		expect(crash).not.toBeInstanceOf(api.RefusedError);
	});

	it('stores on the server where there is no login', async () => {
		const api = await load({ loginEnabled: false, id: 'local', name: null });

		expect(await api.createCharacter({ name: 'Thorn' })).toEqual({ id: 'server-1' });
		expect(items.size).toBe(0);
	});
});
