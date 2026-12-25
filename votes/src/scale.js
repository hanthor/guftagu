/**
 * How hard each recording is, from how learners of different strength got on with it: item response theory.
 *
 * Learners and recordings stand on one scale. Only the gap between them decides how a hearing goes, so a strong learner who finds something hard says that it is hard,
 * and one who struggles with everything and finds it easy says that it is easy. Four signs are used for each hearing:
 *   - how it felt, hard, right or easy: Andrich's rating scale model, with [STEP] for how wide "right" is;
 *   - the questions got right first time: the Rasch model, each question [HELP] easier than following the recording, since the answers are there to choose from;
 *   - whether it was played [AGAIN] times or more. People also replay what they enjoy, so this has a slope of only [SLOPE].
 *   - whether they want to hear it again, if they said, with the same gentle slope for the same reason.
 * Every recording starts from `measured`, what its words, speed and clearness say, and every learner from the level they gave. Both are normal priors, so a few answers move a recording a little and many
 * move it far. The most likely values are found by Newton steps for all learners, then all recordings, and so on. SQLite does the sums, since a Worker on the free plan has 10 ms.
 *
 * The scale is the app's own (Lexicon.chance): someone who knows N common words stands at 2·ln(N/1000).
 */
export const STEP = 1, HELP = 1.5, AGAIN = 3, SLOPE = 0.4;
/** Above this, a recording's ratings are too far from what the scale expects. */
export const ODD = 1.8;
/** How far a learner may be from their level, and a recording from its measure, as standard deviations. */
export const LEARNER = 1, RECORDING = 0.8;
const ROUNDS = 8;
/** The words each level starts at, as in Ladder.START_WORDS; 0 is for someone who skipped the question. */
export const START = [2600, 800, 1500, 2600, 5000].map((w) => 2 * Math.log(w / 1000));

const E = Math.exp(STEP);
const one = (d) => `(1 / (1 + EXP(-(${d}))))`;
/** How a hearing is expected to feel, from 0 for hard to 2 for easy. */
const mean = `((${E} * EXP(v.gap) + 2 * EXP(2 * v.gap)) / (1 + ${E} * EXP(v.gap) + EXP(2 * v.gap)))`;
/** For each hearing: what was seen less what was expected, and how much it can tell. */
const parts = `SELECT v.phone, v.recording,
    CASE WHEN v.felt IS NULL THEN 0 ELSE (CASE v.felt WHEN 'easy' THEN 2 WHEN 'right' THEN 1 ELSE 0 END) - ${mean} END AS felt,
    CASE WHEN v.felt IS NULL THEN 0 ELSE (${E} * EXP(v.gap) + 4 * EXP(2 * v.gap)) / (1 + ${E} * EXP(v.gap) + EXP(2 * v.gap)) - ${mean} * ${mean} END AS feltv,
    v.right - v.asked * ${one(`v.gap + ${HELP}`)} AS ask, v.asked * ${one(`v.gap + ${HELP}`)} * (1 - ${one(`v.gap + ${HELP}`)}) AS askv,
    CASE WHEN v.done = 0 THEN 0 ELSE (v.plays < ${AGAIN}) - ${one(`${SLOPE} * v.gap + 1`)} END AS once, CASE WHEN v.done = 0 THEN 0 ELSE ${one(`${SLOPE} * v.gap + 1`)} * (1 - ${one(`${SLOPE} * v.gap + 1`)}) END AS oncev,
    CASE WHEN v.again IS NULL THEN 0 ELSE (v.again = 0) - ${one(`${SLOPE} * v.gap`)} END AS wish, CASE WHEN v.again IS NULL THEN 0 ELSE ${one(`${SLOPE} * v.gap`)} * (1 - ${one(`${SLOPE} * v.gap`)}) END AS wishv
  FROM (SELECT x.*, w.again, MAX(-8, MIN(8, a.at - s.at)) AS gap FROM votes x JOIN able a ON a.phone = x.phone JOIN scale s ON s.recording = x.recording LEFT JOIN wishes w ON w.phone = x.phone AND w.recording = x.recording WHERE x.felt IS NOT NULL OR x.asked > 0) v`;
const slope = `SUM(felt + ask + ${SLOPE} * (once + wish))`, tells = `SUM(feltv + askv + ${SLOPE * SLOPE} * (oncev + wishv))`;

/** What to run, in order and as one batch. Learners' places are worked out anew each time and are gone when it ends. The last statement gives the result. */
export function fit(db, today, least) {
  const learners = `UPDATE able SET at = at + MAX(-1, MIN(1, (g.slope - (at - start) / ${LEARNER ** 2}) / (g.tells + ${1 / LEARNER ** 2}))) FROM (SELECT phone, ${slope} AS slope, ${tells} AS tells FROM (${parts}) GROUP BY phone) g WHERE g.phone = able.phone`;
  const recordings = `UPDATE scale SET at = at + MAX(-1, MIN(1, (-g.slope - (at - start) / ${RECORDING ** 2}) / (g.tells + ${1 / RECORDING ** 2}))) FROM (SELECT recording, ${slope} AS slope, ${tells} AS tells FROM (${parts}) GROUP BY recording) g WHERE g.recording = scale.recording`;
  return [
    db.prepare('DELETE FROM able'), db.prepare('DELETE FROM scale'),
    // As with faults, a phone counts from the day after it was first seen.
    db.prepare(`INSERT INTO able (phone, start, at) SELECT phone, s, s FROM (SELECT v.phone, AVG(CASE v.level ${START.map((s, i) => `WHEN ${i} THEN ${s}`).join(' ')} END) AS s FROM votes v JOIN phones p ON p.id = v.phone WHERE p.first < ?1 GROUP BY v.phone)`).bind(today),
    db.prepare('INSERT INTO scale (recording, start, at) SELECT m.recording, m.start, m.start FROM measured m WHERE EXISTS (SELECT 1 FROM votes v WHERE v.recording = m.recording)'),
    ...Array.from({ length: ROUNDS }, () => [db.prepare(learners), db.prepare(recordings)]).flat(),
    // [odd] is how far the [rated] ratings of how it felt were from what the scale expects, 1 being as usual (the outfit mean square): well above it, the recording is confusing or faulty more than hard.
    // The furthest one is left out, since a single slip by someone whose ability is well known would be enough by itself.
    db.prepare(`SELECT s.recording, s.at - s.start AS moved, g.n, g.rated, g.odd FROM scale s JOIN (SELECT recording, COUNT(*) AS n, SUM(feltv > 0) AS rated, (SUM(z) - MAX(z)) / MAX(1, SUM(feltv > 0) - 1) AS odd FROM (SELECT *, felt * felt / MAX(feltv, 0.01) AS z FROM (${parts})) GROUP BY recording) g ON g.recording = s.recording WHERE g.n >= ${least} ORDER BY s.recording`),
    db.prepare('DELETE FROM able'), db.prepare('DELETE FROM scale'),
  ];
}
