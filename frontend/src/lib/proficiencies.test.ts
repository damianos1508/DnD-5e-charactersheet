import { describe, expect, it } from 'vitest';
import { proficienciesFrom } from './proficiencies';

describe('proficienciesFrom', () => {
	it('reads the boxes from the markdown of Open5e', () => {
		expect(
			proficienciesFrom(
				'**Armor:** Light armor\r\n**Weapons:** Simple weapons\r\n**Tools:** None\r\n**Saving Throws:** Wisdom'
			)
		).toEqual({ equipment: ['LIGHT_ARMOR', 'SIMPLE_WEAPONS'], otherWeapons: '' });
	});

	it('takes all armor as light, medium and heavy', () => {
		expect(
			proficienciesFrom(
				'**Armor:** All armor, shields\n**Weapons:** Simple weapons, martial weapons'
			).equipment
		).toEqual([
			'LIGHT_ARMOR',
			'MEDIUM_ARMOR',
			'HEAVY_ARMOR',
			'SHIELDS',
			'SIMPLE_WEAPONS',
			'MARTIAL_WEAPONS'
		]);
	});

	it('keeps single weapons as other weapons', () => {
		expect(
			proficienciesFrom(
				'**Weapons:** Simple weapons, hand crossbows, longswords, rapiers, shortswords\n**Tools:** Three'
			)
		).toEqual({
			equipment: ['SIMPLE_WEAPONS'],
			otherWeapons: 'hand crossbows, longswords, rapiers, shortswords'
		});
	});

	it('ignores remarks in brackets, a trailing space and lines of other labels', () => {
		expect(
			proficienciesFrom(
				'**Armor:** Light armor, medium armor, shields (druids will not wear armor or use shields made of metal)\n' +
					'**Weapons:** Clubs, daggers, spears \n**Tools:** Herbalism kit, light hammer'
			)
		).toEqual({
			equipment: ['LIGHT_ARMOR', 'MEDIUM_ARMOR', 'SHIELDS'],
			otherWeapons: 'clubs, daggers, spears'
		});
	});

	it('reads the plain text of Wikidot and joined groups', () => {
		expect(
			proficienciesFrom('Armor: Light and medium armor\nWeapons: Simple and martial weapons')
				.equipment
		).toEqual(['LIGHT_ARMOR', 'MEDIUM_ARMOR', 'SIMPLE_WEAPONS', 'MARTIAL_WEAPONS']);
	});

	it('finds nothing in none, in an empty text and in a homebrew class', () => {
		const nothing = { equipment: [], otherWeapons: '' };
		expect(proficienciesFrom('**Armor:** None\n**Weapons:** None')).toEqual(nothing);
		expect(proficienciesFrom('')).toEqual(nothing);
		expect(proficienciesFrom('Wears what it likes.')).toEqual(nothing);
	});
});
