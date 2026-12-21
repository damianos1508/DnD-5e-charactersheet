import { error } from '@sveltejs/kit';
import { getCharacter } from '#lib/api.js';
import type { PageLoad } from './$types';

export const load: PageLoad = async ({ params, fetch }) => {
	const document = await getCharacter(params.id, fetch);
	if (!document) {
		error(404, 'There is no such character.');
	}
	return { id: params.id, document };
};
