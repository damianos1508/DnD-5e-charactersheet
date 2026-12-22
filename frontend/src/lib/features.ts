import type { Background, ClassDetails, Race, Subclass } from './api';

/** Race traits and background benefits the sheet shows elsewhere, as numbers or proficiencies. */
const NOT_FEATURES = new Set([
	'Ability Score Increase',
	'Age',
	'Alignment',
	'Size',
	'Speed',
	'Equipment',
	'Languages',
	'Skill Proficiencies',
	'Tool Proficiencies',
	'Suggested Characteristics'
]);

export interface GainedFeature {
	name: string;
	description: string;
	/** The class level at which it was gained; race traits and background benefits have none. */
	level?: number;
}

/**
 * The features a character has from one class, subclass, race or background, those of a class in the order it
 * gains them. The PDF has the same rules in PdfValues.java (ADR 22).
 */
export function gainedFeatures(
	details: ClassDetails | Subclass | Race | Background,
	level = 0
): GainedFeature[] {
	if ('features' in details) {
		return details.features
			.map(({ name, description, levels }) => ({ name, description, level: Math.min(...levels) }))
			.filter((feature) => feature.level <= level) // one without any level has Infinity here
			.sort((a, b) => a.level - b.level);
	}
	const traits = 'traits' in details ? details.traits : details.benefits;
	return traits.filter(({ name }) => !NOT_FEATURES.has(name));
}
