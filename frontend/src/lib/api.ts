// Mirrors the Spring Boot API (backend/app, package dev.charsheet.character).
import * as guest from './guest';
import * as offline from './offline.svelte';

export type Ability =
	'STRENGTH' | 'DEXTERITY' | 'CONSTITUTION' | 'INTELLIGENCE' | 'WISDOM' | 'CHARISMA';
export type Operation =
	'ADD' | 'SET' | 'MINIMUM' | 'PROFICIENCY' | 'EXPERTISE' | 'ADVANTAGE' | 'DISADVANTAGE';
export type Skill = (typeof SKILLS)[number]['key'];
export type EquipmentProficiency = (typeof EQUIPMENT)[number]['key'];

export const ABILITIES: { key: Ability; label: string; short: string }[] = [
	{ key: 'STRENGTH', label: 'Strength', short: 'Str' },
	{ key: 'DEXTERITY', label: 'Dexterity', short: 'Dex' },
	{ key: 'CONSTITUTION', label: 'Constitution', short: 'Con' },
	{ key: 'INTELLIGENCE', label: 'Intelligence', short: 'Int' },
	{ key: 'WISDOM', label: 'Wisdom', short: 'Wis' },
	{ key: 'CHARISMA', label: 'Charisma', short: 'Cha' }
];

export const SKILLS = [
	{ key: 'ACROBATICS', label: 'Acrobatics', ability: 'Dex' },
	{ key: 'ANIMAL_HANDLING', label: 'Animal Handling', ability: 'Wis' },
	{ key: 'ARCANA', label: 'Arcana', ability: 'Int' },
	{ key: 'ATHLETICS', label: 'Athletics', ability: 'Str' },
	{ key: 'DECEPTION', label: 'Deception', ability: 'Cha' },
	{ key: 'HISTORY', label: 'History', ability: 'Int' },
	{ key: 'INSIGHT', label: 'Insight', ability: 'Wis' },
	{ key: 'INTIMIDATION', label: 'Intimidation', ability: 'Cha' },
	{ key: 'INVESTIGATION', label: 'Investigation', ability: 'Int' },
	{ key: 'MEDICINE', label: 'Medicine', ability: 'Wis' },
	{ key: 'NATURE', label: 'Nature', ability: 'Int' },
	{ key: 'PERCEPTION', label: 'Perception', ability: 'Wis' },
	{ key: 'PERFORMANCE', label: 'Performance', ability: 'Cha' },
	{ key: 'PERSUASION', label: 'Persuasion', ability: 'Cha' },
	{ key: 'RELIGION', label: 'Religion', ability: 'Int' },
	{ key: 'SLEIGHT_OF_HAND', label: 'Sleight of Hand', ability: 'Dex' },
	{ key: 'STEALTH', label: 'Stealth', ability: 'Dex' },
	{ key: 'SURVIVAL', label: 'Survival', ability: 'Wis' }
] as const;

/** The armor and weapon boxes of the paper sheet. */
export const EQUIPMENT = [
	{ key: 'LIGHT_ARMOR', label: 'Light armor' },
	{ key: 'MEDIUM_ARMOR', label: 'Medium armor' },
	{ key: 'HEAVY_ARMOR', label: 'Heavy armor' },
	{ key: 'SHIELDS', label: 'Shields' },
	{ key: 'SIMPLE_WEAPONS', label: 'Simple weapons' },
	{ key: 'MARTIAL_WEAPONS', label: 'Martial weapons' }
] as const;

export const OPERATIONS: Operation[] = [
	'ADD',
	'SET',
	'MINIMUM',
	'PROFICIENCY',
	'EXPERTISE',
	'ADVANTAGE',
	'DISADVANTAGE'
];

