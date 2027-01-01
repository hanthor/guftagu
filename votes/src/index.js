/**
 * Votes on Guftagu's recordings. See README.md for what this protects against and what it can't.
 *
 *   POST /votes    {"phone": 32 hex digits, "votes": [{"id", "felt"?, "sounded"?, "fault"?, "right", "asked", "done", "plays", "level", "again"?}]}
 *   POST /feedback {"phone": 32 hex digits, "feedback": {"kind", "target", "tags"?, "note"?, "phase"?, "spectrum"?, "app"?, "surface"?}}
 *   POST /activities {"phone": 32 hex digits, "activities": [{"id", "vote"?, "why"?, "done"?}]}
 *   POST /delete   {"phone": 32 hex digits}
 *   GET  /summary  counts for each recording, and the ones set aside
 *   GET  /activities  how many would keep, improve or drop each activity, and why
 *   GET  /triage   authenticated anonymous trend feed for GitHub issue triage (no hashes or IPs)
 */

import { fit, ODD } from './scale.js';

const FELT = ['easy', 'right', 'hard'];
const SOUNDED = ['talking', 'stiff', 'read'];
const FAULTS = ['read', 'slow', 'sound', 'words', 'cut', 'unsuitable'];
const NUMBERS = { right: 9, asked: 9, plays: 9, level: 4 };

const FEEDBACK_KINDS = ['clip', 'book', 'story', 'talk', 'deck', 'phrase', 'watch', 'show', 'lesson', 'make', 'round', 'strip', 'together', 'word', 'topic', 'page', 'app'];
const FEEDBACK_TAGS = ['wrong_word', 'audio', 'unnatural', 'too_hard', 'too_easy', 'broken', 'like', 'idea'];
const FEEDBACK_APPS = ['en', 'hi', 'ur'];
const FEEDBACK_SURFACES = ['android', 'ios', 'web'];
const MAX_FEEDBACK_NOTE = 1000;
const MAX_FEEDBACK_TAGS = 4;
const PHONE_FEEDBACK = 20;
const ALL_FEEDBACK = 500;
const CORS_ORIGIN = /^(?:https:\/\/guftagu\.org|https:\/\/guftagu-web(?:\.[a-z0-9-]+)?\.workers\.dev|http:\/\/(?:localhost|127\.0\.0\.1)(?::\d+)?)$/;

/** What people say of an activity. The ids are those of RoadItem in core's Road.kt, such as "P1-10:yesno", and the words those of Ratings.kt. */
const VERDICTS = ['keep', 'improve', 'drop'];
const REASONS = ['confusing', 'too_hard', 'too_easy', 'dull', 'too_long', 'unnatural', 'broken', 'useless'];
const ACTIVITY = /^P[1-6]-\d{2}:[A-Za-z0-9_-]{1,40}(?::[A-Za-z0-9_-]{1,40})?$/;
/** A day's limits for these, from one phone and in all. */
const PHONE_ACTIVITIES = 300, ALL_ACTIVITIES = 3000;
/** People who must have voted, all first seen before today, before the totals suggest what to do. */
const ENOUGH = 5;
/** How long totals are kept before they are worked out again, in milliseconds. */
const FRESH = 600000;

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

