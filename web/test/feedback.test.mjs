import test from 'node:test'
import assert from 'node:assert/strict'
import {
  targetForPath,
  buildPayload,
  submitFeedback,
  flushFeedback,
  deleteFeedback,
  hasSentFeedback,
  queuedFeedbackCount,
} from '../src/feedback.js'

function memStorage() {
  const map = new Map()
  return {
    getItem: k => map.has(k) ? map.get(k) : null,
    setItem: (k, v) => map.set(k, String(v)),
    removeItem: k => map.delete(k),
    dump: () => Object.fromEntries(map),
  }
}

test('targetForPath maps public routes and rejects private routes', () => {
  assert.deepEqual(targetForPath('/'), { kind: 'app', target: 'home' })
  assert.deepEqual(targetForPath('/r/dar'), { kind: 'clip', target: 'dar' })
  assert.deepEqual(targetForPath('/story/sher'), { kind: 'story', target: 'sher' })
  assert.deepEqual(targetForPath('/book/b1'), { kind: 'book', target: 'b1' })
  assert.deepEqual(targetForPath('/theme/food'), { kind: 'topic', target: 'food' })
  assert.deepEqual(targetForPath('/reading/deva-2'), { kind: 'lesson', target: 'deva-2' })
  assert.deepEqual(targetForPath('/speaking', '?q=chai'), { kind: 'round', target: 'chai' })
  assert.deepEqual(targetForPath('/speaking'), { kind: 'page', target: 'speaking' })
  assert.deepEqual(targetForPath('/you'), { kind: 'app', target: 'settings' })
  assert.equal(targetForPath('/videos'), null)
  assert.equal(targetForPath('/nurturer'), null)
  assert.equal(targetForPath('/pair'), null)
  assert.equal(targetForPath('/r/private_abc'), null)
  assert.equal(targetForPath('/speaking', '?q=private_1'), null)
})

test('buildPayload validates, strips nulls, and blocks private targets', () => {
  assert.equal(buildPayload({ kind: 'clip', target: 'dar' }), null)
  assert.equal(buildPayload({ kind: 'clip', target: 'private_x', tags: ['idea'] }), null)
  assert.equal(buildPayload({ kind: 'bogus', target: 'x', tags: ['idea'] }), null)
  assert.equal(buildPayload({ kind: 'clip', target: 'dar', note: 'x'.repeat(1001) }), null)

  const p = buildPayload({
    kind: 'word',
    target: 'paani',
    tags: ['wrong_word', 'wrong_word', 'bad_tag', 'idea', 'like', 'too_hard', 'too_easy'],
    note: '  Needs a check  ',
    phase: 2,
    spectrum: 0,
    app: 'hi',
    surface: 'web',
  })
  assert.deepEqual(p, {
    kind: 'word',
    target: 'paani',
    tags: ['wrong_word', 'idea', 'like', 'too_hard'],
    note: 'Needs a check',
    phase: 2,
    spectrum: 0,
    app: 'hi',
    surface: 'web',
  })

  const minimal = buildPayload({ kind: 'app', target: 'home', tags: ['like'], phase: null, spectrum: 9, app: 'zz' })
  assert.deepEqual(minimal, { kind: 'app', target: 'home', tags: ['like'], surface: 'web' })
})

test('offline queue persists and flushes on reconnect', async () => {
  const storage = memStorage()
  const calls = []
  const res = await submitFeedback(
    { kind: 'clip', target: 'dar', tags: ['audio'], note: 'quiet' },
    { storage, online: false, fetchImpl: async () => { throw new Error('should not call') } },
  )
  assert.deepEqual(res, { ok: true, queued: true })
  assert.equal(queuedFeedbackCount(storage), 1)
  assert.equal(hasSentFeedback(storage), false)

  const flushed = await flushFeedback({
    storage,
    online: true,
    endpoint: 'https://votes.test',
    fetchImpl: async (url, init) => {
      calls.push({ url, body: JSON.parse(init.body) })
      return { ok: true, status: 200 }
    },
  })
  assert.deepEqual(flushed, { sent: 1, remaining: 0 })
  assert.equal(queuedFeedbackCount(storage), 0)
  assert.equal(hasSentFeedback(storage), true)
  assert.equal(calls.length, 1)
  assert.equal(calls[0].url, 'https://votes.test/feedback')
  assert.match(calls[0].body.phone, /^[0-9a-f]{32}$/)
  assert.deepEqual(calls[0].body.feedback, {
    kind: 'clip', target: 'dar', tags: ['audio'], note: 'quiet', surface: 'web',
  })
})

test('deleteFeedback wipes phone id, queue, and sent flag on 200', async () => {
  const storage = memStorage()
  await submitFeedback(
    { kind: 'app', target: 'home', tags: ['like'] },
    {
      storage,
      online: true,
      endpoint: 'https://votes.test',
      fetchImpl: async () => ({ ok: true, status: 200 }),
    },
  )
  assert.equal(hasSentFeedback(storage), true)
  const sentPhone = storage.getItem('guftagu-feedback-phone')

  const calls = []
  const failDel = await deleteFeedback({
    storage,
    endpoint: 'https://votes.test',
    fetchImpl: async () => ({ ok: false, status: 503 }),
  })
  assert.equal(failDel.ok, false)
  assert.equal(storage.getItem('guftagu-feedback-phone'), sentPhone)

  const okDel = await deleteFeedback({
    storage,
    endpoint: 'https://votes.test',
    fetchImpl: async (url, init) => {
      calls.push({ url, body: JSON.parse(init.body) })
      return { ok: true, status: 200 }
    },
  })
  assert.deepEqual(okDel, { ok: true, deleted: true })
  assert.equal(calls[0].url, 'https://votes.test/delete')
  assert.equal(calls[0].body.phone, sentPhone)
  assert.equal(storage.getItem('guftagu-feedback-phone'), null)
  assert.equal(hasSentFeedback(storage), false)
})
