import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Where the Spring Boot API runs. Override with UNMUTE_API=http://host:port if it isn't on 8080.
const apiTarget = process.env.UNMUTE_API || 'http://localhost:8080';

// Send /api to the backend so the browser sees one origin and the session cookie just works.
// The Origin header is rewritten to the backend's own address (as Create React App's proxy did),
// so the backend treats proxied calls as same-origin whatever port the dev server ends up on.
const apiProxy = {
  // Voice call setup: a WebSocket to the backend, with the Origin rewritten the same way.
  '/ws': {
    target: apiTarget,
    ws: true,
    changeOrigin: true,
    /**
     * Rewrites the Origin header of proxied WebSocket upgrades to the backend's own address.
     *
     * @param {import('http-proxy').Server} proxy - The proxy Vite created for /ws.
     */
    configure: (proxy) => {
      proxy.on('proxyReqWs', (proxyReq) => {
        if (proxyReq.getHeader('origin')) proxyReq.setHeader('origin', new URL(apiTarget).origin);
      });
    },
  },
  '/api': {
    target: apiTarget,
    changeOrigin: true,
    /**
     * Rewrites the Origin header of proxied requests to the backend's own address.
     *
     * @param {import('http-proxy').Server} proxy - The proxy Vite created for /api.
     */
    configure: (proxy) => {
      proxy.on('proxyReq', (proxyReq) => {
        if (proxyReq.getHeader('origin')) proxyReq.setHeader('origin', new URL(apiTarget).origin);
      });
    },
  },
};

export default defineConfig({
  plugins: [react()],
  server: { port: 3000, proxy: apiProxy },
  preview: { port: 3000, proxy: apiProxy },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: './src/setupTests.js',
    // Same results on every machine: UTC isn't tied to a country, so tests that care set one.
    env: { TZ: 'UTC' },
  },
});