function feedbackOf(f) {
  only(f, ['kind', 'target', 'tags', 'note', 'phase', 'spectrum', 'app', 'surface']);
  if (typeof f.kind !== 'string' || !FEEDBACK_KINDS.includes(f.kind)) throw new Refused(400, 'Bad kind.');
  if (typeof f.target !== 'string' || f.target.length < 1 || f.target.length > 120 || /[\x00-\x1f]/.test(f.target)) {
    throw new Refused(400, 'Bad target.');
  }
  const lowTarget = f.target.toLowerCase();
  if (lowTarget.includes('private_') || lowTarget.includes('user_')) {
    throw new Refused(400, 'Bad target.');
  }
  const tags = f.tags === undefined ? [] : f.tags;
  if (!Array.isArray(tags) || tags.length > MAX_FEEDBACK_TAGS || tags.some((t) => typeof t !== 'string' || !FEEDBACK_TAGS.includes(t)) || new Set(tags).size !== tags.length) {
    throw new Refused(400, 'Bad tags.');
  }
  if (f.note !== undefined && typeof f.note !== 'string') throw new Refused(400, 'Bad note.');
  const note = (f.note ?? '').trim();
  if (note.length > MAX_FEEDBACK_NOTE) throw new Refused(400, 'Note too long.');
  if (tags.length === 0 && note.length === 0) throw new Refused(400, 'Empty feedback.');
  if (f.phase !== undefined && (!Number.isInteger(f.phase) || f.phase < 1 || f.phase > 6)) throw new Refused(400, 'Bad phase.');
  if (f.spectrum !== undefined && (!Number.isInteger(f.spectrum) || f.spectrum < 0 || f.spectrum > 4)) throw new Refused(400, 'Bad spectrum.');
  if (f.app !== undefined && !FEEDBACK_APPS.includes(f.app)) throw new Refused(400, 'Bad app.');
  if (f.surface !== undefined && !FEEDBACK_SURFACES.includes(f.surface)) throw new Refused(400, 'Bad surface.');
  return { kind: f.kind, target: f.target, tags, note, phase: f.phase ?? null, spectrum: f.spectrum ?? null, app: f.app ?? null, surface: f.surface ?? null };
}

/** Daily-rotating, non-reversible network-diversity cohort hash; unlinkable across days and never stores raw IP. */
async function cohortOf(request, env, day) {
  const salt = env.COHORT_SALT || 'default';
  const net = network(request);
  const d = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(`guftagu-cohort:${salt}:${day}:${net}`));
  return [...new Uint8Array(d)].slice(0, 8).map((b) => b.toString(16).padStart(2, '0')).join('');
}

/** Constant-time bearer-token verification using SHA-256 digests so length and prefix never leak. */
async function authorized(request, secret) {
  const header = request.headers.get('authorization') ?? '';
  const token = header.startsWith('Bearer ') ? header.slice(7).trim() : '';
  if (!token) return false;
  const enc = new TextEncoder();
  const [a, b] = await Promise.all([
    crypto.subtle.digest('SHA-256', enc.encode(token)),
    crypto.subtle.digest('SHA-256', enc.encode(secret)),
  ]);
  const av = new Uint8Array(a), bv = new Uint8Array(b);
  let diff = 0;
  for (let i = 0; i < av.length; i++) diff |= av[i] ^ bv[i];
  return diff === 0;
}

function corsHeaders(request) {
  const origin = request.headers.get('origin') ?? '';
  if (!CORS_ORIGIN.test(origin)) return {};
  return {
    'access-control-allow-origin': origin,
    'access-control-allow-methods': 'GET, POST, OPTIONS',
    'access-control-allow-headers': 'content-type',
    vary: 'Origin',
  };
}

function withCors(response, cors) {
  if (!Object.keys(cors).length) return response;
  const headers = new Headers(response.headers);
  for (const [k, v] of Object.entries(cors)) headers.set(k, v);
  return new Response(response.body, { status: response.status, headers });
}