/** Everything a manual modifier can change, in the server's "kind:NAME" form. */
export const TARGETS: { value: string; label: string }[] = [
	...ABILITIES.map((a) => ({ value: `score:${a.key}`, label: `${a.label} score` })),
	...ABILITIES.map((a) => ({ value: `save:${a.key}`, label: `${a.label} saving throw` })),
	...SKILLS.map((s) => ({ value: `skill:${s.key}`, label: s.label })),
	{ value: 'stat:ARMOR_CLASS', label: 'Armor class' },
	{ value: 'stat:INITIATIVE', label: 'Initiative' },
	{ value: 'stat:SPEED', label: 'Speed' },
	{ value: 'stat:HIT_POINT_MAXIMUM', label: 'Hit point maximum' }
];

export type ContentType = 'RACE' | 'CLASS' | 'SUBCLASS' | 'BACKGROUND' | 'SPELL' | 'ITEM';

/** A search result; the source is shown next to it. */
export interface SearchHit {
	name: string;
	attribution: { source: string };
}

/** Where content comes from; the note names the book and the licence. */
export interface Attribution {
	source: string;
	licenseNote: string;
}

export interface Trait {
	name: string;
	description: string;
}

/** With the class levels at which it is gained or improves. */
export interface Feature extends Trait {
	levels: number[];
}

export interface Race {
	name: string;
	speed: number;
	abilityIncreases: Partial<Record<Ability, number>>;
	/** The rule that lets the player choose increases; empty if all of them are fixed. */
	chosenIncreases: string;
	traits: Trait[];
	/** Subraces, or the book versions of a race from Wikidot; the player picks one. */
	subraces: string[];
	attribution: Attribution;
}

export interface ClassDetails {
	characterClass: { name: string; hitDie: number; spellcastingAbility: Ability | null };
	savingThrows: Ability[];
	proficiencies: string;
	equipment: string;
	features: Feature[];
	attribution: Attribution;
}

export interface Subclass {
	name: string;
	features: Feature[];
	attribution: Attribution;
}

export interface Background {
	name: string;
	description: string;
	benefits: Trait[];
	attribution: Attribution;
}

export interface Item {
	name: string;
	weight: number | null;
	cost: number | null;
	description: string;
	armor: { category: string; baseArmorClass: number; stealthDisadvantage: boolean } | null;
	weapon: { damageDice: string; damageType: string; properties: string[] } | null;
}

/** Level 0 is a cantrip. */
export interface Spell {
	name: string;
	level: number;
	castingTime: string;
	range: string;
	components: string;
	duration: string;
	concentration: boolean;
	ritual: boolean;
	description: string;
	higherLevels: string;
	attribution: Attribution;
}

export interface ContentRef {
	name: string;
	source: string | null;
}

export interface ClassChoice {
	characterClass: ContentRef | null;
	subclass: ContentRef | null;
	level: number;
	hitPointRolls: number[];
}

export interface InventoryLine {
	item: ContentRef | null;
	weight: number | null;
	quantity: number;
	attuned: boolean;
}

export interface Attack {
	name: string;
	ability: Ability | null;
	proficient: boolean;
	damage: string;
	/** False for most spell attacks and the off-hand attack. */
	modifierOnDamage: boolean;
}

export interface ManualModifier {
	source: string;
	target: string;
	operation: Operation | null;
	value: number;
}

export interface CharacterDocument {
	name: string;
	player: string;
	alignment: string;
	experiencePoints: number;
	race: ContentRef | null;
	background: ContentRef | null;
	classes: ClassChoice[];
	abilityScores: Partial<Record<Ability, number>>;
	abilityScoreIncreases: Partial<Record<Ability, number>>;
	savingThrowProficiencies: Ability[];
	skillProficiencies: Skill[];
	skillExpertise: Skill[];
	jackOfAllTrades: boolean;
	equipmentProficiencies: EquipmentProficiency[];
	otherWeapons: string;
	languages: string[];
	tools: string[];
	armor: ContentRef | null;
	shield: boolean;
	inventory: InventoryLine[];
	coins: { copper: number; silver: number; electrum: number; gold: number; platinum: number };
	attacks: Attack[];
	spells: ContentRef[];
	feats: string[];
	modifiers: ManualModifier[];
	currentHitPoints: number;
	temporaryHitPoints: number;
	deathSaveSuccesses: number;
	deathSaveFailures: number;
	/** By spell level, since the last long rest. */
	usedSpellSlots: Record<number, number>;
	usedPactSlots: number;
	inspiration: boolean;
	personalityTraits: string;
	ideals: string;
	bonds: string;
	flaws: string;
	appearance: string;
	backstory: string;
	notes: string;
}

