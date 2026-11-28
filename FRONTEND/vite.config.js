import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// DemandBite frontend dev server.
// The app talks to the API GATEWAY (http://localhost:8080) - never to the microservices directly.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    open: false,
  },
});
