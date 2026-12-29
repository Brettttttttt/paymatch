import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

export default defineConfig({
  plugins: [react()],
  // Spring Boot serves the built files, so the website and the API share one address.
  // Nothing is inlined, because the content policy allows only files from that address.
  build: { outDir: "../src/main/resources/static", emptyOutDir: true, assetsInlineLimit: 0 },
  server: { proxy: { "/api": "http://localhost:8080" } },
});
