import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Proyecto aparte del frontoffice. El navegador habla con este puerto y Vite
// reenvía /api y /logout al central. En producción el build vive bajo /backoffice/.
export default defineConfig(({ command }) => ({
  base: command === 'build' ? '/backoffice/' : '/',
  plugins: [react()],
  server: {
    port: 5174,
    fs: {
      allow: ['..'],
    },
    proxy: {
      '/api': 'http://localhost:8080',
      '/logout': 'http://localhost:8080',
    },
  },
}));
