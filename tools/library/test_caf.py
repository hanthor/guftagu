import glob, json, os, shutil, struct, subprocess, sys, zipfile

import pytest

import caf

VOICES = sorted(glob.glob(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../app/src/main/assets/languages/ur/voices/*.ogg')))


def chunks(b):
    assert b[:8] == b'caff\0\1\0\0'
    at, out = 8, {}
    while at < len(b):
        kind, size = struct.unpack('>4sq', b[at:at + 12])
        out[kind] = b[at + 12:at + 12 + size]
        assert len(out[kind]) == size
        at += 12 + size
    return out


def sizes(table):
    out, n = [], 0
    for x in table:
        n = n << 7 | x & 127
        if x < 128:
            out.append(n)
            n = 0
    return out


def test_every_built_in_recording_can_be_repacked():
    assert VOICES
    for path in VOICES:
        ogg = open(path, 'rb').read()
        c = chunks(caf.from_ogg(ogg))
        assert struct.unpack('>d4s5I', c[b'desc']) == (48000, b'opus', 0, 0, 960, 1, 0)
        packets, valid, priming, rest = struct.unpack('>qqii', c[b'pakt'][:24])
        assert packets * 960 == valid + priming + rest and 0 <= rest < 960
        assert priming == struct.unpack('<H', ogg[ogg.index(b'OpusHead') + 10:][:2])[0]
        # The sound itself is the same, packet for packet.
        lengths, at, sound = sizes(c[b'pakt'][24:]), 4, []
        for n in lengths:
            sound.append(c[b'data'][at:at + n])
            at += n
        assert at == len(c[b'data']) and sound == caf.packets(ogg)[0][2:]


def page(granule, *packets, flags=0):
    lacing = b''.join(b'\xff' * (len(p) // 255) + bytes([len(p) % 255]) for p in packets)
    return b'OggS\0' + bytes([flags]) + struct.pack('<qIII', granule, 1, 0, 0) + bytes([len(lacing)]) + lacing + b''.join(packets)


def head(channels=1, gain=0):
    return b'OpusHead\1' + struct.pack('<BHIhB', channels, 312, 24000, gain, 0)


def test_what_cannot_be_repacked_is_refused():
    tags, wide = b'OpusTags', b'\x48' + b'a' * 300   # 20 ms
    good = page(0, head()) + page(0, tags) + page(1500, wide, wide)
    assert struct.unpack('>qqii', chunks(caf.from_ogg(good))[b'pakt'][:24]) == (2, 1188, 312, 420)
    # Page times that run ahead of the sound, as in three built-in recordings.
    ahead = page(0, head()) + page(0, tags) + page(5000, wide, wide)
    assert struct.unpack('>qqii', chunks(caf.from_ogg(ahead))[b'pakt'][:24]) == (2, 1608, 312, 0)
    for bad in (b'RIFF', good[:-5], page(0, head(2)) + page(0, tags) + page(960, wide), page(0, head(gain=256)) + page(0, tags) + page(960, wide),
                page(0, head()) + page(0, tags), page(0, head()) + page(0, tags) + page(1440, wide, b'\x40aa')):   # the last has a 10 ms packet
        with pytest.raises(ValueError):
            caf.from_ogg(bad)


def harvested(tmp_path, monkeypatch, *more):
    pytest.importorskip('numpy')
    import harvest
    r = harvest.Recording('one', ['one.wav'], 30, [(0, 29, 0, 'یہ ایک بات ہے', 'यह एक बात है')], 'Cooking', '', 'Uttar Pradesh', 'Lucknow', 'Woman', '18-30', [])
    monkeypatch.setattr(harvest, 'indicvoices', lambda src: [r])
    monkeypatch.setattr(harvest, 'good', lambda r: '')
    monkeypatch.setattr(harvest.devanagari, 'load', lambda path: None)
    monkeypatch.setattr(harvest, 'encode', lambda r, out: (shutil.copy(VOICES[0], out), (0, 29.35))[1])
    monkeypatch.setattr(sys, 'argv', ['harvest.py', 'indicvoices', 'x', '--model', 'm', '--pack', 'p', '--title', 'P', '--out', str(tmp_path), *more])
    harvest.main()
    with zipfile.ZipFile(tmp_path / 'p.zip') as z:
        return {os.path.splitext(n)[1]: z.read(n) for n in z.namelist() if n not in ('pack.json', 'clips.txt')}


def test_packs_are_ogg_unless_asked(tmp_path, monkeypatch):
    ogg = open(VOICES[0], 'rb').read()
    assert harvested(tmp_path, monkeypatch) == {'.ogg': ogg}
    assert harvested(tmp_path, monkeypatch, '--format', 'caf') == {'.caf': caf.from_ogg(ogg)}


@pytest.mark.skipif(not (shutil.which('ffmpeg') and shutil.which('ffprobe')), reason='needs ffmpeg')
def test_ffmpeg_reads_it(tmp_path):
    f = tmp_path / 'a.caf'
    f.write_bytes(caf.from_ogg(open(VOICES[0], 'rb').read()))
    s = json.loads(subprocess.check_output(['ffprobe', '-v', 'error', '-show_streams', '-of', 'json', f]))['streams']
    assert [(x['codec_name'], x['channels']) for x in s] == [('opus', 1)]
    subprocess.run(['ffmpeg', '-v', 'error', '-xerror', '-i', f, '-f', 'null', '-'], check=True)
