import { describe, expect, it } from 'vitest';
import { leftOver, pointBuyCost, STANDARD_ARRAY } from './abilities';

describe('pointBuyCost', () => {
	it.each([
		[[8, 8, 8, 8, 8, 8], 0],
		[[15, 15, 15, 8, 8, 8], 27],
		[[14, 13, 12, 10, 9, 8], 7 + 5 + 4 + 2 + 1],
		[[15, 15, 15, 15, 8, 8], 36]
	])('costs %j %i points', (scores, points) => {
		expect(pointBuyCost(scores)).toBe(points);
	});

	it.each([[[16, 8]], [[7, 8]], [[Number.NaN]]])('refuses %j', (scores) => {
		expect(pointBuyCost(scores)).toBeNull();
	});
});

describe('leftOver', () => {
	it('takes each used value once', () => {
		expect(leftOver(STANDARD_ARRAY, [15, 8])).toEqual([14, 13, 12, 10]);
		expect(leftOver([12, 12, 10], [12])).toEqual([12, 10]);
	});

	it('ignores values the pool does not hold', () => {
		expect(leftOver([12, 10], [18, 12, 12])).toEqual([10]);
	});
});
