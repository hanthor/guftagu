// Whether estimate.js finds the weights that made-up learners really answered by: npm test
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync, spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { estimate } from '../estimate.js';

/** Tables as exported, from learners who answer just as the model assumes, with weights of their own. */
function live({ people, each, clips, step, help, slope, seed = 7 }) {
  const next = () => { seed = (seed * 1664525 + 1013904223) >>> 0; return seed / 2 ** 32; }; next();
  const normal = () => Math.sqrt(-2 * Math.log(1 - next())) * Math.cos(2 * Math.PI * next()), chance = (d) => 1 / (1 + Math.exp(-d));
  const measured = Array.from({ length: clips }, (_, i) => ({ recording: `r${i}`, start: -0.5 + 3 * next() })), real = measured.map((m) => m.start + 0.8 * normal());
  const votes = [], phones = [], wishes = [];
  for (let p = 0; p < people; p++) {
    const phone = `p${p}`, level = 1 + Math.floor(next() * 4), at = 2 * Math.log([0.8, 1.5, 2.6, 5][level - 1]) + normal(); phones.push({ id: phone, first: 1 });
    const mine = measured.map((m, i) => [next(), i]).sort((a, b) => a[0] - b[0]).slice(0, each);
    for (const [, i] of mine) {
      const d = at - real[i], w = [1, Math.exp(d + step), Math.exp(2 * d)], r = next() * (w[0] + w[1] + w[2]), recording = measured[i].recording;
      votes.push({ phone, recording, felt: r < w[0] ? 'hard' : r < w[0] + w[1] ? 'right' : 'easy', right: (next() < chance(d + help)) + (next() < chance(d + help)), asked: 2, done: 1, plays: next() < chance(slope * d + 1) ? 1 : 4, level });
      if (next() < 0.5) wishes.push({ phone, recording, again: next() < chance(slope * d) ? 0 : 3 });
    }
  }
  return { votes, phones, wishes, measured };
}
const truth = { step: 1.8, help: 0.7, slope: 0.9 };

test('finds weights unlike today\'s, with how sure it is, and checks the thresholds', () => {
  const found = estimate(live({ people: 300, each: 30, clips: 150, ...truth }));
  assert.equal(found.enough, true);
  for (const [k, within] of [['step', 0.15], ['help', 0.2], ['slope', 0.15]]) {
    const v = found.values[k];
    assert.ok(Math.abs(v.mean - truth[k]) < within, `${k}: ${v.mean}, really ${truth[k]}`);
    assert.ok(v.sd > 0 && v.sd < within && v.low < v.mean && v.mean < v.high && v.rhat < 1.1, `${k}: ${JSON.stringify(v)}`);
  }
  assert.deepEqual([found.values.step.now, found.values.help.now, found.values.slope.now], [1, 1.5, 0.4]);
  // Made-up learners play once or four times, so cut-offs of 2, 3 and 4 say the same and 5 says nothing.
  const gain = Object.fromEntries(found.again.map((a) => [a.cut, a.gain])); assert.ok(gain[3] > 0 && gain[2] === gain[4] && !(5 in gain), JSON.stringify(found.again));
  // They answer as the model says, so few recordings look odd, and about as many as chance makes.
  assert.ok(found.odd.recordings > 100 && found.odd.seen < 0.05 && found.odd.byChance < 0.05 && found.odd.most < 2.5, JSON.stringify(found.odd));
});

test('recommends nothing from a small sample', () => {
  const found = estimate(live({ people: 33, each: 30, clips: 50, ...truth }));
  assert.equal(found.enough, false); assert.equal(found.counts.votes, 990); assert.equal(found.values, undefined);
});

test('a starting point, or AGAIN, is not given from too few answers of its own kind', () => {
  const t = live({ people: 80, each: 30, clips: 50, ...truth });
  const unwished = estimate({ ...t, wishes: [] });
  assert.deepEqual(Object.keys(unwished.values), ['step', 'help', 'slope', 'once']); assert.ok(unwished.again.length > 0);
  t.votes.slice(20).forEach((v) => { v.done = 0; });
  const unfinished = estimate(t);
  assert.equal(unfinished.counts.finished, 20); assert.ok(unfinished.counts.wished >= 1000);
  assert.deepEqual(Object.keys(unfinished.values), ['step', 'help', 'slope', 'wish']); assert.equal(unfinished.again, null);
});

test('the odd threshold is not checked against too few ratings', () => {
  const t = live({ people: 40, each: 30, clips: 50, ...truth });
  t.votes.slice(20).forEach((v) => { v.felt = null; });
  const found = estimate(t);
  assert.deepEqual(Object.keys(found.values), ['help', 'slope', 'once']); assert.equal(found.odd, null);
});

test('says what it left out, and why', () => {
  const folder = mkdtempSync(join(tmpdir(), 'votes-')), script = fileURLToPath(new URL('../estimate.js', import.meta.url));
  try {
    const t = live({ people: 40, each: 30, clips: 50, ...truth });
    t.votes.slice(20).forEach((v) => { v.done = 0; v.felt = null; });
    for (const [name, results] of Object.entries(t)) writeFileSync(join(folder, name + '.json'), JSON.stringify([{ results, success: true }]));
    const out = execFileSync(process.execPath, [script, folder], { encoding: 'utf8' });
    assert.match(out, /Left out.*STEP, SLOPE, replay start, wish start/);
    assert.match(out, /AGAIN is 3[\s\S]*not compared: only 20 votes are finished/);
    assert.match(out, /Odd above 1\.8.*not checked: only 20 votes say how it felt/);
    // Enough ratings, but too thinly spread for any recording to be judged.
    const thin = live({ people: 220, each: 5, clips: 600, ...truth });
    for (const [name, results] of Object.entries(thin)) writeFileSync(join(folder, name + '.json'), JSON.stringify([{ results, success: true }]));
    assert.match(execFileSync(process.execPath, [script, folder], { encoding: 'utf8' }), /Odd above 1\.8.*not checked: no recording has 8 ratings/);
  } finally { rmSync(folder, { recursive: true }); }
});

test('a phone that has not waited a day, and a vote with nothing to go by, do not count', () => {
  const t = live({ people: 34, each: 30, clips: 50, ...truth });
  t.phones[0].first = 9999999; Object.assign(t.votes[40], { felt: null, asked: 0, right: 0 });
  assert.equal(estimate(t).counts.votes, 34 * 30 - 31);
});

test('reads what wrangler exports, and says so when there is too little', () => {
  const folder = mkdtempSync(join(tmpdir(), 'votes-')), script = fileURLToPath(new URL('../estimate.js', import.meta.url));
  try {
    for (const [name, results] of Object.entries(live({ people: 5, each: 10, clips: 20, ...truth }))) writeFileSync(join(folder, name + '.json'), JSON.stringify([{ results, success: true }]));
    const run = spawnSync(process.execPath, [script, folder], { encoding: 'utf8' });
    assert.equal(run.status, 1, run.stderr); assert.match(run.stdout, /50 votes/); assert.match(run.stdout, /at least 1000/); assert.doesNotMatch(run.stdout, /STEP/);
    for (const [name, results] of Object.entries(live({ people: 60, each: 20, clips: 40, ...truth }))) writeFileSync(join(folder, name + '.json'), JSON.stringify([{ results, success: true }]));
    assert.match(execFileSync(process.execPath, [script, folder], { encoding: 'utf8' }), /STEP\s+1\s+\d/);
  } finally { rmSync(folder, { recursive: true }); }
});
