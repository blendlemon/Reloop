import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  // El proxy reenvía /api al backend: para el navegador todo viene del mismo origen
  // y no hace falta configurar CORS en Spring
  server: { proxy: { '/api': 'http://localhost:8080' } },
})
