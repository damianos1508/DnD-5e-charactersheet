import type { ContentRef, Spell } from './api';

export const ORDINALS = ['1st', '2nd', '3rd', '4th', '5th', '6th', '7th', '8th', '9th'];
const HEADINGS = ['Cantrips', ...ORDINALS.map((ordinal) => `${ordinal} level`)];

/**
 * The spells under the heading of their level, as on the printed sheet, without empty levels. The details hold
 * null for a spell the rules content does not know, and nothing for one that has not loaded.
 */
export function byLevel(spells: ContentRef[], details: ReadonlyMap<string, Spell | null>) {
	const headingOf = ({ name }: ContentRef) => {
		const spell = details.get(name);
		return spell ? HEADINGS[spell.level] : spell === null ? 'Own spells' : 'Level not loaded';
	};
	return [...HEADINGS, 'Own spells', 'Level not loaded']
		.map((heading) => ({
			heading,
			spells: spells.filter((spell) => headingOf(spell) === heading)
		}))
		.filter((group) => group.spells.length > 0);
}
