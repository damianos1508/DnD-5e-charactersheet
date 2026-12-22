import type { Attribution, Value } from './api';

const MINUS = '−';

/** "2", "−1": with a real minus sign, which reads better than a hyphen. */
function plain(n: number): string {
	return n < 0 ? `${MINUS}${-n}` : String(n);
}

/** "+2", "−1", "+0": how bonuses are written on a character sheet. */
export function signed(n: number): string {
	return n < 0 ? `${MINUS}${-n}` : `+${n}`;
}

/** "15 = Chain Shirt 13 + Dexterity 2", for the explanation bar. */
export function explain(value: Value): string {
	const parts = value.parts.map((part, i) => {
		if (i === 0) {
			return `${part.label} ${plain(part.value)}`;
		}
		return `${part.value < 0 ? MINUS : '+'} ${part.label} ${Math.abs(part.value)}`;
	});
	const text = `${plain(value.total)} = ${parts.join(' ')}`;
	if (value.advantage && value.disadvantage) {
		return `${text}. Advantage and disadvantage cancel out.`;
	}
	if (value.advantage) {
		return `${text}, with advantage`;
	}
	return value.disadvantage ? `${text}, with disadvantage` : text;
}

/**
 * SRD text without its Markdown marks: "* " starts a list line, other asterisks only emphasise, "### " starts a
 * heading. A table row "| 1 | Sleeps |" becomes "1 · Sleeps".
 */
export function plainText(text: string): string {
	return text
		.replace(/^#+ */gm, '')
		.replace(/^\|[-:| ]+\|\r?\n/gm, '') // the line under the head of a table
		.replace(/^\| *(.*?) *\| *(?=\r?$)/gm, (_, row: string) => row.replace(/ *\| */g, ' · '))
		.replace(/^\* /gm, '• ')
		.replaceAll('*', '');
}

/** Wikidot content is not openly licensed and may be playtest material, so the player is told. */
export function sourceNotes(attribution: Attribution): string[] {
	if (attribution.source !== 'wikidot') {
		return [];
	}
	return [
		// A page without a book line has a note that starts with "via".
		`${attribution.licenseNote.startsWith('via') ? 'Taken' : 'From'} ${attribution.licenseNote}.`,
		...(attribution.licenseNote.startsWith('Unearthed Arcana')
			? [
					'Unearthed Arcana is playtest material that never became final. Ask your DM before you use it.'
				]
			: [])
	];
}

/** "5, 3 7" → [5, 3, 7]; anything that is not a whole number is dropped. */
export function parseNumbers(text: string): number[] {
	return text
		.split(/[\s,;]+/)
		.filter((word) => word !== '')
		.map(Number)
		.filter(Number.isInteger);
}

/** Adds the item if missing, removes it otherwise. For checkboxes backed by a list. */
export function toggle<T>(list: T[], item: T): void {
	const index = list.indexOf(item);
	if (index < 0) {
		list.push(item);
	} else {
		list.splice(index, 1);
	}
}

/** Hit points never drop below 0, and current ones never rise above the maximum (unknown in a draft). */
export function clamped(input: HTMLInputElement, maximum = Infinity): number {
	const typed = Number.isNaN(input.valueAsNumber) ? 0 : input.valueAsNumber;
	const value = Math.min(Math.max(typed, 0), maximum);
	input.value = String(value); // also when the stored value stays the same, so the field shows it
	return value;
}
