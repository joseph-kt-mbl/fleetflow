import tailwindcss from '@tailwindcss/vite';
import adapter from '@sveltejs/adapter-auto';
import { sveltekit } from '@sveltejs/kit/vite';
import { defineConfig } from 'vite';

const backend = 'http://localhost:8080';
const proxy = {
	'/api': { target: backend, changeOrigin: false },
	'/actuator': { target: backend, changeOrigin: false },
	// OAuth requests must reach the backend as if the browser called port 8080 directly.
	// Spring builds the Google redirect URI from the request host, and only the backend
	// callback (http://localhost:8080/login/oauth2/code/google) is registered in Google Cloud.
	'/oauth2': { target: backend, changeOrigin: true },
	'/login/oauth2': { target: backend, changeOrigin: true }
};

export default defineConfig({
	plugins: [
		tailwindcss(),
		sveltekit({
			compilerOptions: {
				runes: ({ filename }) =>
					filename.split(/[/\\]/).includes('node_modules') ? undefined : true
			},
			adapter: adapter()
		})
	],
	server: {
		port: 3000,
		strictPort: true,
		proxy
	},
	preview: {
		port: 3000,
		strictPort: true,
		proxy
	}
});