async function submitFeedback(request, env) {
  await calm(env.FEEDBACK_WRITES ?? env.WRITES, request);
  const body = await read(request);
  only(body, ['phone', 'feedback']);
  const id = phoneOf(body);
  const f = feedbackOf(body.feedback);
  const phone = await hash(id), day = today();
  const [seen, total] = await env.DB.batch([
    env.DB.prepare('SELECT COUNT(*) AS n FROM feedback WHERE phone = ? AND day = ?').bind(phone, day),
    env.DB.prepare('SELECT count FROM feedback_days WHERE day = ?').bind(day),
  ]);
  if ((seen.results[0]?.n ?? 0) >= PHONE_FEEDBACK) throw new Refused(429, 'Enough for today.');
  if ((total.results[0]?.count ?? 0) >= ALL_FEEDBACK) throw new Refused(503, 'Full for today. Try tomorrow.');
  const cohort = await cohortOf(request, env, day);
  await env.DB.batch([
    env.DB.prepare('INSERT INTO feedback_reporters (phone, first, last, day, count) VALUES (?1, ?2, ?2, ?2, 1) ON CONFLICT (phone) DO UPDATE SET last = ?2, count = CASE WHEN day = ?2 THEN count + 1 ELSE 1 END, day = ?2').bind(phone, day),
    env.DB.prepare('INSERT INTO feedback (phone, kind, target, tags, note, phase, spectrum, app, surface, day) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10)')
      .bind(phone, f.kind, f.target, JSON.stringify(f.tags), f.note, f.phase, f.spectrum, f.app, f.surface, day),
    env.DB.prepare('INSERT INTO feedback_signals (feedback_id, cohort, day) VALUES (last_insert_rowid(), ?1, ?2)').bind(cohort, day),
    env.DB.prepare('INSERT INTO feedback_days (day, count) VALUES (?1, 1) ON CONFLICT (day) DO UPDATE SET count = count + 1').bind(day),
    env.DB.prepare('DELETE FROM feedback_signals WHERE day < ?1').bind(day - 45),
  ]);
  return json({ saved: true });
}

/** What one person says of one activity. With nothing but an id, they take it back. */
function opinionOf(a) {
  only(a, ['id', 'vote', 'why', 'done']);
  if (typeof a.id !== 'string' || !ACTIVITY.test(a.id)) throw new Refused(400, 'Bad id.');
  if (Object.keys(a).length === 1) return { id: a.id, gone: true };
  if (!VERDICTS.includes(a.vote)) throw new Refused(400, 'Bad vote.');
  const why = a.why ?? [], done = a.done ?? 0;
  if (!Array.isArray(why) || why.some((w) => !REASONS.includes(w)) || new Set(why).size !== why.length || (a.vote === 'keep' && why.length)) throw new Refused(400, 'Bad why.');
  if (!Number.isInteger(done) || done < 0 || done > 9) throw new Refused(400, 'Bad done.');
  return { id: a.id, vote: a.vote, why, done };
}

async function submitActivities(request, env) {
  await calm(env.WRITES, request);
  const body = await read(request);
  only(body, ['phone', 'activities']);
  const id = phoneOf(body);
  if (!Array.isArray(body.activities) || body.activities.length < 1 || body.activities.length > MOST_VOTES) throw new Refused(400, 'Bad activities.');
  const said = body.activities.map(opinionOf), n = said.length;
  if (new Set(said.map((a) => a.id)).size !== n) throw new Refused(400, 'The same activity twice.');
  const phone = await hash(id), day = today();
  const [seen, total] = await env.DB.batch([
    env.DB.prepare('SELECT day, count FROM feedback_reporters WHERE phone = ?').bind(phone),
    env.DB.prepare('SELECT count FROM activity_days WHERE day = ?').bind(day),
  ]);
  const old = seen.results[0];
  if ((old?.day === day ? old.count : 0) + n > PHONE_ACTIVITIES) throw new Refused(429, 'Enough for today.');
  if ((total.results[0]?.count ?? 0) + n > ALL_ACTIVITIES) throw new Refused(503, 'Full for today. Try tomorrow.');
  await env.DB.batch([
    env.DB.prepare('INSERT INTO feedback_reporters (phone, first, last, day, count) VALUES (?1, ?2, ?2, ?2, ?3) ON CONFLICT (phone) DO UPDATE SET last = ?2, count = CASE WHEN day = ?2 THEN count + ?3 ELSE ?3 END, day = ?2').bind(phone, day, n),
    env.DB.prepare('INSERT INTO activity_days (day, count) VALUES (?1, ?2) ON CONFLICT (day) DO UPDATE SET count = count + ?2').bind(day, n),
    ...said.map((a) => a.gone
      ? env.DB.prepare('DELETE FROM activity_votes WHERE phone = ? AND activity = ?').bind(phone, a.id)
      : env.DB.prepare('INSERT OR REPLACE INTO activity_votes (phone, activity, vote, why, done, day) VALUES (?1, ?2, ?3, ?4, ?5, ?6)').bind(phone, a.id, a.vote, JSON.stringify(a.why), a.done, day)),
  ]);
  return json({ saved: said.filter((a) => !a.gone).length });
}

