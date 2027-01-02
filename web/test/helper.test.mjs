// A learner and a helper at one screen: telling something at length, everyday events a step at a time, and the lists they choose from.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { LAPTOP, SMALL, person, speaks, latin, large, fits, U } from './people.mjs'
import { talker, heading, talks, plays, records } from './talkers.mjs'

const adds = async (p, label, text) => { await p.getByLabel(label, { exact: true }).fill(text); await p.tap1('Add') }

test('a long story is told in parts, and the helper tells each one too', async t => {
  const p = await talker(t); await p.practise('together'); await p.getByRole('link', { name: /^Tell it to your guide/ }).click(); await heading(p, 'Tell it to your guide'); await p.shot('tales', true)
  await p.getByRole('link', { name: /^A long story, in parts/ }).click(); await heading(p, 'A long story, in parts'); await p.tap1('My school days'); await heading(p, 'My school days'); await p.getByText('Not told yet').waitFor(); await p.tap1('Tell it')
  await p.getByLabel(/Where did it stop today/).fill('पहला दिन'); await p.getByRole('link', { name: 'Record myself telling it' }).click(); await talks(p); await heading(p, 'Listen back'); await p.getByText(/^My school days: where does this story begin/).waitFor()
  await p.goto(U + '/tales'); await p.getByRole('link', { name: /It stopped at|My school days/ }).first().click(); await p.tap1('Tell it'); assert.equal(await p.getByLabel(/Where did it stop today/).inputValue(), 'पहला दिन'); await p.getByRole('link', { name: /^Your own telling/ }).waitFor(); await p.tap1("I've told it")
  await p.tap1('Your guide tells it'); await records(p); assert.equal(await p.locator('.listen:visible').count(), 0); await p.tap1('Stop recording'); await p.getByLabel('Who is speaking?').fill('अमीना'); await p.tap1('Keep this recording')
  await p.getByText(/^Your guide's telling · अमीना/).waitFor(); await p.tap1('Clear it up'); await plays(p.locator('.look')); await p.tap1("It's all clear now"); await p.shot('tale', true)
  await p.tap1('Tell the next part'); await p.getByText('Where you had got to').waitFor(); await plays(p.locator('.look')); await p.shot('tale-next'); await p.tap1("I've told it"); await p.tap1('Your guide tells it'); await p.tap1('Go on without a recording')
  await p.tap1('That was the end of the story'); await p.getByText('This story is finished.').waitFor(); await p.reload(); await p.getByText('This story is finished.').waitFor(); assert.equal(await p.locator('[data-part]').count(), 2)
  await p.tap1('Remove'); await p.locator('.panel .danger').click(); await heading(p, 'Tell it to your guide'); assert.equal(await p.getByText('Go on with').count(), 0)
})

test('a view is argued for days, and a talk is recorded, marked and given again', async t => {
  const p = await talker(t); await p.practise('together'); await p.getByRole('link', { name: /^Talks that stretch you/ }).click(); await heading(p, 'Talks that stretch you'); await p.shot('stretch', true)
  await p.getByRole('link', { name: /^Argue for a view/ }).click(); await heading(p, 'Argue for a view'); await p.shot('stretch-views', true); await p.tap1('Exams'); await heading(p, 'Exams'); await p.tap1('Tell it'); await p.getByText('Speak for the other side', { exact: false }).waitFor(); await p.shot('stretch-view', true); await p.tap1("We've talked it over")
  await p.tap1('Your guide tells it'); await p.tap1('Go on without a recording'); await p.tap1('Go on with the next question'); await p.getByText('who has learnt what?', { exact: false }).first().waitFor(); await p.goto(U + '/tales'); await heading(p, 'Tell it to your guide'); assert.equal(await p.getByText('Exams').count(), 0, 'it is on its own page')
  await p.goto(U + '/stretch'); await p.getByRole('link', { name: /^Exams · ?|^Exams/ }).waitFor(); await p.getByRole('link', { name: /^Give a short talk/ }).click(); await p.tap1('Saving water'); await p.tap1('Tell it'); await p.getByRole('link', { name: 'Record myself talking' }).click(); await p.getByText('up to fifteen', { exact: false }).waitFor(); await p.shot('stretch-record', true); await talks(p); await heading(p, 'Listen back')
  await p.goto(U + '/stretch'); await p.getByRole('link', { name: /^Saving water/ }).click(); await p.shot('stretch-day', true); await p.getByRole('link', { name: 'Give it again' }).click(); await p.getByText(/^Last time you talked for/).waitFor(); await talks(p); await heading(p, 'Listen back'); await p.getByText('The first time').waitFor()
})

test('an everyday event goes through its six steps, and is told back', async t => {
  const p = await talker(t); await p.goto(U + '/events'); await heading(p, 'How a day goes'); await p.tap1("Mark what you've done yourself"); await p.locator('.chip').first().click(); await p.tap1('Back to the list'); await p.getByText("You've done this yourself").first().waitFor(); await p.locator('.list a').first().click()
  await p.locator('.bottom button').click(); await heading(p, 'List the steps'); const on = p.locator('.bottom .main'); assert.ok(await on.isDisabled()); for (const x of ['जागना', 'चाय', 'नहाना']) await adds(p, 'The next step', x); await p.shot('event-steps'); await on.click()
  await p.tap1('Fill in the gaps'); await p.getByRole('button', { name: '+ Add a step here' }).nth(1).click(); await adds(p, 'A step that was missing', 'अख़बार'); assert.deepEqual(await p.locator('.cue p').allTextContents(), ['जागना', 'अख़बार', 'चाय', 'नहाना']); await on.click()
  await p.tap1('Record it'); await records(p); assert.equal(await p.locator('.cue.now p').textContent(), 'जागना'); await p.tap1('Next step'); assert.equal(await p.locator('.cue.now p').textContent(), 'अख़बार'); await p.shot('event-recording'); await p.locator('.clock', { hasText: '0:03' }).waitFor(); await p.tap1('Stop recording'); await p.tap1('Keep this recording')
  await p.tap1('Clear it up'); assert.equal(await p.locator('.pieces button').count(), 2); await p.locator('.pieces button').nth(1).click(); await p.locator('.tape button', { hasText: 'Stop' }).waitFor(); await adds(p, 'A new word', 'रोज़ाना'); await adds(p, 'A new word', 'रोज़ाना'); assert.equal(await p.locator('.cue').count(), 1); await p.shot('event-clearing', true); await on.click()
  await p.tap1('Keep the new words'); await p.tap1('Record the explanation'); await p.waitForTimeout(500); await p.tap1('Stop recording'); await p.locator('.tape').waitFor(); await on.click()
  await p.shot('event', true); await p.tap1('Tell it back'); await talks(p); await heading(p, 'Listen back')
  await p.goto(U + '/events'); await p.locator('.list a', { hasText: 'Finished' }).first().waitFor(); await p.goto(U + '/studio'); await p.getByRole('button', { name: '● रोज़ाना' }).waitFor()
})

test('a list offers one thing to do next, and another instead', async t => {
  const p = await talker(t); await p.goto(U + '/lists'); await p.getByRole('link', { name: /^Days we shared/ }).click(); for (const x of ['मेले का दिन', 'बारिश का दिन']) { await adds(p, 'A day you had, or could have', x); await p.locator('[data-idea]', { hasText: x }).waitFor() }
  await p.getByText('This is next').waitFor(); await p.tap1('Do this next'); await p.locator('[data-idea]', { hasText: 'बारिश का दिन' }).getByText('This is next').waitFor()
  await p.goto(U + '/lists?kind=role'); await p.locator('.chip').first().click(); await p.locator('[data-idea]').waitFor(); await p.goto(U + '/lists'); await p.locator('.panel.soft', { hasText: 'बारिश का दिन' }).waitFor(); await p.shot('lists', true); await p.tap1('Something else instead'); await p.waitForFunction(() => !document.querySelector('.panel.soft').textContent.includes('बारिश'))
  await p.goto(U + '/lists?kind=day'); await p.locator('[data-idea]').first().locator('a').click(); await p.tap1("We've done it"); await p.locator('.bottom button', { hasText: 'Say what happened' }).click(); await adds(p, 'What happened next', 'झूला'); await p.goto(U + '/lists?kind=day'); await p.locator('[data-idea]').last().getByRole('button', { name: 'Remove' }).click(); await p.waitForFunction(() => document.querySelectorAll('[data-idea]').length === 1)
})

test('a guide is asked for the plot of a film they both know, and it is recorded and cleared up', async t => {
  const p = await talker(t); await p.goto(U + '/lists'); await p.getByRole('link', { name: /^Plots of films and books/ }).click(); await p.getByText('Films from elsewhere').waitFor(); await p.shot('plots', true); const more = await p.locator('.chip').count(); await p.tap1('Sholay')
  await p.locator('[data-idea="plot-sholay"]').waitFor(); assert.equal(await p.locator('.chip').count(), more - 1); await p.locator('[data-idea] a').first().click(); await heading(p, 'Sholay'); assert.equal(await p.getByText('Act it out with the cards first').count(), 0); await p.shot('plot', true)
  await p.locator('.bottom button').click(); await heading(p, 'What happens, in short'); for (const x of ['दो दोस्त', 'गाँव', 'बदला']) await adds(p, 'What happens next', x); await p.shot('plot-short'); await p.locator('.bottom .main').click(); await p.tap1('Fill in the gaps'); await p.locator('.bottom .main').click()
  await p.tap1('Record it'); await p.getByText('Nothing has to be exactly as in the film', { exact: false }).waitFor(); await records(p); await p.waitForTimeout(1300); await p.tap1('Stop recording'); await p.tap1('Keep this recording'); await p.tap1('Clear it up'); await p.locator('.tape').waitFor(); await p.locator('.bottom .main').click()
  await p.goto(U + '/lists?kind=plot'); await p.getByLabel('Cleared up: Done').or(p.getByText('Cleared up: Done')).first().waitFor({ state: 'attached' })
  await p.goto(U + '/tell?q=' + encodeURIComponent('event-plot-sholay')); await p.getByText('Now you tell it, from beginning to end', { exact: false }).first().waitFor()
})

test('a familiar story suggestion adjusts when clearing up took more than thirty minutes', async t => {
  const p = await talker(t); await p.goto(U + '/lists?kind=plot')
  await p.getByText('Good fit for now').waitFor(); await p.tap1('Put on the list')
  await p.locator('[data-idea="plot-br_bears"]').waitFor()
  await p.locator('[data-idea="plot-br_bears"] a').click()
  await p.locator('.bottom button').click(); for (const x of ['लड़की', 'घर', 'भालू']) await adds(p, 'What happens next', x)
  await p.locator('.bottom .main').click(); await p.tap1('Fill in the gaps'); await p.locator('.bottom .main').click()
  await p.tap1('Record it'); await records(p); await p.waitForTimeout(1300); await p.tap1('Stop recording'); await p.tap1('Keep this recording')
  await p.tap1('Clear it up'); await p.getByText('How long did clearing up take?').waitFor()
  await p.tap1('More than thirty minutes')
  assert.equal(await p.getByRole('button', { name: 'More than thirty minutes' }).getAttribute('aria-pressed'), 'true')
  await p.locator('.bottom .main').click()
  await p.goto(U + '/lists?kind=plot')
  await p.getByText('The last story took more than thirty minutes to clear up', { exact: false }).waitFor()
  await p.locator('.panel.soft', { hasText: 'The Tortoise and the Hare' }).waitFor()
})

test('a thing they both hold is talked about and recorded, and a place goes on their list', async t => {
  const p = await talker(t); await p.practise('together'); await p.getByRole('link', { name: /^Places and things we both know/ }).click(); await heading(p, 'Places and things we both know'); await p.shot('known', true); await p.getByRole('link', { name: /^A lock and key/ }).click(); await heading(p, 'A lock and key')
  await p.getByLabel('We have one here').check(); await p.getByText(/^Fetch one first/).waitFor({ state: 'hidden' }); assert.equal(await p.getByRole('link', { name: 'Draw a map of it together' }).count(), 0); await p.shot('known-thing', true); await p.locator('.bottom button').click(); await heading(p, "Say what it's for"); for (const x of ['खोलना', 'बंद करना', 'छिपाना']) await adds(p, 'The next thing', x); await p.locator('.bottom .main').click()
  await p.tap1('Try everything with it'); await p.getByText('Open it, then close it.').waitFor(); await p.tap1('Something else to do'); assert.equal(await p.getByText('Open it, then close it.').count(), 0); await p.shot('known-try', true); await p.locator('.bottom .main').click()
  await p.tap1('Record it'); await records(p); await p.getByText('Open it, then close it.').waitFor(); await p.shot('known-recording'); await p.waitForTimeout(1300); await p.tap1('Stop recording'); await p.tap1('Keep this recording'); await p.tap1('Clear it up'); await p.locator('.tape').waitFor()
  await p.goto(U + '/known'); await p.getByRole('link', { name: /^The park/ }).click(); await p.getByLabel('We both know this place').check(); await p.getByRole('link', { name: 'Draw a map of it together' }).click(); await p.locator('button[data-prompt-id="place"][aria-pressed="true"]').waitFor()
  await p.goto(U + '/lists?kind=place'); await p.locator('[data-idea="place_park"]').waitFor(); await p.getByRole('link', { name: 'Choose from places and things' }).click(); await p.getByText('We both know this place').waitFor()
})

test('on a laptop the steps stay beside the recording', async t => {
  const p = await talker(t, LAPTOP); await p.goto(U + '/events?n=morning_routine'); await p.locator('.bottom button').click(); for (const x of ['जागना', 'चाय', 'नहाना']) await adds(p, 'The next step', x); await p.locator('.bottom .main').click(); await p.tap1('Fill in the gaps'); await p.locator('.bottom .main').click(); await p.tap1('Record it'); await records(p); await p.shot('event-recording-laptop')
  const [a, b] = await Promise.all(['.look', '.clock'].map(x => p.locator(x).boundingBox())); assert.ok(a.x + a.width <= b.x); await p.locator('.clock', { hasText: '0:02' }).waitFor(); await p.tap1('Next step'); await p.waitForTimeout(1300); await p.tap1('Stop recording'); await p.tap1('Keep this recording'); await p.tap1('Clear it up'); await p.shot('event-clearing-laptop')
})

test('no Latin letters in No English, and it all fits a small phone with large text', async t => {
  const p = await person(t, SMALL); await speaks(p); await p.goto(U); await p.getByRole('button', { name: 'हिन्दी', exact: true }).click(); await p.locator('.pick').nth(2).click(); await p.locator('.bottom button').click(); await p.waitForURL('**/r/*')
  const look = async (path, name) => { if (path) await p.goto(U + path); await p.locator('h1:not(.mark h1)').first().waitFor(); await p.locator('main > *:visible').nth(1).waitFor(); assert.deepEqual(await latin(p), [], name); await large(p); await fits(p, name) }
  for (const x of ['/tales', '/tales?kind=life', '/tales?kind=news', '/stretch', '/tales?kind=view', '/tales?kind=parts', '/lists', '/lists?kind=role', '/lists?kind=event', '/lists?kind=plot', '/events', '/known', '/events?n=way_bus', '/events?n=thing_lock', '/lists?kind=thing', '/events?n=morning_routine']) await look(x, x)
  await p.locator('.bottom button').click(); for (const x of ['एक', 'दो', 'तीन']) { await p.locator('.adding input').fill(x); await p.locator('.adding button').click() } await look('', 'steps'); await p.locator('.bottom button').click(); await p.locator('.bottom button').click(); await look('', 'gaps'); await p.locator('.bottom button').click(); await p.locator('.bottom button').click(); await look('', 'record')
  await p.goto(U + '/tales?kind=life'); await p.locator('main .chip').first().click(); await look('', 'tale'); await p.locator('.bottom button').click(); await look('', 'tell')
  for (const kind of ['view', 'work', 'talk']) { await p.goto(U + `/tales?kind=${kind}`); await p.locator('main .chip').first().click(); await look('', kind); await p.locator('.bottom button').click(); await look('', `${kind}, telling`) }
})
