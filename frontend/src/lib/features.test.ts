import { readFileSync } from 'node:fs';
import { afterEach, describe, expect, it, vi } from 'vitest';
import {
	featureSources,
	type Background,
	type CharacterDocument,
	type ClassDetails,
	type Race,
	type Subclass
} from './api';
import { gainedFeatures } from './features';

/** Also read by PdfValuesTest.java, so the sheet and the PDF keep listing the same features (ADR 22). */
const shared = JSON.parse(
	readFileSync('../backend/app/src/test/resources/features/multiclass.json', 'utf8')
) as {
	document: CharacterDocument;
	classes: ClassDetails[];
	subclasses: (Subclass & { className: string })[];
	races: Race[];
	backgrounds: Background[];
	features: string[];
	raceTraits: string[];
};

function answer(url: string): Response {
	const { pathname, searchParams } = new URL(url, 'http://app');
	const name = searchParams.get('name');
	const found = {
		'/api/content/classes': shared.classes.find((c) => c.characterClass.name === name),
		'/api/content/subclasses': shared.subclasses.find(
			(s) => s.name === name && s.className === searchParams.get('forClass')
		),
		'/api/content/races': shared.races.find((r) => r.name === name),
		'/api/content/backgrounds': shared.backgrounds.find((b) => b.name === name)
	}[pathname];
	return found ? Response.json(found) : new Response(null, { status: 404 });
}

/** One line per feature, as the PDF writes them; the race has a box of its own there, without its name. */
async function lines(character: CharacterDocument): Promise<string[]> {
	const lists = await Promise.all(
		featureSources(character).map(async ({ name, level, details }) => {
			const found = await details;
			return found === null
				? [`${name}: unknown`]
				: gainedFeatures(found, level).map((feature) =>
						'traits' in found
							? feature.name
							: `${name}${feature.level ? ` ${feature.level}` : ''}: ${feature.name}`
					);
		})
	);
	return lists.flat();
}

describe('the features of a character', () => {
	afterEach(() => {
		vi.unstubAllGlobals();
	});

	it('are the same as in the PDF, multiclass and subclass included', async () => {
		vi.stubGlobal('fetch', (url: string) => Promise.resolve(answer(url)));

		const found = await lines(shared.document);

		expect(found.filter((line) => !shared.raceTraits.includes(line))).toEqual(shared.features);
		expect(found.filter((line) => shared.raceTraits.includes(line))).toEqual(shared.raceTraits);
	});

	it('leave the known ones in view next to a homebrew class, subclass or race', async () => {
		vi.stubGlobal('fetch', (url: string) => Promise.resolve(answer(url)));
		const [lamplighter, tidecaller] = shared.document.classes;
		const own = (name: string) => ({ name, source: null });

		expect(
			await lines({
				...shared.document,
				race: own('My race'),
				background: null,
				classes: [
					{ ...lamplighter, characterClass: own('My class') },
					{ ...tidecaller, subclass: own('50% My/own') }
				]
			})
		).toEqual([
			'My class: unknown',
			'Wick Warden: unknown',
			'Tidecaller 1: Low Tide',
			'50% My/own: unknown',
			'My race: unknown'
		]);
		expect(
			featureSources({ ...shared.document, race: null, background: null, classes: [] })
		).toEqual([]);
	});

	it('are none while the level is empty', () => {
		const [lamplighter] = shared.classes;

		expect(gainedFeatures(lamplighter, undefined)).toEqual([]);
		// An emptied number field is null, whatever its type says.
		expect(gainedFeatures(lamplighter, null as unknown as number)).toEqual([]);
	});
});