/** Keep, improve or drop, once enough people have said something: dropping takes more than half of them, and so does changing anything. */
const advise = (keep, improve, drop) => {
  const n = keep + improve + drop;
  return n < ENOUGH ? null : drop * 2 > n ? 'drop' : (improve + drop) * 2 > n ? 'improve' : 'keep';
};

/** Totals for each activity, from the first vote on: they hold no text and nothing about who voted. */
async function activities(request, env) {
  await calm(env.READS, request);
  const now = Date.now(), kept = await env.DB.prepare('SELECT at, body FROM activity_totals WHERE one = 1').first();
  if (kept && now - kept.at < FRESH && now >= kept.at) return json(kept.body, 200, { 'cache-control': 'public, max-age=300' });
  const [votes, reasons] = await env.DB.batch([
    env.DB.prepare(`SELECT a.activity, ${VERDICTS.map((v) => `SUM(a.vote = '${v}') AS "${v}", SUM(a.vote = '${v}' AND r.first < ?1) AS old_${v}`).join(', ')}, SUM(a.done > 0) AS tried
      FROM activity_votes a JOIN feedback_reporters r ON r.phone = a.phone GROUP BY a.activity ORDER BY a.activity LIMIT 500`).bind(today()),
    env.DB.prepare('SELECT a.activity, w.value AS why, COUNT(*) AS n FROM activity_votes a, json_each(a.why) w GROUP BY a.activity, w.value ORDER BY a.activity, n DESC, w.value'),
  ]);
  const all = {};
  for (const r of votes.results) all[r.activity] = { keep: r.keep, improve: r.improve, drop: r.drop, tried: r.tried, why: {}, advice: advise(r.old_keep, r.old_improve, r.old_drop) };
  for (const r of reasons.results) if (all[r.activity]) all[r.activity].why[r.why] = r.n;
  const body = JSON.stringify({ format: 1, enough: ENOUGH, activities: all });
  await env.DB.prepare('INSERT INTO activity_totals (one, at, body) VALUES (1, ?1, ?2) ON CONFLICT (one) DO UPDATE SET at = ?1, body = ?2').bind(now, body).run();
  return json(body, 200, { 'cache-control': 'public, max-age=300' });
}

