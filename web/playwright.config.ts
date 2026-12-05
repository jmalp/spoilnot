// Browser tests (DESIGN 18.7): WebKit with an iPhone profile, against the dev server and the Firebase emulators
// (./scripts/emulators.sh). Screenshots live next to the specs and are compared with the Android ones by eye.
// wide.spec.ts runs on Safari on a Mac at 1440 by 900 instead: the layout for wide windows (DESIGN 18.9).
import { defineConfig, devices } from '@playwright/test';

export default defineConfig({
  testDir: 'tests/e2e',
  snapshotPathTemplate: '{testDir}/__screenshots__/{testFilePath}/{arg}{ext}',
  fullyParallel: false,
  // One emulator serves every browser: with more at once it confirms a new household's writes more slowly than the
  // app's listeners retry right after creating one (retryAfterOwnWrites), and screens wait seconds for data.
  workers: 2,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  expect: { toHaveScreenshot: { maxDiffPixelRatio: 0.01 } },
  // A click or fill that waits longer than this has hung (they take well under a second, a few under a full run's
  // load): failing there names the step, where without it the test ran into its own timeout and said only that.
  use: { baseURL: 'http://localhost:5173', trace: 'retain-on-failure', actionTimeout: 30_000 },
  projects: [
    { name: 'iphone', testIgnore: 'wide.spec.ts', use: { ...devices['iPhone 15'], browserName: 'webkit' } },
    {
      name: 'desktop',
      testMatch: 'wide.spec.ts',
      // At 1x, so the references stay small; the layout is the same at a Mac's 2x.
      use: {
        ...devices['Desktop Safari'],
        browserName: 'webkit',
        viewport: { width: 1440, height: 900 },
        deviceScaleFactor: 1,
      },
    },
  ],
  webServer: {
    command: 'npm run dev -- --port 5173 --strictPort',
    url: 'http://localhost:5173',
    reuseExistingServer: !process.env.CI,
  },
});
