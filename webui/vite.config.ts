import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Build landet im Klassenpfad (META-INF/resources) und wird vom Spring-Boot-Service ausgeliefert.
export default defineConfig({
  plugins: [react()],
  build: { outDir: "target/classes/META-INF/resources", emptyOutDir: true },
  server: { proxy: { "/api": "http://localhost:8080" } },
});
