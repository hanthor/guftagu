// Estimates from exported votes the values set by hand in src/scale.js: node estimate.js <folder of exports>. See README.md. Not part of the Worker.
//
// The model is the one in src/scale.js, with the same priors for learners and recordings, but the weights are unknown too. All are sampled together
// (Metropolis within Gibbs), so that how unsure each learner and recording is carries over to how unsure the weights are.
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import { AGAIN, HELP, LEARNER, ODD, RECORDING, SLOPE, START, STEP } from './src/scale.js';

/** Fewer answers of the kind it rests on than this, and a value is neither recommended nor checked. */
const LEAST = 1000;
/** The weights, and the two starting points of the gentle signs, which scale.js has as 1 and 0. */
const NOW = [STEP, HELP, SLOPE, 1, 0], NAMES = ['step', 'help', 'slope', 'once', 'wish'];
const BURN = 600, KEEP = 1200;

function dice(seed) { const next = () => { seed = (seed * 1664525 + 1013904223) >>> 0; return seed / 2 ** 32; }; next(); return { next, normal: () => Math.sqrt(-2 * Math.log(1 - next())) * Math.cos(2 * Math.PI * next()) }; }
const soft = (x) => (x > 0 ? x + Math.log1p(Math.exp(-x)) : Math.log1p(Math.exp(x)));
const chance = (x) => 1 / (1 + Math.exp(-x));
const mean = (x) => x.reduce((s, y) => s + y, 0) / x.length;

/** How likely each sign is, as a logarithm: felt, questions, replays, wish. */
const SIGNS = [
  (v, d, g) => (v.felt < 0 ? 0 : (v.felt === 0 ? 0 : v.felt === 1 ? d + g[0] : 2 * d) - Math.log(1 + Math.exp(d + g[0]) + Math.exp(2 * d))),
  (v, d, g) => v.right * (d + g[1]) - v.asked * soft(d + g[1]),
  (v, d, g) => (v.once < 0 ? 0 : v.once * (g[2] * d + g[3]) - soft(g[2] * d + g[3])),
  (v, d, g) => (v.wish < 0 ? 0 : v.wish * (g[2] * d + g[4]) - soft(g[2] * d + g[4])),
];
/** Which signs each weight acts on. */
const ACTS = [[0], [1], [2, 3], [2], [3]];

/** The same votes as scale.js would count, with learners and recordings numbered. */
function read({ votes, phones, wishes, measured }, today) {
  const old = new Set(phones.filter((p) => p.first < today).map((p) => p.id)), starts = new Map(measured.map((m) => [m.recording, m.start]));
  const again = new Map(wishes.map((w) => [`${w.phone} ${w.recording}`, w.again])), who = new Map(), what = new Map(), rows = [], levels = [], start = [];
  const number = (map, key) => map.get(key) ?? map.set(key, map.size).get(key);
  for (const v of votes) {
    if (!old.has(v.phone)) continue;
    const p = number(who, v.phone); (levels[p] ??= []).push(START[v.level]);
    if (!starts.has(v.recording) || (v.felt == null && !(v.asked > 0))) continue;
    const c = number(what, v.recording); start[c] = starts.get(v.recording);
    const w = again.get(`${v.phone} ${v.recording}`);
    rows.push({ p, c, felt: ['hard', 'right', 'easy'].indexOf(v.felt), right: v.right, asked: v.asked, plays: v.plays, done: v.done, once: v.done ? Number(v.plays < AGAIN) : -1, wish: w == null ? -1 : Number(w === 0) });
  }
  return { rows, learners: levels.map(mean), recordings: start };
}

