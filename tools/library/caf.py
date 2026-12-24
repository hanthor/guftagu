"""Repacks Ogg Opus as CAF, the container Apple's players have read Opus from for longest. The sound is copied, not compressed again.

ffmpeg isn't used for this: some versions write Opus CAF files that Apple devices won't play, and newer ones refuse to write them.
Layout: https://developer.apple.com/library/archive/documentation/MusicAudio/Reference/CAFSpec/
"""
import struct

RATE = 48000   # Opus counts its samples at this rate, whatever the sound was recorded at

def packets(ogg):
    """The packets of an Ogg file with one stream, and the position its last page gives."""
    out = []; part = b''; at = 0; end = 0
    while at < len(ogg):
        if ogg[at:at + 4] != b'OggS' or len(ogg) < at + 27: raise ValueError('not an Ogg file')
        granule = struct.unpack('<q', ogg[at + 6:at + 14])[0]; n = ogg[at + 26]; lacing = ogg[at + 27:at + 27 + n]; at += 27 + n
        if len(lacing) < n or len(ogg) < at + sum(lacing): raise ValueError('the file is cut short')
        if granule >= 0: end = granule
        for size in lacing:
            part += ogg[at:at + size]; at += size
            if size < 255: out.append(part); part = b''
    if part: raise ValueError('the file is cut short')
    return out, end

def samples(packet):
    """How long an Opus packet lasts (RFC 6716, section 3.1)."""
    if not packet or packet[0] & 3 == 3 and len(packet) < 2: raise ValueError('an empty packet')
    kind = packet[0] >> 3
    frame = (480, 960, 1920, 2880)[kind & 3] if kind < 12 else (480, 960)[kind & 1] if kind < 16 else 120 << (kind & 3)
    return frame * (1, 2, 2, packet[1] & 63 if packet[0] & 3 == 3 else 0)[packet[0] & 3]

def number(n):
    """Seven bits to a byte, highest first; all but the last byte have the top bit set."""
    out = [n & 127]
    while n := n >> 7: out.append(n & 127 | 128)
    return bytes(reversed(out))

def from_ogg(ogg):
    found, end = packets(ogg); head = found[0] if found else b''; sound = found[2:]
    if len(head) < 19 or head[:8] != b'OpusHead' or not sound: raise ValueError('not an Opus recording')
    channels, skip, _, gain, family = struct.unpack('<BHIhB', head[9:19])
    if channels != 1 or gain or family: raise ValueError('only plain mono recordings can be repacked')
    # Some of ffmpeg's files skip a few hundredths of a second in their page times, though no sound is missing. Then the packets are what counts.
    each = samples(sound[0]); end = min(end, len(sound) * each); rest = len(sound) * each - end
    # Apple's decoder wants one length for all packets, given in the header.
    if any(samples(p) != each for p in sound): raise ValueError('packets of different lengths')
    if rest >= each or end <= skip: raise ValueError('the length does not add up')
    chunk = lambda kind, body: struct.pack('>4sq', kind, len(body)) + body
    return (b'caff' + struct.pack('>HH', 1, 0) + chunk(b'desc', struct.pack('>d4s5I', RATE, b'opus', 0, 0, each, 1, 0))
            + chunk(b'chan', struct.pack('>III', 100 << 16 | 1, 0, 0))   # mono
            + chunk(b'pakt', struct.pack('>qqii', len(sound), end - skip, skip, rest) + b''.join(number(len(p)) for p in sound))
            + chunk(b'data', bytes(4) + b''.join(sound)))
