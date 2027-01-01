-- Running this again is safe: it never touches what is there.

-- The recordings that can be voted on, from known.sql. [built] ones come with the app, were checked by hand, and are never hidden by votes.
CREATE TABLE IF NOT EXISTS recordings (id TEXT PRIMARY KEY, built INTEGER NOT NULL DEFAULT 0) WITHOUT ROWID;

-- Where each recording starts on the scale of difficulty, from its words, speed and clearness; see src/scale.js. From known.sql.
CREATE TABLE IF NOT EXISTS measured (recording TEXT PRIMARY KEY, start REAL NOT NULL) WITHOUT ROWID;

-- Only used while the scale is being worked out, and empty otherwise.
CREATE TABLE IF NOT EXISTS able (phone TEXT PRIMARY KEY, start REAL NOT NULL, at REAL NOT NULL) WITHOUT ROWID;
CREATE TABLE IF NOT EXISTS scale (recording TEXT PRIMARY KEY, start REAL NOT NULL, at REAL NOT NULL) WITHOUT ROWID;

-- What came out, worked out at most once a day.
CREATE TABLE IF NOT EXISTS fitted (one INTEGER PRIMARY KEY CHECK (one = 1), day INTEGER NOT NULL, body TEXT NOT NULL);

-- What the owner decided after listening. It beats any number of votes. 'keep' never hides a recording, 'hide' always does.
CREATE TABLE IF NOT EXISTS checked (recording TEXT PRIMARY KEY, verdict TEXT NOT NULL CHECK (verdict IN ('keep', 'hide'))) WITHOUT ROWID;

-- One row for each phone taking part. [id] is a hash of the phone's random number, which itself is never stored. Days count from 1970.
CREATE TABLE IF NOT EXISTS phones (id TEXT PRIMARY KEY, first INTEGER NOT NULL, day INTEGER NOT NULL, count INTEGER NOT NULL) WITHOUT ROWID;

-- One current vote for each phone and recording.
CREATE TABLE IF NOT EXISTS votes (
  phone TEXT NOT NULL, recording TEXT NOT NULL,
  felt TEXT, sounded TEXT, fault TEXT,
  right INTEGER NOT NULL, asked INTEGER NOT NULL, done INTEGER NOT NULL, plays INTEGER NOT NULL, level INTEGER NOT NULL,
  day INTEGER NOT NULL,
  PRIMARY KEY (phone, recording)
) WITHOUT ROWID;

-- In how many days each listener wants to hear a recording again, 0 for not at all. Only for those who said.
CREATE TABLE IF NOT EXISTS wishes (phone TEXT NOT NULL, recording TEXT NOT NULL, again INTEGER NOT NULL, PRIMARY KEY (phone, recording)) WITHOUT ROWID;

-- How much came in each day, for the daily limits.
CREATE TABLE IF NOT EXISTS days (day INTEGER PRIMARY KEY, phones INTEGER NOT NULL, votes INTEGER NOT NULL);

-- The public summary, worked out at most once an hour.
CREATE TABLE IF NOT EXISTS summary (one INTEGER PRIMARY KEY CHECK (one = 1), hour INTEGER NOT NULL, body TEXT NOT NULL);

-- For going through what was said of each recording.
CREATE INDEX IF NOT EXISTS heard ON votes (recording, phone);

-- Voluntary content feedback (quick tags + optional free-form text). Deleted on POST /delete.
CREATE TABLE IF NOT EXISTS feedback (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  phone TEXT NOT NULL,
  kind TEXT NOT NULL,
  target TEXT NOT NULL,
  tags TEXT NOT NULL,
  note TEXT NOT NULL,
  phase INTEGER,
  spectrum INTEGER,
  app TEXT,
  surface TEXT,
  day INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS feedback_phone ON feedback (phone);
CREATE INDEX IF NOT EXISTS feedback_target ON feedback (kind, target, day);
CREATE TABLE IF NOT EXISTS feedback_days (day INTEGER PRIMARY KEY, count INTEGER NOT NULL);

-- Anonymous feedback reporter age & daily quota (hashed phone only; deleted on POST /delete).
CREATE TABLE IF NOT EXISTS feedback_reporters (
  phone TEXT PRIMARY KEY,
  first INTEGER NOT NULL,
  last INTEGER NOT NULL,
  day INTEGER NOT NULL,
  count INTEGER NOT NULL
) WITHOUT ROWID;

-- Ephemeral daily-rotating network-diversity cohort per feedback row (never reversible to IP, pruned after 45 days, deleted on POST /delete).
CREATE TABLE IF NOT EXISTS feedback_signals (
  feedback_id INTEGER PRIMARY KEY,
  cohort TEXT NOT NULL,
  day INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS feedback_signals_day ON feedback_signals (day);

-- What each person says of an activity: one current vote each, which a later one replaces. [activity] is its id in core's Road.kt, [why] a JSON list of
-- reasons from a fixed set, and [done] how often they had done it, up to 9. Deleted on POST /delete.
CREATE TABLE IF NOT EXISTS activity_votes (
  phone TEXT NOT NULL,
  activity TEXT NOT NULL,
  vote TEXT NOT NULL CHECK (vote IN ('keep', 'improve', 'drop')),
  why TEXT NOT NULL,
  done INTEGER NOT NULL,
  day INTEGER NOT NULL,
  PRIMARY KEY (phone, activity)
) WITHOUT ROWID;
CREATE TABLE IF NOT EXISTS activity_days (day INTEGER PRIMARY KEY, count INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS activity_totals (one INTEGER PRIMARY KEY CHECK (one = 1), at INTEGER NOT NULL, body TEXT NOT NULL);
