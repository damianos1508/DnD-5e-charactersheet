import { describe, expect, it } from 'vitest';
import type { Value } from './api';
import { explain, parseNumbers, plainText, signed, sourceNotes, toggle } from './format';

const value = (total: number, ...parts: [string, number][]): Value => ({
	total,
	parts: parts.map(([label, v]) => ({ label, value: v })),
	advantage: false,
	disadvantage: false
});

describe('signed', () => {
	it('writes bonuses with their sign', () => {
		expect([signed(2), signed(0), signed(-1)]).toEqual(['+2', '+0', '−1']);
	});
});

describe('explain', () => {
	it('adds up the parts', () => {
		expect(explain(value(15, ['Chain Shirt', 13], ['Dexterity', 2]))).toBe(
			'15 = Chain Shirt 13 + Dexterity 2'
		);
	});

	it('writes negative parts as subtraction', () => {
		expect(explain(value(-2, ['Strength', -2]))).toBe('−2 = Strength −2');
		expect(explain(value(9, ['Base', 10], ['Strength', -1]))).toBe('9 = Base 10 − Strength 1');
	});

	it('names advantage and disadvantage, and that both cancel out', () => {
		const stealth = value(3, ['Dexterity', 3]);
		expect(explain({ ...stealth, disadvantage: true })).toBe('3 = Dexterity 3, with disadvantage');
		expect(explain({ ...stealth, advantage: true })).toBe('3 = Dexterity 3, with advantage');
		expect(explain({ ...stealth, advantage: true, disadvantage: true })).toBe(
			'3 = Dexterity 3. Advantage and disadvantage cancel out.'
		);
	});
});

describe('parseNumbers', () => {
	it('reads whole numbers separated by commas or spaces', () => {
		expect(parseNumbers(' 5, 3 7;2 ')).toEqual([5, 3, 7, 2]);
	});

	it('drops what is not a whole number', () => {
		expect(parseNumbers('4, x, 2.5, ')).toEqual([4]);
		expect(parseNumbers('')).toEqual([]);
	});
});

describe('toggle', () => {
	it('adds a missing item and removes a present one', () => {
		const list = ['WISDOM'];
		toggle(list, 'CHARISMA');
		expect(list).toEqual(['WISDOM', 'CHARISMA']);
		toggle(list, 'WISDOM');
		expect(list).toEqual(['CHARISMA']);
	});
});

describe('plainText', () => {
	it('drops Markdown emphasis and keeps list lines', () => {
		expect(plainText('**Armor:** Light armor\r\n* (*a*) a rapier')).toBe(
			'Armor: Light armor\r\n• (a) a rapier'
		);
	});

	it('drops the marks of headings', () => {
		expect(plainText('Choose one.\n\n###Archery\nBonus #2\n### Defense')).toBe(
			'Choose one.\n\nArchery\nBonus #2\nDefense'
		);
	});

	it('writes tables as lines', () => {
		expect(
			plainText('Roll:\n\n| # | Behavior |\r\n|---|---|\r\n| 1 | Sleeps |\n| 2-6 | | \nEnd')
		).toBe('Roll:\n\n# · Behavior\r\n1 · Sleeps\n2-6 · \nEnd');
	});
});

describe('sourceNotes', () => {
	const from = (source: string, licenseNote: string) => sourceNotes({ source, licenseNote });

	it('names the book of Wikidot content and warns of playtest material', () => {
		expect(from('open5e', 'SRD 5.1, CC-BY-4.0')).toEqual([]);
		expect(from('wikidot', 'My Book, via a wiki')).toEqual(['From My Book, via a wiki.']);
		expect(from('wikidot', 'via a wiki')).toEqual(['Taken via a wiki.']);
		expect(from('wikidot', 'Unearthed Arcana 12, via a wiki')).toHaveLength(2);
	});
});
