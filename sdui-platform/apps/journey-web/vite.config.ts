import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';
import { fileURLToPath } from 'node:url';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, fileURLToPath(new URL('.', import.meta.url)), 'VITE_');
  const proxy = {
    '/api': { target: env.VITE_DEV_PROXY_TARGET ?? 'http://localhost:8080', changeOrigin: true },
  };
  return {
    plugins: [react()],
    resolve: {
      alias: { '@sdui/react': fileURLToPath(new URL('../../packages/sdui-react/src/index.ts', import.meta.url)) },
      dedupe: ['react', 'react-dom'],
    },
    server: { port: Number(env.VITE_DEV_PORT ?? 5173), proxy },
    preview: { proxy },
  };
});