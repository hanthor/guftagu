// Whether the scale of difficulty finds what made-up learners really find hard: npm test
import { after, before, beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createTestHarness } from 'wrangler';
import { fit } from '../src/scale.js';

const statements = (f) => readFileSync(new URL('../' + f, import.meta.url), 'utf8').replace(/^--.*$/gm, '').split(/;\s*$/m).map((s) => s.trim()).filter(Boolean);
let server, db, all;
before(async () => {
  server = createTestHarness({ workers: [{ configPath: new URL('../wrangler.jsonc', import.meta.url) }] }); await server.listen();
  db = (await server.getWorker().getEnv()).DB;
  for (const f of ['schema.sql', 'known.sql']) await db.batch(statements(f).map((s) => db.prepare(s)));
  all = (await db.prepare('SELECT recording AS id, start FROM measured ORDER BY id').all()).results;
});
after(() => server.close());
beforeEach(() => db.batch(['votes', 'phones', 'summary', 'fitted', 'wishes'].map((t) => db.prepare(`DELETE FROM ${t}`))));

/** The same made-up numbers each time. */
function dice(seed) { const next = () => { seed = (seed * 1664525 + 1013904223) >>> 0; return seed / 2 ** 32; }; next(); return { next, normal: () => Math.sqrt(-2 * Math.log(1 - next())) * Math.cos(2 * Math.PI * next()) }; }
const chance = (d) => 1 / (1 + Math.exp(-d));
const LEVELS = [800, 1500, 2600, 5000].map((w) => 2 * Math.log(w / 1000));
const put = async (rows) => { for (let i = 0; i < rows.length; i += 2000) await db.prepare(`INSERT INTO votes (phone, recording, felt, right, asked, done, plays, level, day) SELECT ${[0, 1, 2, 3, 4].map((n) => `json_extract(value, '$[${n}]')`).join(', ')}, 1, json_extract(value, '$[5]'), json_extract(value, '$[6]'), 1 FROM json_each(?)`).bind(JSON.stringify(rows.slice(i, i + 2000))).run(); };
const join = (phones) => db.batch(phones.map((p) => db.prepare('INSERT INTO phones VALUES (?, 1, 1, 1)').bind(p)));
const found = async () => Object.fromEntries((await db.batch(fit(db, 10, 3))).at(-3).results.map((r) => [r.recording, r]));
const like = (a, b) => { const m = (x) => x.reduce((s, y) => s + y, 0) / x.length, p = m(a), q = m(b); return a.reduce((s, x, i) => s + (x - p) * (b[i] - q), 0) / Math.sqrt(a.reduce((s, x) => s + (x - p) ** 2, 0) * b.reduce((s, x) => s + (x - q) ** 2, 0)); };

/** People who hear mostly what suits them, as the app arranges it, and answer by the gap between them and what the recording is really like. */
async function live({ people, each, clips, seed = 7 }) {
  const { next, normal } = dice(seed); const some = all.filter((_, i) => i % Math.floor(all.length / clips) === 0).slice(0, clips).map((c) => ({ ...c, real: c.start + 0.8 * normal() })); const rows = [], phones = [], able = {};
  for (let p = 0; p < people; p++) {
    const id = `p${p}`, level = 1 + Math.floor(next() * 4), at = able[id] = LEVELS[level - 1] + normal(); phones.push(id);
    const near = some.map((c) => [Math.abs(c.start - at) + 2 * next(), c]).sort((a, b) => a[0] - b[0]).slice(0, each);
    for (const [, c] of near) { const d = at - c.real, w = [1, Math.exp(d + 1), Math.exp(2 * d)], r = next() * (w[0] + w[1] + w[2]); const felt = r < w[0] ? 'hard' : r < w[0] + w[1] ? 'right' : 'easy'; const right = (next() < chance(d + 1.5)) + (next() < chance(d + 1.5)); rows.push([id, c.id, felt, right, 2, next() < chance(0.4 * d + 1) ? 1 : 4, level]); }
  }
  await join(phones); await put(rows); return { some, rows };
}

test('every recording has been measured, on a sensible scale', async () => {
  assert.equal(all.length, (await db.prepare('SELECT COUNT(*) AS n FROM recordings').first()).n);
  const s = all.map((c) => c.start).sort((a, b) => a - b), middle = s[s.length >> 1]; assert.ok(s[0] > -10 && s.at(-1) < 6 && middle > 0 && middle < 4, `${s[0]} ${middle} ${s.at(-1)}`);
});

