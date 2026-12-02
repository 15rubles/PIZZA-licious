import { defineConfig } from 'vitest/config'

export default defineConfig({
  test: {
    environment: 'jsdom',
    include: ['{shared,customer-web,kitchen-web}/src/**/*.test.{ts,tsx}'],
  },
})
