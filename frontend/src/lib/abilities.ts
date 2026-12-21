/** Ability scores for a new character, by the three methods of the Player's Handbook. */

export const STANDARD_ARRAY = [15, 14, 13, 12, 10, 8];

export const POINT_BUY_BUDGET = 27;

const POINT_BUY_COST: Record<number, number> = {
	8: 0,
	9: 1,
	10: 2,
	11: 3,
	12: 4,
	13: 5,
	14: 7,
	15: 9
};

/** Points spent on these scores, or null if one is outside 8 to 15. */
export function pointBuyCost(scores: number[]): number | null {
	let total = 0;
	for (const score of scores) {
		const cost = POINT_BUY_COST[score];
		if (cost === undefined) {
			return null;
		}
		total += cost;
	}
	return total;
}

/** What is left of the pool after the used values; a value counts as often as the pool holds it. */
export function leftOver(pool: number[], used: number[]): number[] {
	const rest = [...pool];
	for (const value of used) {
		const at = rest.indexOf(value);
		if (at >= 0) {
			rest.splice(at, 1);
		}
	}
	return rest;
}
