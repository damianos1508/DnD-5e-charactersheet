<!-- Key figures of a picked entry, and its SRD text to unfold, so the player chooses knowing what it does. -->
<script lang="ts">
	import { ABILITIES, getBackground, getClass, getItem, getRace, type Ability } from './api';
	import { plainText, signed } from './format';

	let { type, name }: { type: 'RACE' | 'CLASS' | 'BACKGROUND' | 'ITEM'; name: string | undefined } =
		$props();

	interface Info {
		figures: string[];
		texts: { title: string; text: string }[];
	}

	const abilityName = (ability: Ability) =>
		ABILITIES.find((a) => a.key === ability)?.label ?? ability;

	async function info(): Promise<Info | null> {
		if (!name) {
			return null;
		}
		switch (type) {
			case 'RACE': {
				const race = await getRace(name);
				return (
					race && {
						figures: [
							`Speed ${race.speed} ft`,
							...Object.entries(race.abilityIncreases).map(
								([ability, bonus]) => `${abilityName(ability as Ability)} ${signed(bonus)}`
							)
						],
						texts: race.traits.map((t) => ({ title: t.name, text: t.description }))
					}
				);
			}
			case 'CLASS': {
				const details = await getClass(name);
				const casting = details?.characterClass.spellcastingAbility;
				return (
					details && {
						figures: [
							`Hit die d${details.characterClass.hitDie}`,
							`Saving throws ${details.savingThrows.map(abilityName).join(', ')}`,
							...(casting ? [`Spellcasting ${abilityName(casting)}`] : [])
						],
						texts: [
							...(details.proficiencies
								? [{ title: 'Proficiencies', text: details.proficiencies }]
								: []),
							...details.features
								.filter((f) => f.levels.includes(1))
								.map((f) => ({ title: `${f.name} (level 1)`, text: f.description }))
						]
					}
				);
			}
			case 'BACKGROUND': {
				const background = await getBackground(name);
				return (
					background && {
						figures: [],
						texts: [
							{ title: 'Description', text: background.description },
							...background.benefits.map((b) => ({ title: b.name, text: b.description }))
						]
					}
				);
			}
			case 'ITEM': {
				const item = await getItem(name);
				return (
					item && {
						figures: [
							...(item.weight === null ? [] : [`${item.weight} lb`]),
							...(item.cost === null ? [] : [`${item.cost} gp`]),
							...(item.armor
								? [`AC ${item.armor.baseArmorClass}, ${item.armor.category.toLowerCase()} armor`]
								: []),
							...(item.armor?.stealthDisadvantage ? ['Stealth disadvantage'] : []),
							...(item.weapon
								? [
										`${item.weapon.damageDice} ${item.weapon.damageType.toLowerCase()}`,
										...item.weapon.properties
									]
								: [])
						],
						texts: item.description ? [{ title: 'Description', text: item.description }] : []
					}
				);
			}
		}
	}
</script>

{#await info() then found}
	{#if found}
		<div class="info">
			{#if found.figures.length}<p>{found.figures.join(' · ')}</p>{/if}
			{#each found.texts as entry, i (i)}
				<details>
					<summary>{entry.title}</summary>
					<p class="text">{plainText(entry.text)}</p>
				</details>
			{/each}
		</div>
	{:else if name}
		<p class="muted">Not in the SRD. It stays on the sheet as your own entry.</p>
	{/if}
{:catch}
	<p class="muted">Details are not available right now.</p>
{/await}

<style>
	.info {
		margin: 0.5rem 0;
	}
	p {
		margin: 0.25rem 0;
	}
	summary {
		cursor: pointer;
		padding: 0.2rem 0;
		color: var(--muted);
	}
	.text {
		white-space: pre-line;
		margin: 0 0 0.5rem 1rem;
		max-width: 60ch;
	}
</style>
