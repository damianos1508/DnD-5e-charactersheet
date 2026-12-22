<!-- Key figures of a picked entry, and its SRD text to unfold, so the player chooses knowing what it does. -->
<script lang="ts">
	import {
		ABILITIES,
		getBackground,
		getClass,
		getItem,
		getRace,
		getSpell,
		type Ability,
		type Attribution
	} from './api';
	import { plainText, signed } from './format';

	let {
		type,
		name,
		onpick
	}: {
		type: 'RACE' | 'CLASS' | 'BACKGROUND' | 'ITEM' | 'SPELL';
		name: string | undefined;
		/** Called with the subrace or version the player picks. */
		onpick?: (name: string) => void;
	} = $props();

	interface Info {
		figures: string[];
		texts: { title: string; text: string }[];
		choices?: string[];
		notes?: string[];
	}

	/** Wikidot content is not openly licensed and may be playtest material, so the player is told. */
	function notes(attribution: Attribution): string[] {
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
						texts: race.traits.map((t) => ({ title: t.name, text: t.description })),
						choices: race.subraces,
						notes: notes(race.attribution)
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
						],
						notes: notes(details.attribution)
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
						],
						notes: notes(background.attribution)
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
			case 'SPELL': {
				const spell = await getSpell(name);
				return (
					spell && {
						// One per line, to find them quickly at the table.
						figures: [
							[
								`Casting time: ${spell.castingTime}`,
								`Range: ${spell.range}`,
								`Duration: ${spell.duration}`,
								`Components: ${spell.components}`
							].join('\n')
						],
						texts: [
							{ title: 'Effect', text: spell.description },
							...(spell.higherLevels
								? [{ title: 'At higher levels', text: spell.higherLevels }]
								: [])
						],
						notes: notes(spell.attribution)
					}
				);
			}
		}
	}
</script>

{#await info() then found}
	{#if found}
		<div class="info">
			{#if found.choices?.length && onpick}
				<p class="choices">
					<span>Choose one:</span>
					{#each found.choices as choice (choice)}
						<button type="button" onclick={() => onpick(choice)}>{choice}</button>
					{/each}
				</p>
			{/if}
			{#if found.figures.length}<p class="figures">{found.figures.join(' · ')}</p>{/if}
			{#each found.notes ?? [] as note (note)}<p class="muted">{note}</p>{/each}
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
	.figures {
		white-space: pre-line;
	}
	.choices {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: 0.5rem;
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
