import { error } from '@sveltejs/kit';
import { getCharacter, isGuest, pdfAvailable } from '#lib/api.js';
import { copy, isOffline } from '#lib/offline.svelte.js';
import type { PageLoad } from './$types';

export const load: PageLoad = async ({ params, fetch }) => {
	const [document, pdf, guest] = await Promise.all([
		getCharacter(params.id, fetch),
		pdfAvailable(fetch),
		isGuest()
	]);
	if (!document) {
		error(404, 'There is no such character.');
	}
	// Without a server, the sheet shows the values of the copy this browser kept.
	const offline = isOffline();
	return {
		id: params.id,
		document,
		pdf,
		guest,
		offline,
		copy: offline ? await copy(params.id) : null
	};
};
