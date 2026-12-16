import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  test: {
    environment: 'jsdom',
    setupFiles: './src/test/setup.js',
    globals: true,
    css: false,
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8008',
        changeOrigin: true,
        cookieDomainRewrite: 'localhost',
      },
      '/images': {
        target: 'http://localhost:8008',
        changeOrigin: true,
        bypass: (req) => {
          if (req.url && req.url.startsWith('/images/home/')) {
            return req.url;
          }
          return undefined;
        },
      },
      '/dashboards': {
        target: 'http://localhost:8008',
        changeOrigin: true,
      },
      '/js': {
        target: 'http://localhost:8008',
        changeOrigin: true,
      },
      '/css': {
        target: 'http://localhost:8008',
        changeOrigin: true,
      },
      '^/.*\\.html$': {
        target: 'http://localhost:8008',
        changeOrigin: true,
        bypass: (req) => {
          if (req.url && req.url.startsWith('/events-login.html')) {
            return '/index.html';
          }
          return undefined;
        },
      },
    },
  },
});
