import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Backend Modułu 1 nie ma CORS, więc przeglądarka rozmawia z nim przez proxy tego samego origin.
const backendUrl = process.env.BACKEND_URL || 'http://localhost:8080';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': backendUrl
    }
  },
  preview: {
    proxy: {
      '/api': backendUrl
    }
  }
});
