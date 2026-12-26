// Pure Node 22 unit test for votes Worker feedback routes using built-in node:sqlite as a D1 shim.
import { beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { randomBytes } from 'node:crypto';
import { DatabaseSync } from 'node:sqlite';
import worker from '../src/index.js';

const schema = readFileSync(new URL('../schema.sql', import.meta.url), 'utf8');
const statements = (sql) => sql.replace(/--.*$/gm, '').split(/;\s*$/m).map((s) => s.trim()).filter(Boolean);

function makeD1(sqlite) {
  const mk = (sql, params = []) => ({
    sql,
    params,
    bind(...next) { return mk(sql, next); },
    async first() {
      const stmt = sqlite.prepare(sql);
      return stmt.get(...params) ?? null;
    },
    async all() {
      const stmt = sqlite.prepare(sql);
      return { results: stmt.all(...params) };
    },
    async run() {
      const stmt = sqlite.prepare(sql);
      const info = stmt.run(...params);
      return { meta: { changes: Number(info.changes ?? 0) } };
    },
  });
  return {
    prepare: (sql) => mk(sql),
    async batch(list) {
      const out = [];
      sqlite.exec('BEGIN');
      try {
        for (const item of list) {
          if (/^\s*SELECT\b/i.test(item.sql)) out.push(await item.all());
          else out.push(await item.run());
        }
        sqlite.exec('COMMIT');
        return out;
      } catch (e) {
        sqlite.exec('ROLLBACK');
        throw e;
      }
    },
  };
}

let sqlite, env, turn = 0;
const phone = () => randomBytes(16).toString('hex');
const call = (path, body, { method = 'POST', type = 'application/json', origin, ip = `10.0.${++turn}.1`, raw } = {}) => {
  const headers = { 'cf-connecting-ip': ip };
  if (method === 'POST') headers['content-type'] = type;
  if (origin) headers.origin = origin;
  return worker.fetch(new Request('https://votes.test/' + path, {
    method,
    headers,
    body: method === 'POST' ? (raw ?? JSON.stringify(body)) : undefined,
  }), env);
};

beforeEach(() => {
  sqlite = new DatabaseSync(':memory:');
  // Running schema.sql twice confirms idempotency for votes/cloudflare.sh.
  for (const pass of [0, 1]) {
    for (const s of statements(schema)) sqlite.exec(s);
  }
  env = { DB: makeD1(sqlite) };
});

test('accepts tags + note, tags-only, and note-only feedback without storing raw phone or IP', async () => {
  const p = phone();
  const r1 = await call('feedback', {
    phone: p,
    feedback: {
      kind: 'book',
      target: 'croc',
      tags: ['wrong_word', 'like'],
      note: '  Great story, small typo on page 2.  ',
      phase: 2,
      spectrum: 1,
      app: 'hi',
      surface: 'android',
    },
  }, { origin: 'https://guftagu-web.trogdor30001.workers.dev', ip: '203.0.113.55' });
  assert.equal(r1.status, 200);
  assert.deepEqual(await r1.json(), { saved: true });
  assert.equal(r1.headers.get('access-control-allow-origin'), 'https://guftagu-web.trogdor30001.workers.dev');

  assert.equal((await call('feedback', { phone: p, feedback: { kind: 'clip', target: 'dar', tags: ['audio'] } })).status, 200);
  assert.equal((await call('feedback', { phone: p, feedback: { kind: 'app', target: 'progress', note: 'Love the slider!' } })).status, 200);

  const rows = sqlite.prepare('SELECT * FROM feedback ORDER BY id').all();
  assert.equal(rows.length, 3);
  assert.equal(rows[0].note, 'Great story, small typo on page 2.');
  assert.equal(rows[0].tags, '["wrong_word","like"]');
  assert.equal(rows[0].phase, 2);
  assert.equal(rows[0].spectrum, 1);
  assert.equal(rows[0].app, 'hi');
  assert.equal(rows[0].surface, 'android');
  const dump = JSON.stringify(rows);
  assert.ok(!dump.includes(p) && !dump.includes('203.0.113'));
  assert.match(rows[0].phone, /^[0-9a-f]{64}$/);
});

test('rejects private targets, empty payloads, oversized notes, and unknown fields/values', async () => {
  const p = phone();
  for (const bad of [
    {},
    { phone: p },
    { phone: p, feedback: { kind: 'clip', target: 'private_123_abc', tags: ['audio'] } },
    { phone: p, feedback: { kind: 'clip', target: 'foo/private_bar', note: 'hi' } },
    { phone: p, feedback: { kind: 'story', target: 'user_my_story', tags: ['wrong_word'] } },
    { phone: p, feedback: { kind: 'clip', target: 'dar', tags: [], note: '   ' } },
    { phone: p, feedback: { kind: 'clip', target: 'dar', note: 'x'.repeat(1001) } },
    { phone: p, feedback: { kind: 'bogus', target: 'dar', tags: ['audio'] } },
    { phone: p, feedback: { kind: 'clip', target: 'dar', tags: ['nope'] } },
    { phone: p, feedback: { kind: 'clip', target: 'dar', tags: ['audio', 'audio'] } },
    { phone: p, feedback: { kind: 'clip', target: 'dar', tags: ['audio', 'like', 'idea', 'broken', 'too_hard'] } },
    { phone: p, feedback: { kind: 'clip', target: 'dar\nline', tags: ['audio'] } },
    { phone: p, feedback: { kind: 'clip', target: 'dar', tags: ['audio'], phase: 7 } },
    { phone: p, feedback: { kind: 'clip', target: 'dar', tags: ['audio'], spectrum: 5 } },
    { phone: p, feedback: { kind: 'clip', target: 'dar', tags: ['audio'], extra: 1 } },
  ]) {
    assert.equal((await call('feedback', bad)).status, 400, JSON.stringify(bad).slice(0, 120));
  }
  assert.equal((await call('feedback', { phone: p, feedback: { kind: 'clip', target: 'dar', note: 'hi' } }, { type: 'text/plain' })).status, 415);
  assert.equal(sqlite.prepare('SELECT COUNT(*) AS n FROM feedback').get().n, 0);
});

test('enforces narrow CORS only on /feedback and /delete, not /votes', async () => {
  const pre = await call('feedback', null, { method: 'OPTIONS', origin: 'https://guftagu-web.trogdor30001.workers.dev' });
  assert.equal(pre.status, 204);
  assert.equal(pre.headers.get('access-control-allow-origin'), 'https://guftagu-web.trogdor30001.workers.dev');

  const localPre = await call('delete', null, { method: 'OPTIONS', origin: 'http://localhost:8788' });
  assert.equal(localPre.status, 204);
  assert.equal(localPre.headers.get('access-control-allow-origin'), 'http://localhost:8788');

  const homePre = await call('feedback', null, { method: 'OPTIONS', origin: 'https://guftagu.org' });
  assert.equal(homePre.status, 204);
  assert.equal(homePre.headers.get('access-control-allow-origin'), 'https://guftagu.org');
  for (const origin of ['http://guftagu.org', 'https://guftagu.org.evil.example', 'https://guftaguxorg']) {
    assert.equal((await call('feedback', null, { method: 'OPTIONS', origin })).headers.get('access-control-allow-origin'), null);
  }

  const evilPre = await call('feedback', null, { method: 'OPTIONS', origin: 'https://evil.example' });
  assert.equal(evilPre.headers.get('access-control-allow-origin'), null);

  const votesRes = await call('votes', null, { method: 'OPTIONS', origin: 'https://guftagu-web.trogdor30001.workers.dev' });
  assert.equal(votesRes.status, 405);
  assert.equal(votesRes.headers.get('access-control-allow-origin'), null);
});

test('enforces daily limits and deletes feedback, reporters, and signals only for the requesting phone', async () => {
  const a = phone(), b = phone();
  await call('feedback', { phone: a, feedback: { kind: 'clip', target: 'dar', note: 'one' } });
  await call('feedback', { phone: b, feedback: { kind: 'clip', target: 'dar', note: 'two' } });
  for (let i = 0; i < 19; i++) {
    assert.equal((await call('feedback', { phone: a, feedback: { kind: 'clip', target: 'dar', note: `m${i}` } })).status, 200);
  }
  assert.equal((await call('feedback', { phone: a, feedback: { kind: 'clip', target: 'dar', note: 'over' } })).status, 429);
  assert.equal(sqlite.prepare('SELECT COUNT(*) AS n FROM feedback_signals').get().n, 21);
  assert.equal(sqlite.prepare('SELECT COUNT(*) AS n FROM feedback_reporters').get().n, 2);

  const del = await call('delete', { phone: a }, { origin: 'https://guftagu-web.trogdor30001.workers.dev' });
  assert.equal(del.status, 200);
  assert.equal(del.headers.get('access-control-allow-origin'), 'https://guftagu-web.trogdor30001.workers.dev');
  const left = sqlite.prepare('SELECT note FROM feedback').all();
  assert.deepEqual(left.map((r) => r.note), ['two']);
  assert.equal(sqlite.prepare('SELECT COUNT(*) AS n FROM feedback_signals').get().n, 1);
  assert.equal(sqlite.prepare('SELECT COUNT(*) AS n FROM feedback_reporters').get().n, 1);

  const day = Math.floor(Date.now() / 86400000);
  sqlite.prepare('INSERT OR REPLACE INTO feedback_days (day, count) VALUES (?, 500)').run(day);
  assert.equal((await call('feedback', { phone: b, feedback: { kind: 'clip', target: 'dar', note: 'full' } })).status, 503);
});

test('GET /triage requires TRIAGE_TOKEN, returns ephemeral aliases, collapses same-IP cohorts, and tracks aged devices', async () => {
  const a = phone(), b = phone(), c = phone();
  await call('feedback', { phone: a, feedback: { kind: 'book', target: 'croc', tags: ['wrong_word'], note: 'Typo A' } }, { ip: '198.51.100.10' });
  await call('feedback', { phone: b, feedback: { kind: 'book', target: 'croc', tags: ['wrong_word'], note: 'Typo B' } }, { ip: '198.51.100.10' });
  await call('feedback', { phone: c, feedback: { kind: 'book', target: 'croc', tags: ['wrong_word'], note: 'Typo C' } }, { ip: '203.0.113.20' });
  // Age reporter c back by 2 days.
  sqlite.prepare('UPDATE feedback_reporters SET first = first - 2 WHERE phone = (SELECT phone FROM feedback WHERE note = ?)').run('Typo C');

  const triageCall = (token, origin) => worker.fetch(new Request('https://votes.test/triage?days=30', {
    method: 'GET',
    headers: {
      ...(token ? { authorization: `Bearer ${token}` } : {}),
      ...(origin ? { origin } : {}),
    },
  }), env);

  // Disabled when TRIAGE_TOKEN is unset.
  assert.equal((await triageCall('anything-long-enough-12345')).status, 404);

  env.TRIAGE_TOKEN = 'test-triage-secret-token-2026';
  env.COHORT_SALT = 'test-cohort-salt';
  assert.equal((await triageCall('')).status, 401);
  assert.equal((await triageCall('wrong-token')).status, 401);

  const ok = await triageCall('test-triage-secret-token-2026', 'https://guftagu-web.trogdor30001.workers.dev');
  assert.equal(ok.status, 200);
  assert.equal(ok.headers.get('access-control-allow-origin'), null);
  const raw = await ok.text();
  assert.ok(!raw.includes(a) && !raw.includes(b) && !raw.includes(c));
  assert.ok(!raw.includes('198.51.100') && !raw.includes('203.0.113'));
  assert.ok(!/[0-9a-f]{64}/.test(raw), 'must never leak 64-hex hashes');

  const data = JSON.parse(raw);
  assert.equal(data.format, 1);
  assert.equal(data.events.length, 3);
  const byNote = Object.fromEntries(data.events.map((e) => [e.note, e]));
  assert.match(byNote['Typo A'].reporter, /^r-\d+$/);
  assert.match(byNote['Typo A'].cohort, /^c-\d+$/);
  assert.equal(byNote['Typo A'].cohort, byNote['Typo B'].cohort, 'same IP same day must collapse to one cohort');
  assert.notEqual(byNote['Typo A'].cohort, byNote['Typo C'].cohort, 'different IP gets distinct cohort');
  assert.equal(byNote['Typo A'].aged, false);
  assert.equal(byNote['Typo C'].aged, true);
});
