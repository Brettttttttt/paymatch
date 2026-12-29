import { defineConfig } from "@playwright/test";

/** Tests a site that is already running, for example the live one. Each test uses up one of its 5 demos an hour. */
const site = process.env.SITE;

/** Without SITE, this tests the packaged app. That needs the database from compose.yaml and a built jar. */
export default defineConfig({
  testDir: "e2e",
  // Demos do not share data, but one small server is kinder to a laptop.
  workers: 1,
  forbidOnly: !!process.env.CI,
  use: { baseURL: site ?? "http://localhost:8080", channel: "chrome", trace: "retain-on-failure" },
  webServer: site ? undefined : {
    command: "java -jar ../target/paymatch-0.0.1-SNAPSHOT.jar",
    url: "http://localhost:8080/actuator/health",
    // Every test starts a demo from the same address, so the limit per address is raised here.
    env: { PAYMATCH_DEMO_MAXPERADDRESSPERHOUR: "1000" },
    timeout: 60_000,
  },
});
