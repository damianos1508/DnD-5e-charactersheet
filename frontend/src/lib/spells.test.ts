import { describe, expect, it } from 'vitest';
import type { Spell } from './api';
import { byLevel } from './spells';

const ref = (name: string) => ({ name, source: null });
const known = (levels: Record<string, number | null>) =>
	new Map(
		Object.entries(levels).map(([name, level]) => [
			name,
			level === null ? null : ({ name, level } as Spell)
		])
	);

describe('byLevel', () => {
	it('puts cantrips first and leaves out empty levels', () => {
		const spells = [ref('Wish'), ref('Shield'), ref('Light'), ref('Bless')];

		expect(byLevel(spells, known({ Wish: 9, Shield: 1, Light: 0, Bless: 1 }))).toEqual([
			{ heading: 'Cantrips', spells: [ref('Light')] },
			{ heading: '1st level', spells: [ref('Shield'), ref('Bless')] }, // in the player's order
			{ heading: '9th level', spells: [ref('Wish')] }
		]);
	});

	it('keeps every spell in view, also those without a level', () => {
		const spells = [ref('Homebrew'), ref('Loading'), ref('Light')];

		expect(byLevel(spells, known({ Homebrew: null, Light: 0 }))).toEqual([
			{ heading: 'Cantrips', spells: [ref('Light')] },
			{ heading: 'Own spells', spells: [ref('Homebrew')] },
			{ heading: 'Level not loaded', spells: [ref('Loading')] }
		]);
		expect(byLevel([], new Map())).toEqual([]);
	});
});
