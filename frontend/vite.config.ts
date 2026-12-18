import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // In development the browser talks only to Vite (localhost:5173), and Vite forwards /api to Spring.
    // For the browser everything is on the same origin: no CORS, and the cookies of /api/auth
    // (refresh token, CSRF token) belong to localhost:5173 like the page.
    // In Docker, nginx does the same job (frontend/nginx.conf).
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  test: {
    // A simulated browser (document, document.cookie) for the tests of the API client.
    environment: 'jsdom',
  },
})
