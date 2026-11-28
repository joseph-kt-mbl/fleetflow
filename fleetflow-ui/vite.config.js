import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// The dev server proxies the API, so the browser only talks to http://localhost:3000 (same origin) and the
// backend needs no CORS configuration while you develop. Port 3000 matches the default email link templates.
const backend = process.env.BACKEND_URL || "http://localhost:8080";

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    proxy: {
      "/api": { target: backend, changeOrigin: true },
      "/actuator": { target: backend, changeOrigin: true },
    },
  },
});