/** One run of the sampler. [used] are the signs it goes by. Gives every draw of the weights, and the average gap of each vote. */
function sample({ rows, learners, recordings }, seed, used = [0, 1, 2, 3]) {
  const { next, normal } = dice(seed), g = [...NOW], wide = g.map(() => 0.1);
  const sides = [['p', learners, LEARNER], ['c', recordings, RECORDING]].map(([key, start, sd]) => {
    const mine = start.map(() => []); rows.forEach((v, i) => { if (v[key] !== undefined) mine[v[key]]?.push(i); });
    return { start, sd, mine, at: start.map((s) => s + 0.3 * normal()), wide: start.map(() => 0.5) };
  });
  const [able, hard] = sides, gap = (v) => able.at[v.p] - hard.at[v.c];
  const like = (v, d) => used.reduce((s, k) => s + SIGNS[k](v, d, g), 0);
  const now = rows.map((v) => like(v, gap(v))), draws = [], gaps = rows.map(() => 0);
  for (let round = 0; round < BURN + KEEP; round++) {
    // Steps are widened or narrowed while settling in, so that about 4 in 10 are taken.
    const tune = round < BURN ? 1 / Math.sqrt(round + 1) : 0, adapt = (w, i, taken) => { w[i] *= Math.exp(tune * (taken - 0.4)); };
    for (const { start, sd, mine, at, wide: w } of sides) for (let n = 0; n < start.length; n++) {
      const was = at[n], to = was + w[n] * normal(); at[n] = to;
      const fresh = mine[n].map((i) => like(rows[i], gap(rows[i])));
      const better = mine[n].reduce((s, i, j) => s + fresh[j] - now[i], ((was - start[n]) ** 2 - (to - start[n]) ** 2) / (2 * sd ** 2));
      const taken = Math.log(next()) < better;
      if (taken) mine[n].forEach((i, j) => { now[i] = fresh[j]; }); else at[n] = was;
      adapt(w, n, taken);
    }
    const ds = rows.map(gap);
    for (let k = 0; k < g.length; k++) {
      const acts = ACTS[k].filter((s) => used.includes(s)); if (!acts.length) continue;
      const total = () => ds.reduce((s, d, i) => acts.reduce((t, a) => t + SIGNS[a](rows[i], d, g), s), 0);
      const was = g[k], before = total(); g[k] = was + wide[k] * normal();
      // Hardly any prior: normal around 0 with a standard deviation of 5.
      const taken = Math.log(next()) < total() - before + (was ** 2 - g[k] ** 2) / 50;
      if (taken) rows.forEach((v, i) => { now[i] = like(v, ds[i]); }); else g[k] = was;
      adapt(wide, k, taken);
    }
    if (round >= BURN) { draws.push([...g]); ds.forEach((d, i) => { gaps[i] += d / KEEP; }); }
  }
  return { draws, gaps };
}

/** What two runs from different places say of one weight. [rhat] near 1 means that they agree. */
function summary(chains, k) {
  const each = chains.map((c) => c.draws.map((d) => d[k])), all = each.flat().sort((a, b) => a - b), m = mean(all);
  const spread = (x) => x.reduce((s, y) => s + (y - mean(x)) ** 2, 0) / (x.length - 1);
  const within = mean(each.map(spread)), between = spread(each.map(mean));
  return { now: NOW[k], mean: m, sd: Math.sqrt(spread(all)), low: all[Math.floor(0.025 * all.length)], high: all[Math.floor(0.975 * all.length)], rhat: Math.sqrt((KEEP - 1) / KEEP + between / within) };
}

/** For each place to cut "played again", how much better the gap, found without replays, then says who did: the gain in log likelihood. */
function cuts(data) {
  const { gaps } = sample(data, 3, [0, 1, 3]);
  return [2, 3, 4, 5, 6].flatMap((cut) => {
    const seen = data.rows.flatMap((v, i) => (v.done ? [[gaps[i], Number(v.plays < cut)]] : [])), share = mean(seen.map((s) => s[1]));
    if (!(share > 0 && share < 1)) return [];
    let a = 0, b = Math.log(share / (1 - share)), va = 0;
    for (let n = 0; n < 25; n++) {
      let x = 0, y = 0, xx = 0, xy = 0, yy = 0;
      for (const [d, once] of seen) { const p = chance(a * d + b), w = p * (1 - p); x += (once - p) * d; y += once - p; xx += w * d * d; xy += w * d; yy += w; }
      const det = xx * yy - xy * xy; a += (yy * x - xy * y) / det; b += (xx * y - xy * x) / det; va = yy / det;
    }
    const gain = seen.reduce((s, [d, once]) => s + once * (a * d + b) - soft(a * d + b), 0) - seen.length * (share * Math.log(share) + (1 - share) * Math.log(1 - share));
    return [{ cut, slope: a, se: Math.sqrt(va), gain }];
  });
}

