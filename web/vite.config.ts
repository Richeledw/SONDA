import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  base: '/SONDA/',
  build: {
    outDir: '../docs',
    emptyOutDir: false,
    assetsDir: 'web-assets',
  },
});
