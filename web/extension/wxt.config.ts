import { readFileSync } from 'node:fs';
import { defineConfig } from 'wxt';
import { LYRIC_ORIGINS, patternOf } from './lib/lyricHosts';
import { matchPatternsFor, SITE_ORIGINS } from './site.config';

/** aero_STORE_BUILD=1 for a Chrome Web Store upload. */
const STORE_BUILD = process.env.aero_STORE_BUILD === '1';

const devPublicKey = readFileSync(new URL('./dev-key/public-key.txt', import.meta.url), 'utf8').trim();

export default defineConfig({
  manifestVersion: 3,
  vite: () => ({
    define: {
      // Checked against every sender at runtime (entrypoints/background.ts).
      __SITE_ORIGINS__: JSON.stringify(SITE_ORIGINS),
    },
  }),
  manifest: ({ browser }) => ({
    name: 'Aero',
    description: 'Connects the Aero web player to YouTube Music, Spotify and lyric sources.',
    homepage_url: 'https://adarsh-devx.github.io/AERO/player/',
    action: { default_title: 'Aero' },
    // Extension pages run only their own scripts, embed nothing and can't be framed.
    content_security_policy: {
      extension_pages: "script-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'",
    },
    // `cookies` reads the YouTube session for signed-in requests (phase 5);
    // the cookies themselves never leave the extension (lib/ytAuth.ts).
    permissions: ['storage', 'declarativeNetRequest', 'cookies'],
    // YouTube (phases 3 and 5) and Spotify (phase 9; the sp_dc cookie is read
    // and used here only, lib/spotify.ts). The site's own origins are listed
    // because header rules need host access to the initiator as well as the
    // target.
    // `*.youtube.com` covers music., www. and s. (play reports), and the
    // youtube.com cookies themselves, whose changes signal a sign-in or out.
    host_permissions: [
      'https://*.youtube.com/*',
      'https://*.googlevideo.com/*',
      'https://open.spotify.com/*',
      'https://api-partner.spotify.com/*',
      'https://clienttoken.spotify.com/*',
      'https://open.spotifycdn.com/*',
      ...matchPatternsFor(SITE_ORIGINS),
    ],
    // Granted at use time, on the extension's own pages: lyric providers the
    // page can't reach itself (grant.html).
    optional_host_permissions: ['https://*/*', ...LYRIC_ORIGINS.map(patternOf)],
    ...(browser === 'firefox'
      ? {
          browser_specific_settings: {
            gecko: {
              id: 'web-extension@aero.app',
              strict_min_version: '128.0',
              data_collection_permissions: { required: ['none'] },
            },
          },
        }
      : {
          // storage.session, AbortSignal.any and runtime.getContexts.
          minimum_chrome_version: '116',
          // Chromium pages message the extension directly. No `ids`: other extensions can't.
          externally_connectable: { matches: matchPatternsFor(SITE_ORIGINS) },
          // Pins the unpacked extension's id so the page can address it
          // (scripts/gen-dev-key.mjs). The Web Store assigns its own id and
          // refuses a `key`, so store builds leave it out.
          ...(!STORE_BUILD && { key: devPublicKey }),
        }),
  }),
  filterEntrypoints: ['background', 'popup', 'grant', 'relay'],
  hooks: {
    // Firefox only: the relay content script runs on the site's origins.
    'build:manifestGenerated': (wxt, manifest) => {
      for (const script of manifest.content_scripts ?? []) {
        if (script.js?.some((file) => file.includes('relay'))) {
          script.matches = matchPatternsFor(SITE_ORIGINS);
        }
      }
    },
  },
});


