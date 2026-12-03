import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [
    react(),
    {
      name: 'vitest-virtual-pwa-register',
      resolveId(id: string) {
        if (id === 'virtual:pwa-register') return '\0virtual:pwa-register';
        return undefined;
      },
      load(id: string) {
        if (id === '\0virtual:pwa-register') {
          return 'export function registerSW() { return async () => {}; }';
        }
        return undefined;
      },
    },
  ],
  test: {
    environment: 'jsdom',
    pool: 'vmThreads',
    setupFiles: './src/test/setup.ts',
    include: ['src/**/*.test.{ts,tsx}'],
  },
});
