// Votes on the activities: keep, improve or drop. Node's own SQLite stands in for D1, as in feedback.test.js.
import { beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { randomBytes } from 'node:crypto';
import { DatabaseSync } from 'node:sqlite';
import worker from '../src/index.js';

const schema = readFileSync(new URL('../schema.sql', import.meta.url), 'utf8');
function d1(db) {
  const make = (sql, params = []) => ({
    sql, bind: (...p) => make(sql, p),
    first: async () => db.prepare(sql).get(...params) ?? null,
    all: async () => ({ results: db.prepare(sql).all(...params) }),
    run: async () => ({ meta: { changes: Number(db.prepare(sql).run(...params).changes) } }),
  });
  return { prepare: (sql) => make(sql), batch: async (list) => { const out = []; for (const s of list) out.push(/^\s*SELECT/i.test(s.sql) ? await s.all() : await s.run()); return out; } };
}

let db, env;
const A = 'P1-10:yesno', B = 'P1-24:market:two', phone = () => randomBytes(16).toString('hex');
const call = (path, body, origin) => worker.fetch(new Request('https://votes.test/' + path, {
  method: body ? 'POST' : 'GET', headers: { 'cf-connecting-ip': '10.0.0.1', ...(body && { 'content-type': 'application/json' }), ...(origin && { origin }) }, body: body && JSON.stringify(body),
}), env);
const vote = (p, ...activities) => call('activities', { phone: p, activities });
/** The totals as they are now, not as they were kept. */
const totals = async () => { db.exec('DELETE FROM activity_totals'); return (await (await call('activities')).json()).activities; };
const yesterday = () => db.exec('UPDATE feedback_reporters SET first = first - 1');

beforeEach(() => { db = new DatabaseSync(':memory:'); db.exec(schema); db.exec(schema); env = { DB: d1(db) }; });

test('each person has one vote on an activity, which a later one replaces and an empty one takes back', async () => {
  const p = phone(), q = phone();
  assert.deepEqual(await (await vote(p, { id: A, vote: 'improve', why: ['confusing', 'too_long'], done: 2 }, { id: B, vote: 'keep' })).json(), { saved: 2 });
  await vote(q, { id: A, vote: 'drop', why: ['confusing'] });
  assert.deepEqual(await totals(), {
    [A]: { keep: 0, improve: 1, drop: 1, tried: 1, why: { confusing: 2, too_long: 1 }, advice: null },
    [B]: { keep: 1, improve: 0, drop: 0, tried: 0, why: {}, advice: null },
  });
  await vote(p, { id: A, vote: 'keep', done: 9 }); await vote(q, { id: A });
  assert.deepEqual((await totals())[A], { keep: 1, improve: 0, drop: 0, tried: 1, why: {}, advice: null });
});

test('the totals suggest something only after five people, none of them new today', async () => {
  const many = async (votes) => { db.exec('DELETE FROM activity_votes'); for (const v of votes) await vote(phone(), { id: A, vote: v }); };
  await many(['drop', 'drop', 'drop', 'drop', 'drop']); assert.equal((await totals())[A].advice, null, 'a burst of new ones');
  yesterday(); assert.equal((await totals())[A].advice, 'drop');
  for (const [votes, advice] of [[['drop', 'drop', 'drop', 'drop'], null], [['drop', 'drop', 'improve', 'keep', 'keep'], 'improve'], [['drop', 'improve', 'keep', 'keep', 'keep'], 'keep'], [['drop', 'drop', 'drop', 'keep', 'keep'], 'drop']]) {
    await many(votes); yesterday(); assert.equal((await totals())[A].advice, advice, votes.join());
  }
});

test('what is malformed is refused whole', async () => {
  const p = phone();
  for (const a of [{ id: 'yesno', vote: 'keep' }, { id: 'P1-10:private story!', vote: 'keep' }, { id: A, vote: 'love' }, { id: A, why: ['dull'] }, { id: A, vote: 'keep', why: ['dull'] }, { id: A, vote: 'drop', why: ['rude'] },
    { id: A, vote: 'drop', why: ['dull', 'dull'] }, { id: A, vote: 'keep', done: 10 }, { id: A, vote: 'keep', note: 'hello' }, null]) assert.equal((await vote(p, { id: B, vote: 'keep' }, a)).status, 400, JSON.stringify(a));
  assert.equal((await vote(p, { id: A, vote: 'keep' }, { id: A, vote: 'drop' })).status, 400); assert.equal((await vote(p)).status, 400); assert.equal((await vote('me', { id: A, vote: 'keep' })).status, 400);
  assert.deepEqual(await totals(), {});
});

test('a day has its limits, and deleting takes every vote of that person', async () => {
  const p = phone(), q = phone(), fifty = Array.from({ length: 50 }, (_, i) => ({ id: `P1-01:a${i}`, vote: 'keep' }));
  for (let i = 0; i < 6; i++) assert.equal((await vote(p, ...fifty)).status, 200);
  assert.equal((await vote(p, { id: A, vote: 'keep' })).status, 429);
  await vote(q, { id: A, vote: 'keep' });
  assert.equal((await call('delete', { phone: p })).status, 200);
  assert.deepEqual(Object.keys(await totals()), [A]);
  db.exec('UPDATE activity_days SET count = 3000'); assert.equal((await vote(q, { id: B, vote: 'keep' })).status, 503);
});

test('our own pages may read and vote, and no raw number is kept', async () => {
  const p = phone(), r = await call('activities', { phone: p, activities: [{ id: A, vote: 'keep' }] }, 'https://guftagu.org');
  assert.equal(r.headers.get('access-control-allow-origin'), 'https://guftagu.org'); assert.equal((await call('activities', null, 'https://guftagu.org')).headers.get('access-control-allow-origin'), 'https://guftagu.org');
  assert.equal((await call('activities', null, 'https://elsewhere.example')).headers.get('access-control-allow-origin'), null);
  assert.ok(!JSON.stringify(db.prepare('SELECT * FROM activity_votes').all()).includes(p));
});
