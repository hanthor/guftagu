import { bindings, defineConfig } from "cf/config"

export default defineConfig({
  worker: {
    name: "guftagu",
    entrypoint: "./src/index.js",
    compatibilityDate: "2026-12-22",
    workersDev: true,
    previewUrls: false,   // or a recording we took out would live on at an old version's address
    // Every path goes through the code: the files under /text must never be served, and Safari needs byte ranges, which plain assets don't give.
    assets: { runWorkerFirst: true, htmlHandling: "none", notFoundHandling: "none" },
    env: {
      ASSETS: bindings.assets(),
      TURN_KEY: bindings.secret(),   // signs turn ids; any long random text
      // An assistant's calls all come from its maker's few addresses, so the first limit is shared by many learners.
      CALLS: bindings.rateLimit({ namespace: "7301", simple: { limit: 600, period: 60 } }),
      FILES: bindings.rateLimit({ namespace: "7302", simple: { limit: 120, period: 60 } }),
    },
    // Only our own error lines are kept. Request logs and traces would hold addresses and what was asked for.
    observability: { enabled: true, logs: { enabled: true, invocationLogs: false }, traces: { enabled: false } },
  },
})
