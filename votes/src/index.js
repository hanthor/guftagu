/**
 * Votes on Guftagu's recordings. See README.md for what this protects against and what it can't.
 *
 *   POST /votes    {"phone": 32 hex digits, "votes": [{"id", "felt"?, "sounded"?, "fault"?, "right", "asked", "done", "plays", "level", "again"?}]}
 *   POST /delete   {"phone": 32 hex digits}
 *   GET  /summary  counts for each recording, and the ones set aside
 */

import { fit, ODD } from './scale.js';

const FELT = ['easy', 'right', 'hard'];
const SOUNDED = ['talking', 'stiff', 'read'];
const FAULTS = ['read', 'slow', 'sound', 'words', 'cut', 'unsuitable'];
const NUMBERS = { right: 9, asked: 9, plays: 9, level: 4 };

const MOST_BYTES = 16384;
const MOST_VOTES = 50;
/** Phones that must agree, on the same fault, before a recording is set aside; and that must have said anything before counts are shown. */
const AGREE = 3;
/** However many votes come in, they can't set aside more than one recording in this many. */
const SHARE = 50;
/** A day's limits: votes from one phone, phones never seen before, and votes in all. The last keeps within D1's free plan. */
const PHONE_VOTES = 500, NEW_PHONES = 200, ALL_VOTES = 20000;

const json = (body, status = 200, headers = {}) =>
  new Response(typeof body === 'string' ? body : JSON.stringify(body), { status, headers: { 'content-type': 'application/json', 'x-content-type-options': 'nosniff', ...headers } });
const no = (status, why) => json({ error: why }, status);
class Refused extends Error { constructor(status, why) { super(why); this.status = status; } }

const today = () => Math.floor(Date.now() / 86400000);

/** Reads the request, giving up as soon as it is too long, whatever length it claimed. */
async function read(request) {
  // Asking for JSON also means a web page elsewhere can't make its visitors' browsers vote.
  if ((request.headers.get('content-type') ?? '').split(';')[0].trim().toLowerCase() !== 'application/json') throw new Refused(415, 'Send application/json.');
  const parts = []; let size = 0;
  if (request.body) for await (const part of request.body) {
    size += part.byteLength;
    if (size > MOST_BYTES) throw new Refused(413, 'Too long.');
    parts.push(part);
  }
  const all = new Uint8Array(size); let at = 0;
  for (const p of parts) { all.set(p, at); at += p.byteLength; }
  let body;
  try { body = JSON.parse(new TextDecoder('utf-8', { fatal: true }).decode(all)); } catch { throw new Refused(400, 'Not JSON.'); }
  return body;
}

const plain = (o) => o !== null && typeof o === 'object' && !Array.isArray(o);
function only(o, keys) { if (!plain(o) || Object.keys(o).some((k) => !keys.includes(k))) throw new Refused(400, 'Unknown shape.'); }

function phoneOf(body) {
  if (typeof body.phone !== 'string' || !/^[0-9a-f]{32}$/.test(body.phone)) throw new Refused(400, 'Bad phone.');
  return body.phone;
}

/** One vote, checked in full. One with nothing but an id takes the earlier vote back. */
function voteOf(v) {
  only(v, ['id', 'felt', 'sounded', 'fault', 'done', 'again', ...Object.keys(NUMBERS)]);
  if (typeof v.id !== 'string' || !/^[\w-]{1,64}$/.test(v.id)) throw new Refused(400, 'Bad id.');
  if (Object.keys(v).length === 1) return { id: v.id, gone: true };
  for (const [k, words] of [['felt', FELT], ['sounded', SOUNDED], ['fault', FAULTS]]) if (v[k] !== undefined && !words.includes(v[k])) throw new Refused(400, `Bad ${k}.`);
  for (const [k, most] of Object.entries(NUMBERS)) if (!Number.isInteger(v[k]) || v[k] < 0 || v[k] > most) throw new Refused(400, `Bad ${k}.`);
  if (v.again !== undefined && (!Number.isInteger(v.again) || v.again < 0 || v.again > 30)) throw new Refused(400, 'Bad again.');
  if (typeof v.done !== 'boolean' || v.right > v.asked) throw new Refused(400, 'Bad vote.');
  return v;
}

/** What stands for the phone here, so that the table is no use for deleting or changing anyone's votes. */
async function hash(phone) {
  const d = await crypto.subtle.digest('SHA-256', new TextEncoder().encode('guftagu-votes:' + phone));
  return [...new Uint8Array(d)].map((b) => b.toString(16).padStart(2, '0')).join('');
}

