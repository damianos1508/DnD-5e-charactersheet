import {
	calculate,
	createCharacter,
	deleteCharacter,
	getCharacter,
	listCharacters,
	RefusedError,
	type CharacterDocument
} from './api';

/** The chosen file holds something else than characters of this app. */
export class FileError extends Error {}

/** All characters of the player as the text of one file. */
export async function charactersAsText(): Promise<string> {
	const documents = [];
	for (const { id } of await listCharacters()) {
		documents.push((await getCharacter(id))?.document);
	}
	return JSON.stringify(
		documents.filter((document) => document !== undefined), // deleted in another tab since
		null,
		'\t'
	);
}

/** Adds the characters of such a file to the ones that are there: all of them, or none if one fails. */
export async function addCharacters(text: string): Promise<number> {
	const documents = parse(text);
	for (const document of documents) {
		try {
			await calculate(JSON.stringify(document)); // refuses entries that make no character
		} catch (error) {
			throw error instanceof RefusedError ? new FileError() : error;
		}
	}
	const added: string[] = [];
	try {
		for (const document of documents) {
			added.push((await createCharacter(document)).id);
		}
	} catch (error) {
		await Promise.allSettled(added.map(deleteCharacter)); // or the next try would add them twice
		throw error;
	}
	return added.length;
}

function parse(text: string): Partial<CharacterDocument>[] {
	let content: unknown;
	try {
		content = JSON.parse(text);
	} catch {
		throw new FileError();
	}
	const isCharacter = (entry: unknown) =>
		typeof entry === 'object' && entry !== null && 'abilityScores' in entry;
	if (!Array.isArray(content) || content.length === 0 || !content.every(isCharacter)) {
		throw new FileError();
	}
	return content as Partial<CharacterDocument>[];
}
