#!/usr/bin/env python3
"""Makes the sound and pictures of the picture books, and checks app/src/main/assets/languages/ur/books.txt against where they came from.

  books.py make <gsn-audio> <gsn-imagebank>    writes voices/book-*.ogg and books/*.jpg, and when each page is said into books.txt
  books.py pack <folder>                       an unpacked pack of them, for wordtimes.py align

<gsn-audio> is a clone of https://gitlab.com/global-asp/gsn-audio, and <gsn-imagebank> one of https://github.com/global-asp/gsn-imagebank.
The first says the licence of each story, which holds for its text and its reading; the second that of its pictures. Only CC BY goes into the app.
make needs ffmpeg, numpy and Pillow.

A book is "# id | number there | title | Urdu title | about", "@ writer | artist | licence | address", and a line for each page:
"= start | end | picture | Urdu | Devanagari | roman | English". The first is its title. After the number of its picture, "+" lets the page be
asked about, and "." only lets the picture stand beside others: pages that look or sound alike would make a question with two answers.
"""
import os, re, subprocess, sys

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "app", "src", "main", "assets", "languages", "ur")
TEXT = os.path.join(HERE, "books.txt")
RATE, GAP, SIDE, QUIET = 24000, 0.5, 440, 0.006


def read(path=TEXT):
    """[(cells of the head, cells of the credit, [cells of each page])]"""
    out = []
    for line in open(path, encoding="utf-8").read().splitlines():
        if not line.strip(): continue
        cells = [c.strip() for c in line[1:].split("|")]
        if line[0] == "#": out.append([cells, None, []])
        elif line[0] == "@": out[-1][1] = cells
        else: out[-1][2].append(cells)
    return out


def write(books, path=TEXT):
    with open(path, "w", encoding="utf-8") as f:
        for head, credit, pages in books:
            for mark, cells in [("#", head), ("@", credit)] + [("=", p) for p in pages]: f.write(mark + " " + " | ".join(cells) + "\n")


def licences(readme):
    """The licence of each story, by its number, from a table in either repository."""
    return {m[1]: f"CC {m[2]} {m[3]}" for m in re.finditer(r"(?m)^\[?(\d{4})\]?.*\[(?:CC )?([A-Z-]+)\]\(https?://creativecommons\.org/licenses/[a-z-]+/([\d.]+)", readme)}


def sound(path):
    """The samples of one page, without the silence around it."""
    import numpy as np
    raw = subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-i", path, "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"], stdout=subprocess.PIPE, check=True).stdout
    x = np.frombuffer(raw, np.float32); n = RATE // 50
    loud = [i for i in range(len(x) // n) if np.sqrt((x[i * n:(i + 1) * n] ** 2).mean()) > QUIET]
    return x[max(0, loud[0] - 5) * n:(loud[-1] + 9) * n]


def make(audio, images):
    import numpy as np
    from PIL import Image
    said, drawn = (licences(open(os.path.join(d, "README.md"), encoding="utf-8").read()) for d in (audio, images))
    os.makedirs(os.path.join(HERE, "books"), exist_ok=True); books = read()
    for head, credit, pages in books:
        id, number = head[:2]
        for whose, all in ("reading", said), ("pictures", drawn):
            if all.get(number) != credit[2] or not credit[2].startswith("CC BY "): sys.exit(f"{id}: the {whose} are under {all.get(number)}, not {credit[2]}")
        files = sorted(os.listdir(os.path.join(audio, "ur", number, "mp3")))
        if len(files) != len(pages): sys.exit(f"{id}: {len(pages)} pages, but {len(files)} were read")
        parts, at = [], 0.0
        for page, file in zip(pages, files):
            x = sound(os.path.join(audio, "ur", number, "mp3", file)); long = len(x) / RATE
            page[:-5] = [f"{at:.2f}", f"{at + long:.2f}"]; at += long + GAP
            parts += [x, np.zeros(int(GAP * RATE), np.float32)]
        out = os.path.join(HERE, "voices", f"book-{id}.ogg")
        subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-af", "loudnorm=I=-18:TP=-2:LRA=9,aresample=24000", "-map_metadata", "-1",
                        "-fflags", "+bitexact", "-c:a", "libopus", "-b:a", "24k", "-page_duration", "60000", out], input=np.concatenate(parts).tobytes(), check=True)
        for n in sorted({p[2][:2] for p in pages}):
            Image.open(os.path.join(images, number, n + ".jpg")).convert("RGB").resize((SIDE, SIDE), Image.LANCZOS).save(os.path.join(HERE, "books", f"{id}-{n}.jpg"), quality=72, optimize=True, progressive=True)
    write(books)


def pack(folder):
    os.makedirs(folder, exist_ok=True)
    with open(os.path.join(folder, "clips.txt"), "w", encoding="utf-8") as f:
        for head, _, pages in read():
            f.write(f"# book-{head[0]} | 1 | {head[2]} | | | {pages[-1][1]}\n")
            for p in pages: f.write(f"= {p[0]} | {p[1]} | {p[3]} | {p[4]}\n")
            link = os.path.join(folder, f"book-{head[0]}.ogg")
            if not os.path.exists(link): os.symlink(os.path.abspath(os.path.join(HERE, "voices", f"book-{head[0]}.ogg")), link)


if __name__ == "__main__":
    {"make": make, "pack": pack}[sys.argv[1]](*sys.argv[2:])
