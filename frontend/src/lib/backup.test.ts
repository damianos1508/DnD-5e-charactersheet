import { beforeEach, expect, test, vi } from 'vitest';
import {
	calculate,
	createCharacter,
	deleteCharacter,
	FullError,
	getCharacter,
	listCharacters,
	OfflineError,
	RefusedError
} from './api';
import { addCharacters, charactersAsText, FileError } from './backup';

vi.mock(import('./api'), async (original) => ({
	...(await original()),
	calculate: vi.fn(),
	createCharacter: vi.fn(),
	deleteCharacter: vi.fn(),
	getCharacter: vi.fn(),
	listCharacters: vi.fn()
}));

const summary = (id: string) => ({ id, name: '', updatedAt: '' });
const file = (...names: string[]) =>
	JSON.stringify(names.map((name) => ({ name, abilityScores: {} })));

beforeEach(() => vi.resetAllMocks());

test('a saved file brings the characters back, without one deleted in the meantime', async () => {
	vi.mocked(listCharacters).mockResolvedValue([summary('1'), summary('2')]);
	vi.mocked(getCharacter)
		.mockResolvedValueOnce({
			document: { name: "Mira O'Neill 🗡", abilityScores: {} },
			version: ''
		} as never)
		.mockResolvedValueOnce(null);
	vi.mocked(createCharacter).mockResolvedValue(summary('3'));

	expect(await addCharacters(await charactersAsText())).toBe(1);
	expect(createCharacter).toHaveBeenCalledExactlyOnceWith({
		name: "Mira O'Neill 🗡",
		abilityScores: {}
	});
});

test.each(['', 'no JSON', '{}', '[]', 'null', '[null]', '["Mira"]', '[{"name": "package"}]'])(
	'refuses %j as it holds no characters',
	async (text) => {
		await expect(addCharacters(text)).rejects.toThrow(FileError);
		expect(createCharacter).not.toHaveBeenCalled();
	}
);

test('stores nothing if the server refuses one of them', async () => {
	vi.mocked(calculate)
		.mockResolvedValueOnce({ sheet: null, problems: ['Add a class'] })
		.mockRejectedValueOnce(new RefusedError());

	await expect(addCharacters(file('Draft', 'Broken'))).rejects.toThrow(FileError);
	expect(createCharacter).not.toHaveBeenCalled();
});

test('no connection is not the fault of the file', async () => {
	vi.mocked(calculate).mockRejectedValue(new OfflineError());

	await expect(addCharacters(file('Mira'))).rejects.toThrow(OfflineError);
});

test('takes back what it added if the account gets full on the way', async () => {
	vi.mocked(createCharacter)
		.mockResolvedValueOnce(summary('1'))
		.mockResolvedValueOnce(summary('2'))
		.mockRejectedValueOnce(new FullError());

	await expect(addCharacters(file('A', 'B', 'C'))).rejects.toThrow(FullError);
	expect(vi.mocked(deleteCharacter).mock.calls.map(([id]) => id)).toEqual(['1', '2']);
});