test('a strong learner who struggles says more than a struggling one, and the other way round', async () => {
  // Four strong and four weak people, each judged by thirty recordings; then one recording each that goes against the grain.
  const strong = [1, 2, 3, 4].map((i) => `s${i}`), weak = [1, 2, 3, 4].map((i) => `w${i}`); await join([...strong, ...weak]);
  const middling = all.filter((c) => c.start > 1.5 && c.start < 2); const base = middling.slice(0, 30), [a, b, c, d] = middling.slice(30);
  await put([...strong.flatMap((p) => base.map((x) => [p, x.id, 'easy', 2, 2, 1, 3])), ...weak.flatMap((p) => base.map((x) => [p, x.id, 'hard', 0, 2, 4, 3])),
    ...strong.flatMap((p) => [[p, a.id, 'hard', 0, 2, 4, 3], [p, b.id, 'easy', 2, 2, 1, 3]]), ...weak.flatMap((p) => [[p, c.id, 'easy', 2, 2, 1, 3], [p, d.id, 'hard', 0, 2, 4, 3]])]);
  const f = await found(); const m = (x) => f[x.id].moved;
  assert.ok(m(a) > 1, `strong people found it hard: ${m(a)}`); assert.ok(m(c) < -1, `weak people found it easy: ${m(c)}`);
  assert.ok(Math.abs(m(b)) < 0.6 && Math.abs(m(d)) < 0.6, `as expected of them: ${m(b)} ${m(d)}`); assert.ok(m(a) > m(d) + 0.6 && m(c) < m(b) - 0.6);
});

test('finds the real difficulty better than the measure alone, and better than counting who found it hard', async (t) => {
  for (const [people, each] of [[30, 20], [150, 40], [400, 40]]) {
    await db.batch(['votes', 'phones'].map((x) => db.prepare(`DELETE FROM ${x}`)));
    const { some, rows } = await live({ people, each, clips: 200 }); const began = Date.now(); const f = await found(); const took = Date.now() - began;
    const seen = some.filter((c) => f[c.id]); const off = (guess) => Math.sqrt(seen.reduce((s, c) => s + (guess(c) - c.real) ** 2, 0) / seen.length);
    const share = Object.fromEntries(seen.map((c) => { const v = rows.filter((r) => r[1] === c.id); return [c.id, v.reduce((s, r) => s + ({ hard: 1, right: 0, easy: -1 })[r[2]], 0) / v.length]; }));
    const moved = like(seen.map((c) => c.real - c.start), seen.map((c) => f[c.id].moved)), count = like(seen.map((c) => c.real - c.start), seen.map((c) => share[c.id]));
    const before = off((c) => c.start), now = off((c) => c.start + f[c.id].moved);
    t.diagnostic(`${people} people, ${each} each, ${seen.length} recordings: off by ${before.toFixed(2)} measured, ${now.toFixed(2)} with answers; agrees with the truth ${moved.toFixed(2)}, counting alone ${count.toFixed(2)}; ${took} ms`);
    assert.ok(now < before && moved > count, 'better'); if (people >= 150) assert.ok(now < before * 0.65, `${now} of ${before}`);
  }
});

test('wanting to hear it again counts as a sign of difficulty, but a small one', async () => {
  await live({ people: 40, each: 20, clips: 60 }); const before = await found(); const [id] = Object.entries(before).sort((a, b) => b[1].n - a[1].n)[0];
  await db.prepare('INSERT INTO wishes SELECT phone, recording, 2 FROM votes WHERE recording = ?').bind(id).run(); const more = (await found())[id].moved;
  await db.prepare('UPDATE wishes SET again = 0').run(); const less = (await found())[id].moved; assert.ok(more > before[id].moved && less < before[id].moved && more - less < 1, `${less} ${before[id].moved} ${more}`);
});

test('answers at random look odd, and a few votes move little', async () => {
  const { next } = dice(3); await live({ people: 60, each: 30, clips: 60 }); const used = new Set(Object.keys(await found())); const [x, y] = all.filter((c) => !used.has(c.id) && c.start > 1 && c.start < 2);
  const people = Array.from({ length: 60 }, (_, i) => `p${i}`); const at = Object.fromEntries((await db.prepare("SELECT phone, AVG((felt = 'easy') - (felt = 'hard')) AS s FROM votes GROUP BY phone").all()).results.map((r) => [r.phone, r.s]));
  // Those who do well elsewhere fail here, and the others don't.
  const order = [...people].sort((a, b) => at[a] - at[b]); await put(order.map((p, i) => [p, x.id, i < 30 ? 'easy' : 'hard', 1, 2, 1, 2]));
  await put(people.slice(0, 3).map((p) => [p, y.id, next() < 0.5 ? 'hard' : 'right', 1, 2, 1, 2]));
  const f = await found(); assert.ok(f[x.id].odd > 1.8, `odd ${f[x.id].odd}`); assert.ok(Object.values(f).filter((r) => r.rated >= 8 && r.odd > 1.8).length <= 3); assert.ok(Math.abs(f[y.id].moved) < 1);
});

