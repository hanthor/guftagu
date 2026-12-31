// Gets a recording ready to send: any sound the browser can read becomes speech-sized Ogg Opus, which phones play and can move about in.
// What a browser records itself (WebM, or MP4 in Safari) has no index, so a phone couldn't play it from the middle.
const RATE = 16000
export const LONGEST = 30 * 60, BIGGEST = 50 * 1024 * 1024

/** The sound in [blob] as one channel at [rate] samples a second. Throws if the browser can't read it. */
async function samples(blob, rate) {
  const all = await new OfflineAudioContext(1, 1, rate).decodeAudioData(await blob.arrayBuffer()), one = all.getChannelData(0)
  if (all.numberOfChannels > 1) { const two = all.getChannelData(1); for (let i = 0; i < one.length; i++) one[i] = (one[i] + two[i]) / 2 }
  return one
}
const CRC = Uint32Array.from({ length: 256 }, (_, i) => { let r = i << 24; for (let k = 0; k < 8; k++) r = r & 0x80000000 ? r << 1 ^ 0x04c11db7 : r << 1; return r })
/** One page of an Ogg file, which ends [at] so many samples of 48 kHz. */
function leaf(packets, at, number, kind) {
  const laces = packets.flatMap(p => [...Array(Math.floor(p.length / 255)).fill(255), p.length % 255]), out = new Uint8Array(27 + laces.length + packets.reduce((n, p) => n + p.length, 0)), v = new DataView(out.buffer)
  out.set([0x4f, 0x67, 0x67, 0x53, 0, kind]); v.setBigUint64(6, BigInt(at), true); v.setUint32(14, 1, true); v.setUint32(18, number, true); out[26] = laces.length; out.set(laces, 27)
  let p = 27 + laces.length; for (const b of packets) { out.set(b, p); p += b.length }
  let c = 0; for (const b of out) c = c << 8 ^ CRC[c >>> 24 ^ b]
  v.setUint32(22, c >>> 0, true); return out
}
/** Puts Opus [packets] of 48 kHz [lengths] in an Ogg file that plays for [seconds]. */
export function ogg(packets, lengths, seconds) {
  const skip = 312, words = s => new TextEncoder().encode(s), head = new Uint8Array(19), tags = new Uint8Array(24)
  head.set(words('OpusHead')); head[8] = 1; head[9] = 1; new DataView(head.buffer).setUint16(10, skip, true); new DataView(head.buffer).setUint32(12, RATE, true)
  tags.set(words('OpusTags')); tags[8] = 8; tags.set(words('guftagu '), 12)
  const pages = [leaf([head], 0, 0, 2), leaf([tags], 0, 1, 0)], end = skip + Math.round(seconds * 48000)
  // A page a second, so that a player finds any place quickly.
  for (let i = 0, at = 0; i < packets.length;) {
    const some = []; let room = 255, long = 0
    while (i < packets.length && long < 48000) { const need = Math.floor(packets[i].length / 255) + 1; if (need > room) break; room -= need; long += lengths[i]; some.push(packets[i++]) }
    at += long; pages.push(leaf(some, i === packets.length ? Math.min(at, end) : at, pages.length, i === packets.length ? 4 : 0))
  }
  return new Blob(pages, { type: 'audio/ogg' })
}
async function opus(sound) {
  const config = { codec: 'opus', sampleRate: RATE, numberOfChannels: 1, bitrate: 32000 }
  if (!globalThis.AudioEncoder || !(await AudioEncoder.isConfigSupported(config).catch(() => null))?.supported) return null
  const packets = [], lengths = []; let failed = null
  const enc = new AudioEncoder({ error: e => { failed = e }, output: c => { const b = new Uint8Array(c.byteLength); c.copyTo(b); packets.push(b); lengths.push(Math.round((c.duration || 20000) * .048)) } })
  try {
    enc.configure(config)
    for (let i = 0; i < sound.length && !failed; i += RATE) {
      const data = sound.slice(i, i + RATE), piece = new AudioData({ format: 'f32-planar', sampleRate: RATE, numberOfFrames: data.length, numberOfChannels: 1, timestamp: Math.round(i / RATE * 1e6), data })
      enc.encode(piece); piece.close()
      while (enc.encodeQueueSize > 10 && !failed) await new Promise(ok => setTimeout(ok, 5))
    }
    await enc.flush()
  } catch { return null } finally { if (enc.state !== 'closed') enc.close() }
  return failed || !packets.length ? null : ogg(packets, lengths, sound.length / RATE)
}
/** The plainest sound file there is, for browsers that can't make Opus. */
function wav(sound, rate) {
  const v = new DataView(new ArrayBuffer(44 + sound.length * 2)), text = (at, s) => [...s].forEach((c, i) => v.setUint8(at + i, c.charCodeAt(0)))
  text(0, 'RIFF'); v.setUint32(4, 36 + sound.length * 2, true); text(8, 'WAVEfmt '); v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true); v.setUint32(24, rate, true); v.setUint32(28, rate * 2, true); v.setUint16(32, 2, true); v.setUint16(34, 16, true); text(36, 'data'); v.setUint32(40, sound.length * 2, true)
  sound.forEach((s, i) => v.setInt16(44 + i * 2, Math.max(-1, Math.min(1, s)) * 32767, true))
  return new Blob([v], { type: 'audio/wav' })
}
/** [blob] as a phone can take it: its bytes, the ending of its name, and how long it plays. Throws 'long' if it plays for over half an hour. */
export async function packed(blob) {
  const sound = await samples(blob, RATE), seconds = sound.length / RATE
  if (seconds > LONGEST) throw new Error('long')
  const small = await opus(sound), made = small || (sound.length * 2 < BIGGEST - 44 ? wav(sound, RATE) : wav(await samples(blob, 12000), 12000))
  return { bytes: new Uint8Array(await made.arrayBuffer()), ext: small ? 'ogg' : 'wav', seconds }
}
