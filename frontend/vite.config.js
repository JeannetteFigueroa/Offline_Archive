import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],

  test: {
    environment: 'jsdom',
    globals: true,

    coverage: {
      provider: 'v8',
      include: ['src/**/*.{js,jsx}'],
      exclude: [
        'src/tests/**',
        'src/styles/**',
        'src/**/*.css',
      ],
    },
  },
})