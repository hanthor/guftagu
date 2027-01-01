// "Remember when we…": a day a learner and a guide shared, its photos, and the guide's recording of it with the photos following their voice. The steps between are those of everyday events (helper.js).
// The rules are the app's (Shared in the core). Photos and recordings stay in this browser.
import { h } from './dom.js'
import * as photo from './photos.js'

/** Makes these pages, out of the pieces that all pages are made of (app.js) and those of helper.js. */
export default function pages(kit, { own, at, play, entry, list, hold, loadGuides, oneOf, adding }) {
  const { tr, quiet, page, button, link, lost, go, timed } = kit
  const img = (p, label, type = 'leaf photo') => h('img', { src: photo.address(p), alt: label, class: type, onerror: e => e.target.classList.add('blank') })
  /** All the photos in a row. [tap] gets the number of the one chosen. */
  const strip = (all, now = -1, tap, can = () => true) => h('div', { class: 'strip' }, all.map((p, i) => tap ? h('button', { type: 'button', class: 'which', disabled: !can(i), 'aria-current': i === now ? 'true' : null, onclick: () => tap(i) }, img(p, tr('Photo %d', i + 1), 'leaf')) : h('div', { class: 'which' }, img(p, tr('Photo %d', i + 1), 'leaf'))))
  /** A button whose face says little, and [says] more to those who hear it. */
  const small = (face, says, act, cls = 'edge') => h('button', { type: 'button', class: cls, 'aria-label': says, onclick: act }, face)
  /** Opens a page about a day once its texts and [n]'s photos are here. */
  async function open(act) {
    const mine = location.href; let rows = null; try { [rows] = await Promise.all([hold(), loadGuides()]); await photo.ready(own().photosOf(at().get('n') || '')) } catch { rows = null }
    if (mine !== location.href) return
    if (!rows) return page({ title: tr('Remember when we…'), back: '/practise/together' }, h('p', {}, tr('Check the connection and try again.')), button(tr('Try again'), () => open(act), 'main'))
    return act(rows)
  }

  const remember = () => open(() => {
    const a = own().days(), start = t => { const id = own().dayAdd(t, Date.now()); if (id) go(`/events?n=${id}`) }
    page({ title: tr('Remember when we…'), back: '/practise/together' }, quiet('Do something with your guide, and take a few photos. The next time you meet, go back over the day together. You were there, so you know the story before you hear it.'),
      adding(a.hint, a.most, start), list(a.all.map(d => entry(`/events?n=${d.id}`, d.name, d.told ? '' : tr('Next: %s', d.next), d.told))),
      a.ideas.length > 0 && [h('h2', {}, tr('Things to do together')), h('div', { class: 'row' }, a.ideas.map(t => button(t, () => start(t), 'chip')))],
      a.old && [h('h2', {}, tr('From before you knew each other')), list([entry(`/interview/${a.old.id}`, a.old.name, tr('Ask your guide to bring a photo, and hear what is behind it.'), a.old.done)])],
      a.lost > 0 && h('div', { class: 'panel' }, h('p', {}, tr("Photos of days that aren't on your list any more: %d", a.lost)), button(tr('Delete these photos'), async () => { await photo.drop(own().photosLost()); remember() }, 'danger')))
  })

  const photos = () => open(() => {
    const id = at().get('n') || '', e = own().event(id), all = own().photosOf(id); if (!e || e.list !== 'day') return lost()
    const room = own().photoRoom(id), mine = location.href, trouble = h('p', { class: 'hide', role: 'alert' }, tr("Some of the photos couldn't be read."))
    const again = n => { photos().then(() => n != null && document.querySelectorAll('[data-photo]')[n]?.querySelector('button:enabled')?.focus({ preventScroll: true })) }
    const file = h('input', { type: 'file', accept: 'image/*', multiple: true, class: 'hide', 'aria-label': tr('Add photos'), onchange: async () => {
      const some = [...file.files]; if (!some.length) return; choose.disabled = true
      const [names, failed] = await photo.keep(some.slice(0, room), x => own().photoName(x)); await photo.drop(own().photoAdd(id, names)); if (mine !== location.href) return
      await photos(); if (failed) document.querySelector('[role=alert]')?.classList.remove('hide')
    } }), choose = button(all.length ? tr('Add more') : tr('Add photos'), () => file.click(), all.length ? 'edge' : 'main')
    page({ title: tr('Photos of the day'), back: `/events?n=${id}`, bottom: [room > 0 && choose, all.length > 0 && link(tr("They're in order"), `/events?n=${id}`, 'main')].filter(Boolean) },
      h('p', { class: 'quiet' }, tr('Choose up to %d that show what happened. Put them in order together, and talk about which came first.', own().photoMost())), trouble, file,
      all.map((p, i) => h('div', { class: 'panel', 'data-photo': i + 1 }, img(p, tr('Photo %d', i + 1)), h('div', { class: 'row' }, h('b', { class: 'grow' }, String(i + 1)),
        i > 0 && small('↑', tr('Move photo %d earlier', i + 1), () => { own().photoMove(id, i, i - 1); again(i - 1) }), i < all.length - 1 && small('↓', tr('Move photo %d later', i + 1), () => { own().photoMove(id, i, i + 1); again(i + 1) }),
        small('×', tr('Take out photo %d', i + 1), async () => { own().photoDrop(id, p); await photo.drop([p]); again() })))),
      quiet("Your browser keeps small copies on this device, without the place where they were taken. They aren't in any backup, and nothing sends them. Ask the people in them if they mind."))
  })

  const remembered = () => open(rows => {
    const id = at().get('n') || '', e = own().event(id), row = e?.story && rows.get(e.story.id), all = still(row, e); if (!all.length) return e ? go(`/events?n=${id}`, true) : lost()
    const signal = kit.signal(), [time] = timed(), sound = play(row.blob, signal, { seconds: row.seconds }), box = h('div', { class: 'part' }), times = all.map(p => p.at); let now = -1; kit.leave(time)
    const draw = () => {
      const n = own().photoAt(times, sound.at()); if (n === now) return; const held = box.contains(document.activeElement); now = n
      box.replaceChildren(...[img(all[n].photo, tr('Photo %d', n + 1)), all.length > 1 && strip(all.map(p => p.photo), n, i => sound.play(times[i]), i => times[i] >= 0)].filter(Boolean)); if (held) box.querySelector('[aria-current]')?.focus({ preventScroll: true })
    }; draw(); sound.watch(draw)
    page({ title: e.name, back: `/events?n=${id}`, bottom: e.next === 'TELL' && e.speak ? link(tr('Now tell it yourself'), `/tell?q=${encodeURIComponent(e.round)}`, 'main') : link(tr('Finish'), `/events?n=${id}`, 'main') },
      h('div', { class: 'look part' }, sound, box), times.filter(t => t >= 0).length > 1 && quiet('Tap a photo to hear its part.'))
  })
  /** The photos that a recording was made with and the day still has. */
  const still = (row, e) => (row?.photos || []).filter(p => e.photos.includes(p.photo))

  /** What is particular to a day the two shared: doing it in the first place, and its photos. */
  const day = (e, id, rows) => [
    h('div', { class: 'panel' + (e.before ? ' soft' : '') }, h('b', {}, `1. ${tr('Do it together')}`), quiet("Go somewhere or make something, and talk while you're at it."), !e.before && h('span', { class: 'fit' }, tr('Done'))),
    e.before && [quiet("Take a photo whenever something happens. Don't tell the story of the day yet: leave that for the next time you meet, when it's a memory."), h('h3', {}, tr("To say while you're at it")), oneOf(e.during, tr('Something else to say'))],
    e.photos.length > 0 && h('div', { class: 'look' }, strip(e.photos)), link(e.photos.length ? tr('Change the photos') : tr('Add photos of the day'), `/photos?n=${id}`, 'edge'),
    still(e.story && rows.get(e.story.id), e).length > 0 && list([entry(`/remembered?n=${id}`, tr('Hear it with the photos'), tr("The photos follow your guide's voice."))])]
  /** The photos one at a time, for the two to look at while they talk, with something to [ask] about each. */
  function pictures(e, ask = true) {
    if (!e.photos.length) return false
    const box = h('div', { class: 'look part' }), draw = n => { box.replaceChildren(...[img(e.photos[n], tr('Photo %d', n + 1)), e.photos.length > 1 && strip(e.photos, n, i => { draw(i); box.querySelector('[aria-current]')?.focus({ preventScroll: true }) })].filter(Boolean)) }; draw(0)
    return [box, ask && oneOf(e.asks)]
  }
  return { remember, photos, remembered, bits: { day, pictures, still, img, drop: photo.drop, ready: photo.ready } }
}
