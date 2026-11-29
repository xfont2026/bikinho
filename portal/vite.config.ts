import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Em dev, /api vai para a API local: mesma origem, então o cookie de refresh funciona sem CORS.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { "/api": "http://localhost:8081" },
  },
});
