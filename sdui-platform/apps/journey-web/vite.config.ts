import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { fileURLToPath } from 'node:url';

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: { '@sdui/react': fileURLToPath(new URL('../../packages/sdui-react/src/index.ts', import.meta.url)) },
    dedupe: ['react', 'react-dom'],
  },
  server: {
    port: 5173,
    // when VITE_USE_MOCK=false, forward API calls to the Spring Boot backend
    proxy: { '/api': { target: 'http://localhost:8080', changeOrigin: true } },
  },
});