/** The network a request comes from. It is only handed to Cloudflare's own counter, which forgets it, and is never stored or logged here. */
function network(request) {
  const ip = request.headers.get('cf-connecting-ip') ?? '';
  // One household or phone holds a whole /64 of these.
  if (!ip.includes(':')) return ip;
  const [head, tail] = ip.split('::'); const a = head.split(':').filter(Boolean); const b = (tail ?? '').split(':').filter(Boolean);
  return [...a, ...Array(ip.includes('::') ? Math.max(0, 8 - a.length - b.length) : 0).fill('0'), ...b].slice(0, 4).map((x) => x.replace(/^0+(?=.)/, '')).join(':');
}
async function calm(limiter, request) {
  if (limiter && !(await limiter.limit({ key: network(request) })).success) throw new Refused(429, 'Too many requests. Try later.');
}

async function submit(request, env) {
  await calm(env.WRITES, request);
  const body = await read(request);
  only(body, ['phone', 'votes']);
  const id = phoneOf(body);
  if (!Array.isArray(body.votes) || body.votes.length < 1 || body.votes.length > MOST_VOTES) throw new Refused(400, 'Bad votes.');
  const votes = body.votes.map(voteOf);
  if (new Set(votes.map((v) => v.id)).size !== votes.length) throw new Refused(400, 'The same recording twice.');

  const phone = await hash(id), day = today(), n = votes.length;
  const [seen, total] = await env.DB.batch([
    env.DB.prepare('SELECT day, count FROM phones WHERE id = ?').bind(phone),
    env.DB.prepare('SELECT phones, votes FROM days WHERE day = ?').bind(day),
  ]);
  const old = seen.results[0], sum = total.results[0] ?? { phones: 0, votes: 0 };
  if ((old?.day === day ? old.count : 0) + n > PHONE_VOTES) throw new Refused(429, 'Enough for today.');
  if ((!old && sum.phones >= NEW_PHONES) || sum.votes + n > ALL_VOTES) throw new Refused(503, 'Full for today. Try tomorrow.');

  const known = 'EXISTS (SELECT 1 FROM recordings WHERE id = ?2)';
  const done = await env.DB.batch([
    env.DB.prepare('INSERT INTO phones (id, first, day, count) VALUES (?1, ?2, ?2, ?3) ON CONFLICT (id) DO UPDATE SET count = CASE WHEN day = ?2 THEN count + ?3 ELSE ?3 END, day = ?2').bind(phone, day, n),
    env.DB.prepare('INSERT INTO days (day, phones, votes) VALUES (?1, ?2, ?3) ON CONFLICT (day) DO UPDATE SET phones = phones + ?2, votes = votes + ?3').bind(day, old ? 0 : 1, n),
    ...votes.map((v) => v.gone
      ? env.DB.prepare('DELETE FROM votes WHERE phone = ? AND recording = ?').bind(phone, v.id)
      : env.DB.prepare(`INSERT INTO votes (phone, recording, felt, sounded, fault, right, asked, done, plays, level, day) SELECT ?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11 WHERE ${known}
          ON CONFLICT (phone, recording) DO UPDATE SET felt = excluded.felt, sounded = excluded.sounded, fault = excluded.fault, right = excluded.right, asked = excluded.asked, done = excluded.done, plays = excluded.plays, level = excluded.level, day = excluded.day`)
        .bind(phone, v.id, v.felt ?? null, v.sounded ?? null, v.fault ?? null, v.right, v.asked, v.done ? 1 : 0, v.plays, v.level, day)),
  ]);
  // After the votes, so that a wish is only kept beside one.
  await env.DB.batch(votes.map((v) => v.gone || v.again === undefined
    ? env.DB.prepare('DELETE FROM wishes WHERE phone = ? AND recording = ?').bind(phone, v.id)
    : env.DB.prepare('INSERT OR REPLACE INTO wishes (phone, recording, again) SELECT ?1, ?2, ?3 WHERE EXISTS (SELECT 1 FROM votes WHERE phone = ?1 AND recording = ?2)').bind(phone, v.id, v.again)));
  return json({ saved: votes.filter((v, i) => !v.gone && done[i + 2].meta.changes > 0).length });
}

async function forget(request, env) {
  await calm(env.WRITES, request);
  const body = await read(request);
  only(body, ['phone']);
  const phone = await hash(phoneOf(body));
  await env.DB.batch([env.DB.prepare('DELETE FROM votes WHERE phone = ?').bind(phone), env.DB.prepare('DELETE FROM wishes WHERE phone = ?').bind(phone), env.DB.prepare('DELETE FROM phones WHERE id = ?').bind(phone)]);
  // The same answer whether or not there was anything, so that nobody can test a number.
  return json({ deleted: true });
}

