// Small helpers for making the page. Text always goes in as text, never as HTML.
export function h(tag, props, ...kids) {
  const e = document.createElement(tag)
  for (const [k, v] of Object.entries(props || {})) {
    if (v == null || v === false) continue
    if (k.startsWith('on')) e.addEventListener(k.slice(2), v)
    else e.setAttribute(k, v === true ? '' : v)
  }
  e.append(...kids.flat(9).filter(k => k != null && k !== false && k !== ''))
  return e
}
const PATHS = {
  play: 'M8 5v14l11-7z', stop: 'M6 6h12v12H6z', back: 'M20 11H7.8l5.6-5.6L12 4l-8 8 8 8 1.4-1.4L7.8 13H20z', next: 'M8.6 16.6 13.2 12 8.6 7.4 10 6l6 6-6 6z',
  gear: 'M19.4 13a7.5 7.5 0 0 0 0-2l2.1-1.6-2-3.5-2.5 1a7.6 7.6 0 0 0-1.7-1L15 3.200h-4l-.4 2.700a7.600 7.600 0 0 0-1.700 1l-2.500-1-2 3.500L6.500 11a7.500 7.500 0 0 0 0 2l-2.100 1.600 2 3.500 2.500-1a7.600 7.600 0 0 0 1.700 1l.400 2.700h4l.400-2.700a7.600 7.600 0 0 0 1.700-1l2.500 1 2-3.500zM13 15.500a3.500 3.500 0 1 1 0-7 3.500 3.500 0 0 1 0 7z',
  share: 'M18 16a3 3 0 0 0-2 .8l-7.100-4.200a3 3 0 0 0 0-1.300L16 7.200A3 3 0 1 0 15 5l.100.700L8 9.800a3 3 0 1 0 0 4.400l7.100 4.200-.1.600a3 3 0 1 0 3-3z', down: 'M19 9h-4V3H9v6H5l7 7zM5 18v2h14v-2z', done: 'M9 16.200 4.800 12l-1.400 1.400L9 19 21 7l-1.400-1.400z',
  feedback: 'M20 2H4a2 2 0 0 0-2 2v18l4-4h14a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2zm0 14H5.17L4 17.17V4h16v12zm-9-4h2v2h-2zm0-6h2v4h-2z',
  today: 'M12 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10zM11 1h2v3h-2zM11 20h2v3h-2zM1 11h3v2H1zM20 11h3v2h-3zM4.2 5.6 5.6 4.2l2.1 2.1-1.4 1.4zM16.3 17.7l1.4-1.4 2.1 2.1-1.4 1.4zM4.2 18.4l2.1-2.1 1.4 1.4-2.1 2.1zM16.3 6.3l2.1-2.1 1.4 1.4-2.1 2.1z',
  library: 'M4 4h3v16H4zM9 4h3v16H9zM14.2 4.8l2.9-.8 4.1 15.4-2.9.8z', person: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm0 2c-2.7 0-8 1.3-8 4v2h16v-2c0-2.7-5.3-4-8-4z',
  mic: 'M12 14a3 3 0 0 0 3-3V5a3 3 0 0 0-6 0v6a3 3 0 0 0 3 3zm5-3a5 5 0 0 1-10 0H5a7 7 0 0 0 6 6.92V21h2v-3.08A7 7 0 0 0 19 11h-2z',
}
export function icon(name) {
  const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg'), p = document.createElementNS('http://www.w3.org/2000/svg', 'path')
  s.setAttribute('viewBox', '0 0 24 24'); s.setAttribute('aria-hidden', 'true'); p.setAttribute('d', PATHS[name]); s.append(p)
  if (name === 'back' || name === 'next') s.classList.add('flip')
  return s
}