export interface CharacterSummary {
	id: string;
	name: string;
	updatedAt: string;
}

/** A derived value and the parts it is made of, for the explanation. */
export interface Value {
	total: number;
	parts: { label: string; value: number }[];
	advantage: boolean;
	disadvantage: boolean;
}

export interface Sheet {
	proficiencyBonus: number;
	abilities: Record<Ability, { score: Value; modifier: number; savingThrow: Value }>;
	skills: Record<Skill, Value>;
	passivePerception: Value;
	armorClass: Value;
	initiative: Value;
	speed: Value;
	hitPointMaximum: Value;
	hitDice: Record<string, number>;
	attacks: { name: string; attackBonus: Value; damageBonus: Value; damage: string }[];
	spellcasting: { ability: Ability; spellSaveDc: Value; spellAttackBonus: Value }[];
	spellSlots: number[];
	pactMagic: { slots: number; slotLevel: number } | null;
	carryingCapacity: number;
	pushDragLiftLimit: number;
	totalLoad: number;
	warnings: string[];
}

/** Either a sheet, or the reasons why there is none yet. */
export type Calculation = { sheet: Sheet; problems: [] } | { sheet: null; problems: string[] };

/** Writing requests send back the token of the XSRF-TOKEN cookie, which /api/me hands out (ADR 16). */
async function writeHeaders(): Promise<Record<string, string>> {
	if (!xsrfToken()) {
		await request('/api/me');
	}
	return { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': xsrfToken() ?? '' };
}

function xsrfToken(): string | undefined {
	const cookie = document.cookie.split('; ').find((entry) => entry.startsWith('XSRF-TOKEN='));
	return cookie && decodeURIComponent(cookie.slice('XSRF-TOKEN='.length));
}

/** The server forgot the session, after a restart for instance. */
export class LoggedOutError extends Error {}

/** The server does not accept what was sent, so sending the same again does not help. */
export class RefusedError extends Error {}

/** Someone else changed the character since it was loaded, so nothing was saved (ADR 27). */
export class ChangedElsewhereError extends Error {}

/** The account holds as many characters as the server allows. */
export class FullError extends RefusedError {}

/** No answer from the server: no network, or no app behind the proxy while it is updated. */
export class OfflineError extends Error {}

async function request(url: string, init?: RequestInit, load = fetch): Promise<Response> {
	let answer: Response;
	try {
		answer = await load(url, init);
	} catch (error) {
		// fetch fails with a TypeError when there is no network; an abort is something else.
		if (error instanceof TypeError) {
			offline.connection.unreachable = true;
			throw new OfflineError();
		}
		throw error;
	}
	offline.connection.unreachable = [502, 503, 504].includes(answer.status);
	if (offline.connection.unreachable) {
		throw new OfflineError();
	}
	return answer;
}

/** The answer of the server, or without one what this browser kept. */
async function orOffline<T>(answer: () => Promise<T>, kept: () => Promise<T>): Promise<T> {
	try {
		return await answer();
	} catch (error) {
		if (error instanceof OfflineError) {
			return kept();
		}
		throw error;
	}
}

async function checked(response: Promise<Response>): Promise<Response> {
	const answer = await response;
	if (answer.status === 401) {
		throw new LoggedOutError();
	}
	if (answer.status === 409) {
		throw new FullError();
	}
	if (answer.status === 412) {
		throw new ChangedElsewhereError();
	}
	if ([400, 413, 422].includes(answer.status)) {
		throw new RefusedError(`${answer.status} ${answer.url}`);
	}
	if (!answer.ok) {
		throw new Error(`${answer.status} ${answer.url}`);
	}
	return answer;
}

/** Whether this instance has a login, and who is logged in; for a guest, id and name are null. */
export interface Me {
	loginEnabled: boolean;
	/** Tells players apart, as display names are not unique. */
	id: string | null;
	name: string | null;
}

let who: Promise<Me> | null = null;

/** Asked once per page load. A player who just logged in takes over the guest's characters (ADR 16). */
export async function me(): Promise<Me> {
	who ??= orOffline(
		async () => {
			const answer = (await (await checked(request('/api/me'))).json()) as Me;
			if ((await offline.lastMe())?.id !== answer.id) {
				await offline.forgetAll(); // someone else, or a guest who just logged in
			}
			await offline.rememberMe(answer);
			if (answer.name !== null) {
				// One tab at a time: several opened after the login would each move the same characters.
				const locks = navigator.locks as LockManager | undefined; // on HTTPS and localhost only
				await (locks?.request('guest-characters', adoptGuestCharacters) ?? adoptGuestCharacters());
			}
			return answer;
		},
		async () => {
			const last = await offline.lastMe();
			if (last === null) {
				throw new OfflineError();
			}
			return last;
		}
	);
	try {
		return await who;
	} catch (error) {
		who = null; // ask again next time
		throw error;
	}
}

/** One by one, so a character only leaves the browser once the server has it. */
async function adoptGuestCharacters() {
	for (const { id } of guest.list()) {
		const stored = guest.get(id);
		if (stored === null) {
			continue;
		}
		try {
			await createOnServer(stored.json);
			guest.remove(id);
		} catch (error) {
			// A refused one stays in the browser; it must not keep the player from the others and the account.
			if (!(error instanceof RefusedError)) {
				throw error;
			}
		}
	}
}

/** On an instance with login, until the player logs in. */
export async function isGuest(): Promise<boolean> {
	const { loginEnabled, name } = await me();
	return loginEnabled && name === null;
}

export async function logout(): Promise<void> {
	await checked(request('/logout', { method: 'POST', headers: await writeHeaders() }));
	await offline.forgetAll();
}

/** What the server fills in for fields a document leaves out, for the characters of guests. */
const BLANK: CharacterDocument = {
	name: '',
	player: '',
	alignment: '',
	experiencePoints: 0,
	race: null,
	background: null,
	classes: [],
	abilityScores: {},
	abilityScoreIncreases: {},
	savingThrowProficiencies: [],
	skillProficiencies: [],
	skillExpertise: [],
	jackOfAllTrades: false,
	equipmentProficiencies: [],
	otherWeapons: '',
	languages: [],
	tools: [],
	armor: null,
	shield: false,
	inventory: [],
	coins: { copper: 0, silver: 0, electrum: 0, gold: 0, platinum: 0 },
	attacks: [],
	spells: [],
	feats: [],
	modifiers: [],
	currentHitPoints: 0,
	temporaryHitPoints: 0,
	deathSaveSuccesses: 0,
	deathSaveFailures: 0,
	usedSpellSlots: {},
	usedPactSlots: 0,
	inspiration: false,
	personalityTraits: '',
	ideals: '',
	bonds: '',
	flaws: '',
	appearance: '',
	backstory: '',
	notes: ''
};

/** The last save, so the list never shows a name from before it. */
let saving: Promise<unknown> = Promise.resolve();

/** Offline, the copies this browser kept. Online, the list also brings those copies up to date. */
export async function listCharacters(): Promise<CharacterSummary[]> {
	await saving;
	return orOffline(
		async () => {
			const list = (await isGuest())
				? guest.list()
				: ((await (await checked(request('/api/characters'))).json()) as CharacterSummary[]);
			copying ??= keepCopies(list).finally(() => (copying = null));
			return list;
		},
		() => offline.copies()
	);
}

let copying: Promise<void> | null = null;

/** A copy of every listed character with its values; only the changed ones are fetched again. */
async function keepCopies(list: CharacterSummary[]) {
	try {
		const kept = await offline.copies();
		for (const old of kept.filter((copy) => !list.some(({ id }) => id === copy.id))) {
			await offline.forget(old.id);
		}
		for (const summary of list) {
			if (kept.some((copy) => copy.id === summary.id && copy.updatedAt === summary.updatedAt)) {
				continue;
			}
			try {
				const stored = await getCharacter(summary.id);
				if (stored !== null) {
					const { document } = stored;
					const calculation = await calculate(JSON.stringify(document));
					await offline.keep({ ...summary, document, calculation });
					// Asking for the texts keeps them too.
					await Promise.all([
						...document.spells.map(({ name }) => getSpell(name)),
						...featureSources(document).map(({ details }) => details)
					]);
				}
			} catch (error) {
				if (error instanceof OfflineError) {
					throw error;
				}
				// Any other error concerns this one character: the others still get their copy.
			}
		}
	} catch {
		// Offline: the next list tries again.
	}
}

export async function createCharacter(
	document: Partial<CharacterDocument>
): Promise<CharacterSummary> {
	const json = JSON.stringify(document);
	return (await isGuest()) ? guest.save(crypto.randomUUID(), json) : createOnServer(json);
}

async function createOnServer(body: string): Promise<CharacterSummary> {
	return (
		await checked(
			request('/api/characters', { method: 'POST', headers: await writeHeaders(), body })
		)
	).json() as Promise<CharacterSummary>;
}

/** A character as it was loaded. */
export interface StoredCharacter {
	document: CharacterDocument;
	/** When it was last changed, to be sent along when saving. */
	version: string;
}

/** Null if there is no such character. */
export async function getCharacter(id: string, load = fetch): Promise<StoredCharacter | null> {
	// Copies kept before a field existed lack it, and so may a guest's character.
	const complete = (document: Partial<CharacterDocument>, version: string) => ({
		document: { ...BLANK, ...document },
		version
	});
	if (await isGuest()) {
		const stored = guest.get(id);
		return stored && complete(JSON.parse(stored.json) as CharacterDocument, stored.updatedAt);
	}
	return orOffline(
		async () => {
			const answer = await request(`/api/characters/${id}`, undefined, load);
			return answer.status === 404
				? null
				: complete(
						(await (await checked(Promise.resolve(answer))).json()) as CharacterDocument,
						versionOf(answer)
					);
		},
		async () => {
			const kept = await offline.copy(id);
			return kept && complete(kept.document, kept.updatedAt);
		}
	);
}

const versionOf = (answer: Response) => answer.headers.get('Character-Version') ?? '';

/**
 * Saves a change made to that version, and returns the new one. The tab may be any text that only the open sheet has:
 * the server takes another change from the one that saved last, even if it does not know its new version yet.
 */
export async function saveCharacter(
	id: string,
	json: string,
	version: string,
	tab: string
): Promise<string> {
	const pending = isGuest().then(async (inBrowser) => {
		if (inBrowser) {
			const stored = guest.get(id);
			if (!stored) {
				throw new Error('The character is gone.');
			}
			if (stored.updatedAt !== version) {
				throw new ChangedElsewhereError();
			}
			return guest.save(id, json).updatedAt;
		}
		const headers = {
			...(await writeHeaders()),
			'Character-Version': version,
			'Character-Tab': tab
		};
		// keepalive lets the last change still arrive when the tab is closed.
		return versionOf(
			await checked(
				request(`/api/characters/${id}`, { method: 'PUT', headers, body: json, keepalive: true })
			)
		);
	});
	saving = pending.catch(() => undefined);
	return pending;
}

/** Whether the server has a PDF template; without one there is no export, and guests store nothing there. */
export async function pdfAvailable(load = fetch): Promise<boolean> {
	if (await isGuest()) {
		return false;
	}
	return orOffline(
		async () => {
			const answer = await request('/api/pdf', undefined, load);
			return answer.ok && ((await answer.json()) as { available: boolean }).available;
		},
		() => Promise.resolve(false)
	);
}

export async function deleteCharacter(id: string): Promise<void> {
	if (await isGuest()) {
		guest.remove(id);
	} else {
		await checked(
			request(`/api/characters/${id}`, { method: 'DELETE', headers: await writeHeaders() })
		);
	}
	await offline.forget(id); // or it would show up again offline
}

export async function calculate(json: string): Promise<Calculation> {
	const headers = await writeHeaders();
	const answer = await request('/api/sheet', { method: 'POST', headers, body: json });
	if (answer.status === 422) {
		const problem = (await answer.json()) as { problems: string[] };
		return { sheet: null, problems: problem.problems };
	}
	return { sheet: (await (await checked(Promise.resolve(answer))).json()) as Sheet, problems: [] };
}

/** forClass keeps only the subclasses of that class. */
export async function searchContent(
	type: ContentType,
	query: string,
	signal?: AbortSignal,
	forClass = ''
): Promise<SearchHit[]> {
	const params = new URLSearchParams({ type, query, forClass });
	return (await checked(request(`/api/content/search?${params}`, { signal }))).json() as Promise<
		SearchHit[]
	>;
}

/** Null if there is no such entry, for example a name the player made up. */
async function details<T>(path: string, params: Record<string, string>): Promise<T | null> {
	const answer = await request(`/api/content/${path}?${new URLSearchParams(params)}`);
	return answer.status === 404
		? null
		: ((await checked(Promise.resolve(answer))).json() as Promise<T>);
}

const asked = new Map<string, Promise<unknown>>();

/** Asked once per page load. Without the server, what this browser kept under the kind and the names. */
function keptDetails<T>(
	kind: string,
	path: string,
	params: Record<string, string>
): Promise<T | null> {
	const key = [kind, ...Object.values(params).map(encodeURIComponent)].join('/');
	const asking =
		(asked.get(key) as Promise<T | null> | undefined) ??
		orOffline(
			async () => {
				const entry = await details<T>(path, params);
				if (entry !== null) {
					await offline.keepContent(key, entry);
				}
				return entry;
			},
			async () => {
				asked.delete(key); // ask again next time
				const kept = await offline.content<T>(key);
				if (kept === null) {
					throw new OfflineError();
				}
				return kept;
			}
		);
	asked.set(key, asking);
	asking.catch(() => asked.delete(key));
	return asking;
}

export const getItem = (name: string) => details<Item>('items', { name });
export const getSpell = (name: string) => keptDetails<Spell>('spell', 'spells', { name });
export const getRace = (name: string) => keptDetails<Race>('race', 'races', { name });
export const getClass = (name: string) => keptDetails<ClassDetails>('class', 'classes', { name });
export const getSubclass = (forClass: string, name: string) =>
	keptDetails<Subclass>('subclass', 'subclasses', { forClass, name });
export const getBackground = (name: string) =>
	keptDetails<Background>('background', 'backgrounds', { name });

/** Something that gives the character features. Its details are null if the rules content does not know it. */
export interface FeatureSource {
	name: string;
	/** The level in the class, for a class or subclass. */
	level?: number;
	details: Promise<ClassDetails | Subclass | Race | Background | null>;
}

/** Each class followed by its subclass, then race and background. */
export function featureSources({ classes, race, background }: CharacterDocument): FeatureSource[] {
	const sources: FeatureSource[] = [];
	for (const { characterClass, subclass, level } of classes) {
		if (characterClass) {
			const { name } = characterClass;
			sources.push({ name, level, details: getClass(name) });
			if (subclass) {
				sources.push({ name: subclass.name, level, details: getSubclass(name, subclass.name) });
			}
		}
	}
	if (race) {
		sources.push({ name: race.name, details: getRace(race.name) });
	}
	if (background) {
		sources.push({ name: background.name, details: getBackground(background.name) });
	}
	return sources;
}