/** How much harder, or easier if below 0, learners found each recording than it was measured to be, in hundredths; and how many heard it. Once a day. */
async function difficulty(env) {
  const kept = await env.DB.prepare('SELECT day, body FROM fitted WHERE one = 1').first();
  if (kept?.day === today()) return JSON.parse(kept.body);
  let found = kept ? JSON.parse(kept.body) : {};
  try {
    const steps = fit(env.DB, today(), AGREE); const rows = (await env.DB.batch(steps)).at(-3).results;
    const odd = new Set(rows.filter((r) => r.rated >= 8 && r.odd > ODD).map((r) => r.recording));
    if (odd.size) console.warn(JSON.stringify({ message: 'answers that do not follow ability; listen to these', odd: [...odd].slice(0, 20) }));
    // What doesn't follow ability is confusing or faulty more than hard, so it stays as it was measured.
    found = Object.fromEntries(rows.map((r) => [r.recording, [odd.has(r.recording) ? 0 : Math.round(r.moved * 100), r.n]]));
  } catch (e) { console.error(JSON.stringify({ message: 'scale failed', error: e instanceof Error ? e.message : String(e) })); }
  // Kept even after a failure, so that it is tried once a day and the totals still go out.
  await env.DB.prepare('INSERT INTO fitted (one, day, body) VALUES (1, ?1, ?2) ON CONFLICT (one) DO UPDATE SET day = ?1, body = ?2').bind(today(), JSON.stringify(found)).run();
  return found;
}

async function summarise(env) {
  const hard = await difficulty(env);
  const [said, voted, chosen, size] = await env.DB.batch([
    env.DB.prepare(`SELECT recording, ${[...SOUNDED.map((s) => `SUM(sounded = '${s}')`), ...FELT.map((f) => `SUM(felt = '${f}')`)].map((c, i) => `COALESCE(${c}, 0) AS c${i}`).join(', ')}
      FROM votes GROUP BY recording HAVING COUNT(*) >= ${AGREE} ORDER BY recording`),
    // A phone first seen today doesn't count yet, so a burst of new ones can't act before anyone could notice.
    env.DB.prepare(`SELECT recording, MAX(n) AS n FROM (
        SELECT v.recording, v.fault, COUNT(*) AS n FROM votes v JOIN phones p ON p.id = v.phone JOIN recordings r ON r.id = v.recording
        WHERE v.fault IS NOT NULL AND p.first < ?1 AND r.built = 0 AND NOT EXISTS (SELECT 1 FROM checked c WHERE c.recording = v.recording)
        GROUP BY v.recording, v.fault HAVING COUNT(*) >= ${AGREE}) GROUP BY recording ORDER BY n DESC, recording`).bind(today()),
    env.DB.prepare("SELECT recording FROM checked WHERE verdict = 'hide' ORDER BY recording"),
    env.DB.prepare('SELECT COUNT(*) AS n FROM recordings'),
  ]);
  const most = Math.floor(size.results[0].n / SHARE);
  if (voted.results.length > most) console.warn(JSON.stringify({ message: 'more recordings reported than votes may set aside', reported: voted.results.length, most }));
  return JSON.stringify({
    format: 1,
    hidden: [...new Set([...chosen.results, ...voted.results.slice(0, most)].map((r) => r.recording))].sort(),
    said: Object.fromEntries(said.results.map(({ recording, ...c }) => [recording, Object.values(c)])),
    hard,
  });
}

async function summary(request, env) {
  await calm(env.READS, request);
  const hour = Math.floor(Date.now() / 3600000);
  const kept = await env.DB.prepare('SELECT hour, body FROM summary WHERE one = 1').first();
  let body = kept?.body;
  if (kept?.hour !== hour) {
    body = await summarise(env);
    await env.DB.prepare('INSERT INTO summary (one, hour, body) VALUES (1, ?1, ?2) ON CONFLICT (one) DO UPDATE SET hour = ?1, body = ?2').bind(hour, body).run();
  }
  return json(body, 200, { 'cache-control': 'public, max-age=3600' });
}

export default {
  async fetch(request, env) {
    const { pathname } = new URL(request.url);
    const routes = { 'POST /votes': submit, 'POST /delete': forget, 'GET /summary': summary };
    const run = routes[`${request.method} ${pathname}`];
    if (!run) return no(Object.keys(routes).some((r) => r.endsWith(' ' + pathname)) ? 405 : 404, 'Nothing here.');
    try { return await run(request, env); } catch (e) {
      if (e instanceof Refused) return no(e.status, e.message);
      // Only what went wrong, never what was sent or from where.
      console.error(JSON.stringify({ message: 'failed', path: pathname, error: e instanceof Error ? e.message : String(e) }));
      return no(503, 'Not working just now.');
    }
  },
};