test('a recording whose answers do not follow ability keeps its measured difficulty', async () => {
  await live({ people: 60, each: 30, clips: 60 }); const used = new Set(Object.keys(await found())); const x = all.find((c) => !used.has(c.id) && c.start > 1 && c.start < 2);
  const order = (await db.prepare("SELECT phone FROM votes GROUP BY phone ORDER BY AVG((felt = 'easy') - (felt = 'hard'))").all()).results.map((r) => r.phone);
  // Those who do well elsewhere fail here, and the others don't; more say hard than easy, so counted as usual it would move.
  await put(order.map((p, i) => [p, x.id, i < 20 ? 'easy' : 'hard', 1, 2, 1, 2]));
  const fitted = (await found())[x.id]; assert.ok(fitted.odd > 1.8 && Math.abs(fitted.moved) > 0.1, `odd ${fitted.odd}, moved ${fitted.moved}`);
  const { hard } = await (await server.fetch('https://votes.test/summary', { headers: { 'cf-connecting-ip': '10.0.0.2' } })).json();
  assert.deepEqual(hard[x.id], [0, 60]); assert.ok(Object.values(hard).some(([m]) => m !== 0), 'the others still move');
});

const published = async () => (await (await server.fetch('https://votes.test/summary', { headers: { 'cf-connecting-ip': '10.0.0.3' } })).json()).hard;

test('a few ratings among many answered questions do not make a recording odd', async () => {
  const people = Array.from({ length: 20 }, (_, i) => `q${i}`); await join(people); const x = all.find((c) => c.start > 1 && c.start < 2);
  // Strong learners all miss both questions, and only one, or three, say how it felt, against the rest.
  for (const rated of [1, 3]) {
    await db.batch(['votes', 'summary', 'fitted'].map((t) => db.prepare(`DELETE FROM ${t}`)));
    await put(people.map((p, i) => [p, x.id, i < rated ? 'easy' : null, 0, 2, 1, 4]));
    const fitted = (await found())[x.id]; assert.ok(fitted.moved > 1 && fitted.rated === rated, `rated ${fitted.rated}, moved ${fitted.moved}`);
    assert.deepEqual((await published())[x.id], [Math.round(fitted.moved * 100), 20]);
  }
});

test('one surprising rating among many that agree does not make a recording odd', async () => {
  const mid = all.filter((c) => c.start > 1.5 && c.start < 2); const base = mid.slice(0, 30), x = mid[30];
  for (const k of [8, 12]) {
    await db.batch(['votes', 'phones', 'summary', 'fitted'].map((t) => db.prepare(`DELETE FROM ${t}`)));
    const people = Array.from({ length: k }, (_, i) => `q${i}`); await join(people);
    // All find thirty others easy, so they are known to be strong; then all but one find this one easy too.
    await put(people.flatMap((p) => base.map((c) => [p, c.id, 'easy', 2, 2, 1, 3])));
    await put(people.map((p, i) => [p, x.id, i ? 'easy' : 'hard', 2, 2, 1, 3]));
    const fitted = (await found())[x.id]; assert.ok(Math.abs(fitted.moved) > 0.05, `moved ${fitted.moved}`);
    assert.deepEqual((await published())[x.id], [Math.round(fitted.moved * 100), k]);
  }
});

test('nothing about a learner is left behind, new phones wait a day, and the totals carry the result', async () => {
  await live({ people: 20, each: 10, clips: 20 }); const get = async () => (await (await server.fetch('https://votes.test/summary', { headers: { 'cf-connecting-ip': '10.0.0.1' } })).json());
  const { hard, format } = await get(); assert.equal(format, 1); assert.ok(Object.keys(hard).length > 10); assert.ok(Object.values(hard).every(([m, n]) => Number.isInteger(m) && n >= 3));
  for (const t of ['able', 'scale']) assert.equal((await db.prepare(`SELECT COUNT(*) AS n FROM ${t}`).first()).n, 0);
  await db.batch(['DELETE FROM summary', 'DELETE FROM fitted', 'UPDATE phones SET first = 9999999'].map((s) => db.prepare(s))); assert.deepEqual((await get()).hard, {});
});
