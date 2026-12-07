// BAGO: Vite config na naka-target sa ES2017 para sa Android 8 (Oreo) WebView at relative asset paths
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  base: './',
  plugins: [react()],
  build: {
    target: 'es2017',
    outDir: 'dist',
    assetsDir: 'assets',
    sourcemap: false,
    minify: 'esbuild'
  },
  worker: {
    format: 'iife'
  }
});
