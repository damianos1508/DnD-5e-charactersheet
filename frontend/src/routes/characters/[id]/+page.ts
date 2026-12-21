import { error } from '@sveltejs/kit';
import { getCharacter, pdfAvailable } from '#lib/api.js';
import type { PageLoad } from './$types';

export const load: PageLoad = async ({ params, fetch }) => {
	const [document, pdf] = await Promise.all([getCharacter(params.id, fetch), pdfAvailable(fetch)]);
	if (!document) {
		error(404, 'There is no such character.');
	}
	return { id: params.id, document, pdf };
};
