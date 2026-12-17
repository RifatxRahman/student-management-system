import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    proxy: {
      // Host header অপরিবর্তিত রাখি, নইলে backend-এর SameOriginFilter
      // Origin (localhost:5173) ও Host (localhost:8080) না মিলে login-এ 403 দেয়।
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: false,
      },
    },
  },
})