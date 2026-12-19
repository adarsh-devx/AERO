import assert from 'node:assert/strict';
import { mkdtemp, mkdir, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import { DESKTOP_LYRIC_ORIGINS, extraLyricHeaders, isDesktopLyricOrigin, NO_GRANTS, withGranted, withRevoked } from './grants.ts';
import { ruleFor } from './netRules.ts';
import { resolveInside, serve } from './serve.ts';
import { parseCookie } from './youtube.ts';

test('network rules: InnerTube, media and scripts as YouTube; Aero services; the rest untouched', () => {
  assert.deepEqual(ruleFor('https://music.youtube.com/youtubei/v1/browse'), { origin: 'https://music.youtube.com', xOrigin: true });
  assert.deepEqual(ruleFor('https://www.youtube.com/youtubei/v1/player'), { origin: 'https://www.youtube.com', xOrigin: true });
  assert.equal(ruleFor('https://www.youtube.com/s/player/abc/base.js'), 'cors-only');
  assert.deepEqual(ruleFor('https://rr1---sn-x.googlevideo.com/videoplayback?c=WEB_REMIX'), { origin: 'https://www.youtube.com', xOrigin: false });
  assert.deepEqual(ruleFor('https://rr1---sn-x.googlevideo.com/videoplayback?c=VISIONOS&x=1'), { origin: null, xOrigin: false });
  assert.equal(ruleFor('https://addon-aero.rethinknow.in/manifest.json'), 'own-service');
  assert.equal(ruleFor('https://www.youtube.com/api/jnn/v1/Create'), null);
  assert.equal(ruleFor('http://music.youtube.com/youtubei/v1/browse'), null);
  assert.equal(ruleFor('https://evil.example/youtubei/'), null);
  assert.equal(ruleFor('https://googlevideo.com.evil.example/videoplayback'), null);
  assert.equal(ruleFor('not a url'), null);
});

test('serving: paths stay inside the app folder', () => {
  const root = join(tmpdir(), 'aero-root');
  assert.equal(resolveInside(root, '/assets/app.js'), join(root, 'assets', 'app.js'));
  assert.equal(resolveInside(root, '/'), join(root, 'index.html'));
  // Above the root of an absolute path is the root itself: still inside.
  assert.equal(resolveInside(root, '/../secret'), join(root, 'secret'));
  for (const tricky of ['/%2e%2e/secret', '/assets/..%2f..%2fsecret', '/..\\..\\secret', '/a/../../../../etc/passwd']) {
    const resolved = resolveInside(root, tricky);
    assert.ok(resolved === null || resolved.startsWith(join(root, '/')), tricky);
  }
  assert.equal(resolveInside(root, '/a%00b'), null);
  assert.equal(resolveInside(root, '/%E0%A4%A'), null);
});

test('serving: files with their type and the CSP, and the page for an app route', async () => {
  const root = await mkdtemp(join(tmpdir(), 'aero-serve-'));
  try {
    await mkdir(join(root, 'assets'));
    await writeFile(join(root, 'index.html'), '<!doctype html>');
    await writeFile(join(root, 'assets', 'app.js'), 'export {}');
    const js = await serve(root, new Request('app://aero/assets/app.js'));
    assert.equal(js.status, 200);
    assert.match(js.headers.get('content-type') ?? '', /javascript/);
    assert.equal(js.headers.get('x-content-type-options'), 'nosniff');
    const route = await serve(root, new Request('app://aero/assets/app.js'));
    assert.equal(route.status, 200);
    assert.equal(await route.text(), '<!doctype html>');
    assert.ok(route.headers.get('content-security-policy'));
    const missing = await serve(root, new Request('app://aero/assets/missing.js'));
    assert.equal(missing.status, 404);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});

test('grants: add-on hosts kept without repeats, and revoked', () => {
  const a = withGranted(NO_GRANTS, 'addons', ['https://a.example', 'https://b.example']);
  const b = withGranted(a, 'addons', ['https://a.example']);
  assert.deepEqual(b.addons, ['https://a.example', 'https://b.example']);
  assert.deepEqual(withRevoked(b, 'addons', 'https://a.example').addons, ['https://b.example']);
  assert.equal(withGranted(NO_GRANTS, 'addons', ['1', '2', '3'], 2).addons.length, 2);
});

test('lyric hosts: the extensionâ€™s providers and Apple Music, nothing else', () => {
  for (const origin of ['https://lyrics.kugou.com', 'https://genius.com', 'https://apic.musixmatch.com', 'https://music.apple.com', 'https://amp-api.music.apple.com']) {
    assert.ok(isDesktopLyricOrigin(origin), origin);
  }
  for (const origin of ['https://music.youtube.com', 'https://open.spotify.com', 'https://genius.com.evil.example', 'http://genius.com']) {
    assert.ok(!DESKTOP_LYRIC_ORIGINS.includes(origin), origin);
  }
});

test('lyric headers: Appleâ€™s web player origin for its API, Musixmatchâ€™s cookie, nothing for the rest', () => {
  assert.deepEqual(extraLyricHeaders(new URL('https://amp-api.music.apple.com/v1/catalog/us/search')), {
    Origin: 'https://music.apple.com',
    Referer: 'https://music.apple.com/',
  });
  assert.deepEqual(extraLyricHeaders(new URL('https://apic.musixmatch.com/ws/1.1/macro.subtitles.get')), { Cookie: 'mxm_bab=AB' });
  assert.deepEqual(extraLyricHeaders(new URL('https://www.musixmatch.com/lyrics/a/b')), { Cookie: 'mxm_bab=AB' });
  assert.deepEqual(extraLyricHeaders(new URL('https://lyrics.kugou.com/search')), {});
});

test('cookies: name=value pairs, later repeats win', () => {
  const map = parseCookie('SID=1; HSID=2;bad; =x; SID=3; SAPISID=a=b');
  assert.equal(map.get('SID'), '3');
  assert.equal(map.get('HSID'), '2');
  assert.equal(map.get('SAPISID'), 'a=b');
  assert.equal(map.size, 3);
});

