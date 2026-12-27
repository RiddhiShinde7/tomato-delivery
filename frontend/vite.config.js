import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  test: { environment: 'jsdom', setupFiles: './src/test/setup.js' },
  // While developing, API calls go to the backend running on port 8080.
  server: { proxy: { '/api': 'http://localhost:8080' } },
});
