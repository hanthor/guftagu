// Runs the Worker, as wrangler.jsonc sets it up, in Cloudflare's own runtime with a local D1: npm test
import { after, before, beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { randomBytes } from 'node:crypto';
import { createTestHarness } from 'wrangler';

const file = (f) => readFileSync(new URL('../' + f, import.meta.url), 'utf8');
const config = JSON.parse(file('wrangler.jsonc').replace(/^\s*\/\/.*$/gm, ''));
const statements = (sql) => sql.replace(/^--.*$/gm, '').split(/;\s*$/m).map((s) => s.trim()).filter(Boolean);
let server, db, ids, turn = 0;

before(async () => {
  server = createTestHarness({ workers: [{ configPath: new URL('../wrangler.jsonc', import.meta.url) }] });
  await server.listen();
  db = (await server.getWorker().getEnv()).DB;
  for (const f of ['schema.sql', 'known.sql', 'schema.sql', 'known.sql']) await db.batch(statements(file(f)).map((s) => db.prepare(s)));
  ids = (await db.prepare('SELECT id FROM recordings WHERE built = 0 ORDER BY id').all()).results.map((r) => r.id);
});
after(() => server.close());
beforeEach(async () => { await db.batch(['votes', 'phones', 'days', 'summary', 'checked', 'fitted', 'wishes', 'feedback', 'feedback_days', 'feedback_reporters', 'feedback_signals', 'activity_votes', 'activity_days', 'activity_totals'].map((t) => db.prepare(`DELETE FROM ${t}`))); });

const phone = () => randomBytes(16).toString('hex');
/** Each call comes from a network of its own unless told otherwise. */
const call = (path, body, { ip = `10.${++turn >> 8}.${turn & 255}.1`, method = 'POST', type = 'application/json', raw } = {}) =>
  server.fetch('https://votes.test/' + path, { method, headers: { 'cf-connecting-ip': ip, ...(method === 'POST' ? { 'content-type': type } : {}) }, body: method === 'POST' ? raw ?? JSON.stringify(body) : undefined });
const vote = (id, more = {}) => ({ id, right: 1, asked: 3, done: true, plays: 1, level: 2, ...more });
const send = async (p, votes, status = 200) => { const r = await call('votes', { phone: p, votes }); assert.equal(r.status, status, await r.clone().text()); return r.json(); };
const fresh = async () => { await db.prepare('DELETE FROM summary').run(); const r = await call('summary', null, { method: 'GET' }); assert.equal(r.status, 200); return r.json(); };
/** As if everything so far had come in yesterday. */
const nextDay = () => db.batch(['UPDATE phones SET first = first - 1, day = day - 1', 'UPDATE days SET day = day - 1'].map((s) => db.prepare(s)));
const rows = async (t) => (await db.prepare(`SELECT COUNT(*) AS n FROM ${t}`).first()).n;

test('the known recordings are the published ones and the app\'s own', async () => {
  assert.equal(await rows('recordings'), file('known.sql').match(/^\('[^']+', [01]\)/gm).length); assert.ok(ids.length > 1000);
  assert.equal((await db.prepare('SELECT COUNT(*) AS n FROM recordings WHERE built = 1').first()).n, 14);
});

test('one current vote for each phone and recording, and only for known ones', async () => {
  const p = phone();
  assert.deepEqual(await send(p, [vote(ids[0], { felt: 'hard' }), vote('nobody-knows'), vote(ids[1], { fault: 'cut', done: false })]), { saved: 2 });
  await send(p, [vote(ids[0], { felt: 'easy', sounded: 'talking' })]);
  const got = (await db.prepare('SELECT * FROM votes WHERE recording = ?').bind(ids[0]).all()).results;
  assert.equal(got.length, 1); assert.equal(got[0].felt, 'easy'); assert.equal(got[0].sounded, 'talking');
  assert.deepEqual(await send(p, [{ id: ids[0] }]), { saved: 0 }); assert.equal(await rows('votes'), 1, 'taken back');
});

test('the random number and the address are never stored', async () => {
  const p = phone(); await call('votes', { phone: p, votes: [vote(ids[0])] }, { ip: '203.0.113.77' });
  const all = JSON.stringify(await Promise.all(['votes', 'phones', 'days', 'summary'].map(async (t) => (await db.prepare(`SELECT * FROM ${t}`).all()).results)));
  assert.ok(!all.includes(p) && !all.includes('203.0.113')); assert.match(all, /"phone":"[0-9a-f]{64}"/);
  assert.equal(config.observability.logs.invocation_logs, false); assert.equal(config.observability.traces.enabled, false);
});

test('anything out of shape is refused whole', async () => {
  const p = phone(), v = vote(ids[0]);
  for (const bad of [null, [], 'x', {}, { phone: p }, { phone: p, votes: [] }, { phone: 'x', votes: [v] }, { phone: p.toUpperCase().replace(/\d/g, 'A'), votes: [v] }, { phone: p, votes: [v], more: 1 }, { phone: p, votes: [v, v] },
    { phone: p, votes: Array.from({ length: 51 }, (_, i) => vote(ids[i])) }, ...[{ felt: 'great' }, { sounded: null }, { fault: 'x' }, { right: 4 }, { right: -1 }, { plays: 10 }, { plays: 1.5 }, { level: '2' }, { level: 5 }, { done: 1 }, { note: 'hello' }, { id: "x' OR 1=1" }, { id: 7 }].map((m) => ({ phone: p, votes: [{ ...v, ...m }] })),
    { phone: p, votes: [{ id: ids[0], felt: 'easy' }] }]) assert.equal((await call('votes', bad)).status, 400, JSON.stringify(bad)?.slice(0, 150));
  assert.equal((await call('votes', null, { raw: '{' })).status, 400);
  assert.equal((await call('votes', null, { raw: ' '.repeat(20000) })).status, 413);
  assert.equal((await call('votes', { phone: p, votes: [v] }, { type: 'text/plain' })).status, 415, 'a web page can\'t send this without asking first');
  assert.equal((await call('votes', null, { method: 'GET' })).status, 405); assert.equal((await call('admin', {})).status, 404);
  assert.equal(await rows('votes') + await rows('phones'), 0);
});

test('what the app sends is taken as it is', async () => {
  // The same text as in QualityTest.kt, with a published recording.
  const raw = `{"phone":"${phone()}","votes":[{"id":"${ids[0]}","felt":"easy","sounded":"talking","right":2,"asked":3,"done":true,"plays":2,"level":3},{"id":"${ids[1]}"}]}`;
  const r = await call('votes', null, { raw, type: 'application/json; charset=utf-8' }); assert.equal(r.status, 200); assert.deepEqual(await r.json(), { saved: 1 });
});

test('a full batch fits', async () => {
  const votes = ids.slice(0, 50).map((id) => vote(id, { felt: 'right', sounded: 'talking', fault: 'unsuitable' }));
  assert.ok(JSON.stringify({ phone: phone(), votes }).length < 16384); assert.deepEqual(await send(phone(), votes), { saved: 50 });
});

test('three phones with the same reason set a recording aside, from the next day, until the owner has listened', async () => {
  const [a, b, c, d] = [phone(), phone(), phone(), phone()];
  for (const [p, f1, f2] of [[a, 'read', 'cut'], [b, 'read', 'cut'], [c, 'read', 'sound'], [d, 'sound', 'words']]) await send(p, [vote(ids[0], { fault: f1 }), vote(ids[1], { fault: f2 }), vote('dar', { fault: 'sound' })]);
  assert.deepEqual((await fresh()).hidden, [], 'not on the day they first appear');
  await nextDay(); assert.deepEqual((await fresh()).hidden, [ids[0]], 'same reason only, and never the app\'s own');
  await db.prepare("INSERT INTO checked VALUES (?, 'keep'), (?, 'hide')").bind(ids[0], ids[5]).run();
  assert.deepEqual((await fresh()).hidden, [ids[5]], 'the owner decides');
  await db.prepare('DELETE FROM checked').run(); await send(a, [vote(ids[0])]);
  assert.deepEqual((await fresh()).hidden, [], 'one changed their mind');
});

test('a flood of forged phones can set aside only a small share', async () => {
  for (let i = 0; i < 3; i++) { const p = phone(); for (let n = 0; n < 200; n += 50) await send(p, ids.slice(n, n + 50).map((id) => vote(id, { fault: 'sound' }))); }
  await nextDay(); assert.equal((await fresh()).hidden.length, Math.floor((ids.length + 14) / 50), 'one in fifty');
});

test('when to hear it again is kept beside a vote, and goes with it', async () => {
  const p = phone(), wish = async () => (await db.prepare('SELECT recording, again FROM wishes').all()).results;
  await send(p, [vote(ids[0], { felt: 'hard', again: 2 }), vote('nobody-knows', { again: 2 }), vote(ids[1])]); assert.deepEqual(await wish(), [{ recording: ids[0], again: 2 }]);
  await send(p, [vote(ids[0], { felt: 'easy', again: 0 })]); assert.equal((await wish())[0].again, 0); await send(p, [vote(ids[0])]); assert.deepEqual(await wish(), []);
  await send(p, [vote(ids[1], { again: 7 })]); await call('delete', { phone: p }); assert.deepEqual(await wish(), []);
  for (const again of [-1, 31, 1.5, '2', null]) assert.equal((await call('votes', { phone: p, votes: [vote(ids[0], { again })] })).status, 400);
});

test('counts are shown once three have voted, and nothing about anyone', async () => {
  const p = [phone(), phone(), phone()];
  await send(p[0], [vote(ids[0], { sounded: 'talking', felt: 'hard' }), vote(ids[1], { sounded: 'read' })]); await send(p[1], [vote(ids[0], { sounded: 'talking' })]);
  assert.deepEqual((await fresh()).said, {}); await send(p[2], [vote(ids[0], { sounded: 'stiff', felt: 'easy' })]);
  const s = await fresh(); assert.deepEqual(s, { format: 1, hidden: [], said: { [ids[0]]: [2, 1, 0, 1, 0, 1] }, hard: {} });
});

test('the summary is worked out once an hour', async () => {
  await fresh(); for (let i = 0; i < 3; i++) await send(phone(), [vote(ids[0], { sounded: 'talking' })]);
  const get = async () => (await call('summary', null, { method: 'GET' })).json();
  assert.deepEqual((await get()).said, {}); await db.prepare('UPDATE summary SET hour = hour - 1').run(); assert.equal(Object.keys((await get()).said).length, 1);
});

test('deleting removes everything from that phone and nothing else', async () => {
  const [a, b] = [phone(), phone()]; for (const p of [a, b]) await send(p, [vote(ids[0]), vote(ids[1])]);
  assert.deepEqual(await (await call('delete', { phone: a })).json(), { deleted: true }); assert.equal(await rows('votes'), 2); assert.equal(await rows('phones'), 1);
  assert.deepEqual(await (await call('delete', { phone: a })).json(), { deleted: true }, 'the same answer again');
  assert.equal((await call('delete', { phone: (await db.prepare('SELECT id FROM phones').first()).id })).status, 400, 'what is stored is no key');
});

test('limits: one phone, new phones and everything, each day', async () => {
  const p = phone(); await send(p, [vote(ids[0])]);
  await db.prepare('UPDATE phones SET count = 500').run(); await send(p, [vote(ids[0])], 429); await nextDay(); await send(p, [vote(ids[0])]);
  await db.prepare('UPDATE days SET phones = 200').run(); await send(phone(), [vote(ids[0])], 503); await send(p, [vote(ids[1])]);
  await db.prepare('UPDATE days SET votes = 20000').run(); await send(p, [vote(ids[1])], 503); assert.equal((await call('delete', { phone: p })).status, 200, 'deleting always works');
});

test('one network is slowed down, over the whole of its IPv6 block', async () => {
  // The counter starts again on each minute of the clock, so all of this has to fall within one.
  const left = 60000 - (Date.now() % 60000); if (left < 10000) await new Promise((r) => setTimeout(r, left + 100));
  const from = async (ip) => (await call('delete', { phone: phone() }, { ip })).status; const seen = [];
  for (let i = 0; i < 30; i++) seen.push(await from(`2001:db8:1:2::${i.toString(16)}`));
  assert.ok(seen.includes(429)); assert.equal(await from('2001:db8:1:2:aaaa:bbbb:cccc:1'), 429, 'however it is written'); assert.equal(await from('2001:db8:1:3::1'), 200);
});

test('a broken database gives a plain refusal', async () => {
  await db.prepare('ALTER TABLE votes RENAME TO gone').run();
  try { const r = await call('votes', { phone: phone(), votes: [vote(ids[0])] }); assert.equal(r.status, 503); assert.deepEqual(await r.json(), { error: 'Not working just now.' }); assert.equal(await rows('phones'), 0, 'all or nothing'); }
  finally { await db.prepare('ALTER TABLE gone RENAME TO votes').run(); }
});

test('feedback accepts tags and free text, enforces privacy/limits/CORS, and is wiped on delete', async () => {
  const a = phone(), b = phone();
  const ok = await call('feedback', { phone: a, feedback: { kind: 'book', target: 'croc', tags: ['wrong_word', 'like'], note: '  Nice book  ', phase: 2, spectrum: 1, app: 'hi', surface: 'android' } });
  assert.equal(ok.status, 200); assert.deepEqual(await ok.json(), { saved: true });
  assert.equal((await call('feedback', { phone: a, feedback: { kind: 'clip', target: ids[0], tags: ['audio'] } })).status, 200);
  assert.equal((await call('feedback', { phone: b, feedback: { kind: 'app', target: 'progress', note: 'Helpful!' } })).status, 200);
  for (const bad of [{ phone: a, feedback: { kind: 'clip', target: 'private_1', tags: ['audio'] } }, { phone: a, feedback: { kind: 'clip', target: ids[0], note: 'x'.repeat(1001) } }, { phone: a, feedback: { kind: 'clip', target: ids[0], tags: [], note: '' } }, { phone: a, feedback: { kind: 'bad', target: ids[0], tags: ['audio'] } }]) {
    assert.equal((await call('feedback', bad)).status, 400);
  }
  const pre = await server.fetch('https://votes.test/feedback', { method: 'OPTIONS', headers: { origin: 'https://guftagu-web.trogdor30001.workers.dev' } });
  assert.equal(pre.status, 204); assert.equal(pre.headers.get('access-control-allow-origin'), 'https://guftagu-web.trogdor30001.workers.dev');
  await call('delete', { phone: a });
  assert.equal(await rows('feedback'), 1);
  assert.equal((await db.prepare('SELECT note FROM feedback').first()).note, 'Helpful!');
});

test('votes on activities work on the real database, reasons and all', async () => {
  const p = phone(), id = 'P1-10:yesno';
  assert.equal((await call('activities', { phone: p, activities: [{ id, vote: 'drop', why: ['dull', 'too_long'], done: 2 }] })).status, 200);
  assert.deepEqual((await (await call('activities', null, { method: 'GET' })).json()).activities, { [id]: { keep: 0, improve: 0, drop: 1, tried: 1, why: { dull: 1, too_long: 1 }, advice: null } });
  await call('delete', { phone: p }); await db.prepare('DELETE FROM activity_totals').run();
  assert.deepEqual((await (await call('activities', null, { method: 'GET' })).json()).activities, {});
});
