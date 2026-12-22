import type { EquipmentProficiency } from './api';

const GROUP = /^(simple|martial)(?: and (simple|martial))? weapons$/;

/**
 * The armor and weapon proficiencies in the text of a class, such as "**Armor:** Light armor, shields". Weapons
 * outside the simple and martial groups, such as a bard's rapiers, come back as text for "other weapons".
 */
export function proficienciesFrom(text: string): {
	equipment: EquipmentProficiency[];
	otherWeapons: string;
} {
	const line = (label: string) =>
		text
			.split('\n')
			.map((row) => row.replaceAll('*', '').trim())
			.find((row) => row.toLowerCase().startsWith(`${label}:`))
			?.slice(label.length + 1)
			.replace(/\(.*?\)/g, '') // "shields (druids will not wear … metal)"
			.toLowerCase() ?? '';
	const armor = line('armor');
	const all = /\ball armor\b/.test(armor);
	const equipment: EquipmentProficiency[] = [];
	if (all || /\blight\b/.test(armor)) equipment.push('LIGHT_ARMOR');
	if (all || /\bmedium\b/.test(armor)) equipment.push('MEDIUM_ARMOR');
	if (all || /\bheavy\b/.test(armor)) equipment.push('HEAVY_ARMOR');
	if (/\bshields?\b/.test(armor)) equipment.push('SHIELDS');
	const other: string[] = [];
	for (const weapon of line('weapons')
		.split(',')
		.map((entry) => entry.trim())) {
		const group = GROUP.exec(weapon);
		if (group) {
			if (group.includes('simple')) equipment.push('SIMPLE_WEAPONS');
			if (group.includes('martial')) equipment.push('MARTIAL_WEAPONS');
		} else if (weapon && weapon !== 'none') {
			other.push(weapon);
		}
	}
	return { equipment, otherWeapons: other.join(', ') };
}