async function triage(request, env) {
  if (!env.TRIAGE_TOKEN || env.TRIAGE_TOKEN.length < 16) throw new Refused(404, 'Nothing here.');
  if (!(await authorized(request, env.TRIAGE_TOKEN))) throw new Refused(401, 'Unauthorized.');
  const url = new URL(request.url);
  const rawDays = url.searchParams.get('days');
  const windowDays = rawDays === null ? 30 : Math.min(90, Math.max(1, Number.parseInt(rawDays, 10) || 30));
  const nowDay = today();
  const rawSince = url.searchParams.get('since_day');
  const parsedSince = rawSince !== null ? Number.parseInt(rawSince, 10) : NaN;
  const sinceDay = Number.isInteger(parsedSince) && parsedSince >= 0 ? parsedSince : nowDay - windowDays + 1;
  const rows = (await env.DB.prepare(`
    SELECT f.id, f.phone, f.kind, f.target, f.tags, f.note, f.phase, f.spectrum, f.app, f.surface, f.day,
           s.cohort, fr.first AS fr_first, fr.last AS fr_last, p.first AS p_first
    FROM feedback f
    LEFT JOIN feedback_signals s ON s.feedback_id = f.id
    LEFT JOIN feedback_reporters fr ON fr.phone = f.phone
    LEFT JOIN phones p ON p.id = f.phone
    WHERE f.day >= ?1
    ORDER BY f.id DESC
    LIMIT 2000
  `).bind(sinceDay).all()).results;

  const reporters = new Map();
  const cohorts = new Map();
  const alias = (map, key, prefix) => {
    let v = map.get(key);
    if (!v) { v = `${prefix}-${map.size + 1}`; map.set(key, v); }
    return v;
  };
  const events = rows.map((r) => {
    let tags = [];
    try { const parsed = JSON.parse(r.tags); if (Array.isArray(parsed)) tags = parsed; } catch { }
    const reporter = alias(reporters, r.phone, 'r');
    const cohortKey = r.cohort ? `${r.day}:${r.cohort}` : `missing:${r.id}`;
    const cohort = alias(cohorts, cohortKey, 'c');
    const aged = (r.p_first != null && r.p_first < r.day) ||
      (r.fr_first != null && r.fr_first < r.day) ||
      (r.fr_last != null && r.fr_first != null && r.fr_last > r.fr_first);
    return {
      id: r.id,
      reporter,
      cohort,
      aged: Boolean(aged),
      kind: r.kind,
      target: r.target,
      tags,
      note: r.note,
      phase: r.phase,
      spectrum: r.spectrum,
      app: r.app,
      surface: r.surface,
      day: r.day,
    };
  });
  return json({ format: 1, day: nowDay, window_days: windowDays, events }, 200, { 'cache-control': 'no-store' });
}

async function forget(request, env) {
  await calm(env.WRITES, request);
  const body = await read(request);
  only(body, ['phone']);
  const phone = await hash(phoneOf(body));
  await env.DB.batch([
    env.DB.prepare('DELETE FROM votes WHERE phone = ?').bind(phone),
    env.DB.prepare('DELETE FROM wishes WHERE phone = ?').bind(phone),
    env.DB.prepare('DELETE FROM feedback_signals WHERE feedback_id IN (SELECT id FROM feedback WHERE phone = ?)').bind(phone),
    env.DB.prepare('DELETE FROM feedback WHERE phone = ?').bind(phone),
    env.DB.prepare('DELETE FROM activity_votes WHERE phone = ?').bind(phone),
    env.DB.prepare('DELETE FROM feedback_reporters WHERE phone = ?').bind(phone),
    env.DB.prepare('DELETE FROM phones WHERE id = ?').bind(phone),
  ]);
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
    const open = ['/feedback', '/activities', '/delete'].includes(pathname), cors = open ? corsHeaders(request) : {};
    if (request.method === 'OPTIONS' && open) {
      return new Response(null, { status: 204, headers: cors });
    }
    const routes = { 'POST /votes': submit, 'POST /feedback': submitFeedback, 'POST /activities': submitActivities, 'GET /activities': activities, 'POST /delete': forget, 'GET /summary': summary, 'GET /triage': triage };
    const run = routes[`${request.method} ${pathname}`];
    if (!run) return withCors(no(Object.keys(routes).some((r) => r.endsWith(' ' + pathname)) ? 405 : 404, 'Nothing here.'), cors);
    try { return withCors(await run(request, env), cors); } catch (e) {
      if (e instanceof Refused) return withCors(no(e.status, e.message), cors);
      // Only what went wrong, never what was sent or from where.
      console.error(JSON.stringify({ message: 'failed', path: pathname, error: e instanceof Error ? e.message : String(e) }));
      return withCors(no(503, 'Not working just now.'), cors);
    }
  },
};