/** How often recordings look odd, as scale.js counts it, beside how often they would if everyone answered as the model says. */
function misfit(rows, gaps, step) {
  const { next } = dice(5), by = new Map();
  rows.forEach((v, i) => {
    if (v.felt < 0) return;
    const w = [1, Math.exp(gaps[i] + step), Math.exp(2 * gaps[i])], all = w[0] + w[1] + w[2], p = w.map((x) => x / all), m = p[1] + 2 * p[2];
    (by.get(v.c) ?? by.set(v.c, []).get(v.c)).push({ felt: v.felt, p, m, spread: Math.max(p[1] + 4 * p[2] - m * m, 0.01) });
  });
  const odd = (list, felt) => { const z = list.map((r) => (felt(r) - r.m) ** 2 / r.spread); return (z.reduce((s, x) => s + x, 0) - Math.max(...z)) / (z.length - 1); };
  const lists = [...by.values()].filter((l) => l.length >= 8), seen = lists.map((l) => odd(l, (r) => r.felt));
  const chanced = Array.from({ length: 200 }, () => lists.map((l) => odd(l, (r) => { const u = next(); return u < r.p[0] ? 0 : u < r.p[0] + r.p[1] ? 1 : 2; }))).flat().sort((a, b) => a - b);
  const share = (x) => x.filter((o) => o > ODD).length / Math.max(1, x.length);
  return { recordings: lists.length, seen: share(seen), byChance: share(chanced), most: chanced[Math.floor(0.99 * chanced.length)] };
}

export function estimate(tables, today = Math.floor(Date.now() / 86400000)) {
  const data = read(tables, today), { rows } = data;
  const count = (has) => rows.filter(has).length;
  const counts = { votes: rows.length, felt: count((v) => v.felt >= 0), asked: count((v) => v.asked > 0), finished: count((v) => v.once >= 0), wished: count((v) => v.wish >= 0), gentle: count((v) => v.once >= 0 || v.wish >= 0) };
  if (counts.votes < LEAST) return { enough: false, counts };
  const chains = [sample(data, 1), sample(data, 2)];
  // A value is only given when its own signs have enough answers. In the order of NAMES.
  const values = Object.fromEntries([counts.felt, counts.asked, counts.gentle, counts.finished, counts.wished].flatMap((n, k) => (n >= LEAST ? [[NAMES[k], summary(chains, k)]] : [])));
  const gaps = chains[0].gaps.map((d, i) => (d + chains[1].gaps[i]) / 2);
  // The thresholds are null when there are too few answers to check them against.
  return { enough: true, counts, values, again: counts.finished >= LEAST ? cuts(data) : null, odd: counts.felt >= LEAST ? misfit(rows, gaps, values.step.mean) : null };
}

function main(folder) {
  if (!folder) { console.error('Usage: node estimate.js <folder with votes.json, phones.json, wishes.json and measured.json>'); process.exit(2); }
  const table = (name) => JSON.parse(readFileSync(join(folder, name + '.json'), 'utf8'))[0].results;
  const found = estimate(Object.fromEntries(['votes', 'phones', 'wishes', 'measured'].map((t) => [t, table(t)])));
  const { counts } = found, f = (x) => x.toFixed(2), pc = (x) => (100 * x).toFixed(1) + '%';
  console.log(`${counts.votes} votes count: ${counts.felt} say how it felt, ${counts.asked} answered questions, ${counts.finished} finished, ${counts.wished} said whether to hear it again.`);
  if (!found.enough) { console.log(`Too few to recommend anything: it takes at least ${LEAST}.`); process.exit(1); }
  const label = (name) => ({ once: 'replay start', wish: 'wish start' })[name] ?? name.toUpperCase();
  const left = NAMES.filter((name) => !(name in found.values));
  if (left.length) console.log(`Left out, with fewer than ${LEAST} answers of the kind it rests on: ${left.map(label).join(', ')}.`);
  console.log('\nName   now   estimate  sd    95% interval   rhat');
  for (const [name, v] of Object.entries(found.values)) {
    console.log(`${label(name).padEnd(12)} ${v.now}  ${f(v.mean)}  ${f(v.sd)}  ${f(v.low)} to ${f(v.high)}  ${f(v.rhat)}${v.rhat > 1.1 ? '  NOT SETTLED, do not use' : ''}`);
  }
  console.log(`\nAGAIN is ${AGAIN}. "Played fewer than this many times", against the gap found without replays (the larger the gain, the better the cut):`);
  if (!found.again) console.log(`  not compared: only ${counts.finished} votes are finished (it takes ${LEAST}).`);
  for (const a of found.again ?? []) console.log(`  ${a.cut}: slope ${f(a.slope)} ± ${f(a.se)}, gain ${a.gain.toFixed(1)}`);
  const { odd } = found;
  if (!odd) console.log(`\nOdd above ${ODD}: not checked: only ${counts.felt} votes say how it felt (it takes ${LEAST}).`);
  else if (!odd.recordings) console.log(`\nOdd above ${ODD}: not checked: no recording has 8 ratings.`);
  else console.log(`\nOdd above ${ODD}, among ${odd.recordings} recordings with 8 ratings or more: ${pc(odd.seen)}; by chance alone ${pc(odd.byChance)}. 99 in 100 by chance are below ${f(odd.most)}.`);
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) main(process.argv[2]);
