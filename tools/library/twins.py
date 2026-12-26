#!/usr/bin/env python3
"""Builds the Hindi-Urdu spectrum word-twins database (twins.tsv, CC BY-SA 4.0).

Subcommands:
  twins.py build --words <words.tsv> --out <twins.tsv> [--hindi <Hindi.jsonl[.gz]>]
                 [--urdu <Urdu.jsonl[.gz]>] [--overrides <twins_overrides.tsv>]
                 [--full-export <full.tsv>] [--indowordnet <iwn_dir> --iwn-export <iwn.tsv>]
  twins.py stats <twins.tsv>
  twins.py validate <twins.tsv> <words.tsv>

Licensing boundary:
  The shipped twins.tsv combines Wiktionary (kaikki.org, CC BY-SA 4.0) with Guftagu's
  curated overrides (also CC BY-SA 4.0). Optional --indowordnet input (GNU FDL lexicon)
  is always written to a separate --iwn-export file and never mixed into twins.tsv.
"""
import argparse
import collections
import gzip
import json
import os
import re
import sys
import unicodedata

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from dictionary import ASSETS, hi_key, ur_key  # noqa: E402
from nastaliq import by_rule as hi_to_ur_rule  # noqa: E402

LICENSE_HEADER = (
    "# Hindi-Urdu spectrum word twins — CC BY-SA 4.0 "
    "(adapted from Wiktionary via kaikki.org + Guftagu curated anchors; separate from MIT code)\n"
    "# hi_key\tstop\torigin\ttwins  "
    "(stops: 0=pure Hindi, 1=everyday Hindi, 2=shared Hindustani, 3=Urdu-leaning, 4=literary Urdu; "
    "twin is hi:stop if in words.tsv, else hi:stop:ur:ro, with :en after an English loan)\n"
)

IWN_HEADER = (
    "# IndoWordNet Hindi-Urdu aligned synsets — GNU FDL (IIT Bombay CFILT IndoWordNet via pyiwn)\n"
    "# Keep separate from CC BY-SA 4.0 twins.tsv.\n"
    "# synset_id\tpos\thindi_lemmas\turdu_lemmas\n"
)

VALID_ORIGINS = {"sa", "ia", "pa", "en", "mix"}

# ---- Romanization mirroring core/src/commonMain/kotlin/app/guftagu/Roman.kt
_CON = dict(
    zip(
        "कखगघङचछजझञटठडढणतथदधनपफबभमयरलवशषसह",
        "k kh g gh n ch chh j jh n t th d dh n t th d dh n p ph b bh m y r l v sh sh s h".split(),
    )
)
_DOT = {"क": "q", "ख": "kh", "ग": "gh", "ज": "z", "फ": "f", "ड": "d", "ढ": "dh"}
_VOW = dict(
    zip(
        "अआइईउऊऋएऐओऔऑािीुूृेैोौॉ",
        "a aa i ee u oo ri e ai o au o aa i ee u oo ri e ai o au o".split(),
    )
)
_USUAL = {
    "वह": "woh", "यह": "yeh", "में": "mein", "मैं": "main", "नहीं": "nahin", "कि": "ki",
    "और": "aur", "हूँ": "hoon", "हूं": "hoon", "न": "na", "ये": "ye", "वो": "vo",
    "मैंने": "maine", "पहले": "pehle", "बहुत": "bahut", "कह": "keh", "रह": "reh", "शहर": "shehar",
}
_BUILT = dict(zip("\u0958\u0959\u095A\u095B\u095C\u095D\u095E", "कखगजडढफ"))
_DEVA_WORD = re.compile(r"[\u0900-\u0963]+")


def _roman_word(w: str) -> str:
    if w in _USUAL:
        return _USUAL[w]
    d = "".join((_BUILT[c] + "\u093C") if c in _BUILT else c for c in w)
    out = []  # list of [str, is_vowel, is_inherent]
    for i, c in enumerate(d):
        nxt = d[i + 1] if i + 1 < len(d) else None
        if c in _CON:
            out.append([_DOT.get(c, _CON[c]) if nxt == "\u093C" else _CON[c], False, False])
            out.append(["a", True, True])
        elif c in _VOW:
            if c >= "\u093E" and out:
                out.pop()
            out.append([_VOW[c], True, False])
        elif c == "\u094D":
            if out:
                out.pop()
        elif c in ("\u0902", "\u0901"):
            out.append(["m" if nxt and nxt in "पफबभ" else "n", False, False])
        elif c == "\u0903":
            out.append(["h", False, False])
    if len(out) > 2 and out[-1][2]:
        out.pop()
    for i in range(len(out) - 3, 1, -1):
        if out[i][2] and not out[i - 1][1] and out[i - 2][1] and not out[i + 1][1] and out[i + 2][1]:
            out.pop(i)
    s = "".join(x[0] for x in out).replace("ie", "iye")
    if len(s) > 2:
        s = re.sub(r"aa$", "a", s)
        s = re.sub(r"ee$", "i", s)
    return s


def to_roman(text: str) -> str:
    return _DEVA_WORD.sub(lambda m: _roman_word(m.group(0)), text).replace("।", ".").strip()


# ---- Script / Orthography heuristics
_UR_SIG = re.compile(r"[قخغزژفعحصضطظثذ]")
_HI_NUKTA = re.compile(r"[क़ख़ग़ज़फ़]")
_HI_SKT = re.compile(
    r"क्ष|त्र|ज्ञ|ऋ|ष|ः|स्[तथनपव]|प्र|अव|त्[तय]|द्[यव]|व्य|त्य|न्य|र्य|न्त|न्द|स्थ|श्व|ह्य|र्[णमवदतकपगबजच]|ण"
)
_DEVA_RE = re.compile(r"^[\u0900-\u097f]+(?:[ -][\u0900-\u097f]+)*$")
_UR_RE = re.compile(r"^[\u0600-\u06ff]+(?:[ -][\u0600-\u06ff]+)*$")
_RUDE_RE = re.compile(
    r"\b(fuck\w*|cunt|whore|slut|bitch|bastard|motherfucker|sisterfucker|dick|pussy|arse|asshole|shit|faggot|fag|nigger)\b",
    re.I,
)
_SKIP_TAGS = {"vulgar", "slur", "ethnic slur", "derogatory", "offensive", "obsolete", "archaic", "nonce-word"}
_LIT_TAGS = {"literary", "poetic", "bookish"}
_FORMAL_TAGS = {"formal"}
_AR_TAGS = {"dated", "archaic", "obsolete"}
_COLLOQ_TAGS = {"colloquial", "informal", "slang"}

_GENERIC_GLOSSES = {
    "to be", "to do", "to make", "to go", "to come", "to take", "to give", "to get", "to put",
    "to keep", "to have", "to become", "to say", "to tell", "to see", "to look", "to know",
    "good", "bad", "very", "also", "then", "and", "or", "but", "not", "this", "that", "one",
    "two", "three", "name", "place", "type", "kind", "form", "part", "thing", "person", "man",
    "woman", "time", "day", "way", "like", "with", "from", "into", "over", "under", "more",
    "less", "much", "many", "some", "all", "any", "well", "just", "only", "here", "there",
    "when", "where", "what", "which", "who", "how", "why", "yes", "no", "hey", "oh", "well",
    "sir", "madam", "dear", "true", "false", "same", "other", "such", "even", "ever", "still",
    "small", "large", "big", "little", "long", "short", "high", "low", "right", "left", "back",
    "head", "hand", "side", "work", "word", "call", "turn", "fall", "run", "set", "play",
    "move", "hold", "bring", "stand", "leave", "open", "close", "break", "cut", "feel", "mean",
    "show", "find", "mind", "line", "point", "case", "fact", "state", "force", "power", "free",
    "fine", "nice", "real", "full", "hard", "soft", "cold", "hot", "fast", "slow", "near",
    "far", "late", "early", "dark", "light", "old", "new", "young", "own", "self", "body",
}

_CONTENT_POS = {"noun", "verb", "adj", "adv", "intj"}
_SHORT_POS = {
    "noun": "n", "verb": "v", "adj": "adj", "adv": "adv", "intj": "intj",
    "conj": "conj", "postp": "post", "postposition": "post", "pron": "pron",
    "det": "det", "num": "num", "particle": "part", "phrase": "phrase",
}
_TSV_CONTENT_POS = {"n", "v", "adj", "adv", "intj"}


def open_text(path: str):
    return gzip.open(path, "rt", encoding="utf8") if path.endswith(".gz") else open(path, encoding="utf8")


def clean_word(w: str) -> str:
    w = unicodedata.normalize("NFC", (w or "").strip())
    w = re.sub(r"[\u064b-\u0655\u0670\u0640]", "", w)
    w = w.strip(" .,;:!?\"'()[]{}«»“”‘’।۔،؟/\\|")
    return w


def clean_deva_head(w: str) -> str:
    w = clean_word(w)
    if not w or not _DEVA_RE.match(w):
        return ""
    if any(ch in w for ch in "\t,|:\f"):
        return ""
    return w


def clean_ur_head(w: str) -> str:
    w = clean_word(w)
    if not w or not _UR_RE.match(w):
        return ""
    if any(ch in w for ch in "\t,|:\f"):
        return ""
    return w


def _deva_to_ur_fallback(hi_word: str, hi_to_ur_map: dict[str, str] | None = None) -> str:
    parts = []
    for tok in re.split(r"[\s-]+", hi_word):
        if not tok:
            continue
        k = hi_key(tok)
        if hi_to_ur_map and k in hi_to_ur_map:
            parts.append(hi_to_ur_map[k])
            continue
        try:
            u = hi_to_ur_rule(tok)
        except Exception:
            return ""
        if not u or not re.search(r"[\u0621-\u06d3]", u):
            return ""
        parts.append(u)
    return clean_ur_head(" ".join(parts))


# ---- Etymology / origin detection
_SA_LANGS = {"sa", "inc-sa", "sa-ved", "sa-cls"}
_PA_LANGS = {"fa", "fa-cls", "pal", "ar", "trk", "ota", "tr", "ug", "uz", "az", "chg", "ps", "ku", "xpr"}
_IA_LANGS = {"pra", "psu", "pmh", "pka", "inc-ash", "inc-ohi", "inc-hnd", "inc-mgd", "inc-apa", "inc-pka", "inc-pra", "inc-gnd", "pi", "hi-mid"}
_EN_LANGS = {"en", "pt", "fr", "nl", "de", "it", "es"}


def detect_origin(entry: dict, hi_word: str = "", ur_word: str = "") -> str:
    """Classifies word origin as 'sa', 'ia', 'pa', 'en', or 'mix' from Wiktionary etymology + script."""
    tmpls = entry.get("etymology_templates") or []
    found_langs = set()
    sa_borrowed = False
    ia_inherited = False
    pa_borrowed = False
    en_borrowed = False
    for t in tmpls:
        name = (t.get("name") or "").lower()
        args = t.get("args") or {}
        if name in ("lbor", "bor", "bor+", "slbor", "ubor", "obor", "ts", "learned borrowing", "borrowed"):
            src = (args.get("2") or "").lower()
            if src in _SA_LANGS:
                sa_borrowed = True
            elif src in _PA_LANGS:
                pa_borrowed = True
            elif src in _EN_LANGS:
                en_borrowed = True
            found_langs.add(src)
        elif name in ("inh", "inh+", "inherited"):
            src = (args.get("2") or "").lower()
            if src in _IA_LANGS or src in _SA_LANGS:
                ia_inherited = True
            found_langs.add(src)
        elif name == "root":
            src = (args.get("2") or "").lower()
            if src in _PA_LANGS:
                pa_borrowed = True
        elif name == "etymon":
            rel = (args.get("2") or "").lower()
            src_arg = (args.get("3") or "").lower().split(":")[0]
            if rel in (":inh", ":inherited") or src_arg in _IA_LANGS:
                ia_inherited = True
            elif rel in (":lbor", ":slbor") and src_arg in _SA_LANGS:
                sa_borrowed = True
            elif src_arg in _PA_LANGS:
                pa_borrowed = True
            elif src_arg in _EN_LANGS:
                en_borrowed = True
        elif name in ("der", "der+"):
            src = (args.get("2") or "").lower()
            if src in _PA_LANGS:
                pa_borrowed = True
            elif src in _EN_LANGS:
                en_borrowed = True
            elif src in _SA_LANGS and not ia_inherited:
                sa_borrowed = True
            elif src in _IA_LANGS:
                ia_inherited = True
            found_langs.add(src)

    # Check etymology_text as secondary signal when templates are absent
    if not (sa_borrowed or ia_inherited or pa_borrowed or en_borrowed):
        et = (entry.get("etymology_text") or "").lower()
        if any(k in et for k in ("learned borrowing from sanskrit", "semi-learned borrowing from sanskrit", "tatsama")):
            sa_borrowed = True
        elif any(k in et for k in ("inherited from ", "from prakrit", "from shauraseni", "tadbhava")):
            ia_inherited = True
        elif any(k in et for k in ("borrowed from persian", "borrowed from arabic", "from persian", "from arabic", "from classical persian", "from ottoman turkish", "from chagatai", "from turkic")):
            pa_borrowed = True
        elif any(k in et for k in ("borrowed from english", "from english", "from portuguese")):
            en_borrowed = True
        elif "from sanskrit" in et:
            sa_borrowed = True

    # Resolve multi-origin words cleanly
    hits = [k for k, v in (("sa", sa_borrowed), ("pa", pa_borrowed), ("en", en_borrowed), ("ia", ia_inherited)) if v]
    if len(hits) == 1:
        return hits[0]
    if "pa" in hits and "sa" in hits:
        return "mix"
    if "ia" in hits and "sa" in hits:
        # "inherited from ... <- ultimately Sanskrit" is inherited Indo-Aryan unless explicitly lbor
        return "ia"
    if "en" in hits:
        return "en"
    if "pa" in hits:
        return "pa"
    if "sa" in hits:
        return "sa"
    if "ia" in hits:
        return "ia"

    return orthography_origin(hi_word, ur_word)


def orthography_origin(hi_word: str = "", ur_word: str = "") -> str:
    """Fallback origin guess when Wiktionary etymology is absent."""
    hi_n = unicodedata.normalize("NFD", hi_word or "")
    has_pa = bool(_UR_SIG.search(ur_word or "") or _HI_NUKTA.search(hi_n))
    has_skt = bool(_HI_SKT.search(hi_word or ""))
    if has_pa and not has_skt:
        return "pa"
    if has_skt and not has_pa:
        return "sa"
    return "ia" if (hi_word or ur_word) else "mix"


def score_stop(
    origin: str,
    rank: int | None,
    in_hi_wikt: bool,
    in_ur_wikt: bool,
    is_literary: bool = False,
    is_formal: bool = False,
    is_archaic: bool = False,
    override: int | None = None,
) -> int:
    """Maps a word onto the 5-stop Hindi-Urdu spectrum (0=pure Hindi .. 4=literary Urdu)."""
    if override is not None:
        return int(override)
    r = rank if rank is not None else 99999
    if origin == "sa":
        if (not in_ur_wikt) or is_literary or is_archaic or r >= 2500:
            return 0
        return 1
    if origin == "pa":
        if is_literary or is_archaic or r >= 4500 or (in_ur_wikt and not in_hi_wikt):
            return 4
        if r >= 1200 or is_formal:
            return 3
        return 2
    if origin == "en":
        return 2
    if origin == "ia":
        if r < 4000 or (in_hi_wikt and in_ur_wikt):
            return 2
        if in_hi_wikt and not in_ur_wikt:
            return 1
        if in_ur_wikt and not in_hi_wikt:
            return 3
        return 2
    # mix
    if in_hi_wikt and not in_ur_wikt:
        return 1
    if in_ur_wikt and not in_hi_wikt:
        return 3
    return 2


# ---- Reading overrides, words.tsv, and Wiktionary dumps
def _override_items(path: str):
    """Yields each curated line as [(word, stop, flag)]; flag is "", "en" or "en=<Urdu spelling>"."""
    if not path or not os.path.exists(path):
        return
    with open(path, encoding="utf8") as f:
        for raw in f:
            line = raw.strip()
            if not line or line.startswith("#"):
                continue
            parts = line.split("\t")
            if len(parts) < 2:
                continue
            items = []
            for item in parts[1].split(","):
                bits = item.strip().split(":")
                if len(bits) < 2:
                    continue
                word = clean_deva_head(bits[0])
                if word and hi_key(word):
                    items.append((word, max(0, min(4, int(bits[1].strip()))), bits[2].strip() if len(bits) > 2 else ""))
            yield items


def load_english(path: str) -> dict[str, str]:
    """hi_key -> Urdu spelling (may be blank) of every word the curated file marks as an English loan."""
    english: dict[str, str] = {}
    for items in _override_items(path):
        for word, _, flag in items:
            name, _, ur = flag.partition("=")
            if name == "en":
                k = hi_key(word)
                english[k] = english.get(k) or clean_ur_head(ur)
    return english


def load_overrides(path: str) -> tuple[list[list[tuple[str, int]]], dict[str, int]]:
    clusters: list[list[tuple[str, int]]] = []
    stops: dict[str, int] = {}
    for items in _override_items(path):
        cluster = [(word, stop) for word, stop, _ in items]
        for word, stop in cluster:
            stops.setdefault(hi_key(word), stop)
        if len(cluster) >= 2:
            clusters.append(cluster)
    return clusters, stops


def load_words_tsv(path: str):
    """Returns (heads_by_hi_key, ur_to_hi_keys, ranks_by_hi_key, words_rows)."""
    rows = []
    by_hi: dict[str, dict] = {}
    ur_to_hi: dict[str, list[str]] = collections.defaultdict(list)
    with open(path, encoding="utf8") as f:
        for raw in f:
            line = raw.rstrip("\n")
            if not line or line.startswith("#"):
                continue
            c = line.split("\t")
            if len(c) < 6:
                continue
            rank = len(rows)
            ur, hi, ro, parts_s, same_s, near_s = c[0], c[1], c[2], c[3], c[4], c[5]
            k = hi_key(hi)
            if not k:
                continue
            pos_set = set()
            glosses = set()
            rude = False
            for p in parts_s.split("|"):
                head = p.split("~")[0].split("#")
                kind = head[0].lstrip("*").split()[0]
                if kind:
                    pos_set.add(kind)
                for s in head[1:2]:
                    if any(tag in s for tag in ("[vulgar]", "[slur]", "[insult]")):
                        rude = True
                    g = re.sub(r"^\[[^\]]+\]", "", s).strip().lower()
                    for seg in re.split(r"[;,]", g):
                        seg = seg.strip()
                        if 4 <= len(seg) <= 28 and re.fullmatch(r"[a-z][a-z -]+", seg):
                            if seg not in _GENERIC_GLOSSES and len(seg.split()) <= 3:
                                glosses.add((kind, seg))
            info = {
                "rank": rank, "ur": ur, "hi": hi, "ro": ro or to_roman(hi),
                "pos": pos_set, "glosses": glosses, "rude": rude, "is_loan": "loan" in pos_set,
                "same": [x.strip() for x in same_s.split(",") if x.strip()],
                "hi_key": k,
            }
            rows.append(info)
            if k not in by_hi:
                by_hi[k] = info
            uk = ur_key(ur)
            if uk and k not in ur_to_hi[uk]:
                ur_to_hi[uk].append(k)
    return by_hi, ur_to_hi, rows


def _extract_gloss_tokens(gloss: str) -> set[str]:
    clean = re.sub(r"\([^)]*\)", "", gloss.lower())
    return {w[:5] for w in re.findall(r"[a-z]{3,}", clean)} - {"the", "and", "for", "with", "one", "that", "this", "from", "into"}


def _primary_glosses(gloss_text: str) -> list[str]:
    out = []
    for seg in re.split(r"[;,]", gloss_text.lower()):
        seg = seg.strip(" .:")
        if 4 <= len(seg) <= 28 and re.fullmatch(r"[a-z][a-z -]+", seg):
            if seg not in _GENERIC_GLOSSES and len(seg.split()) <= 3:
                out.append(seg)
    return out


class WiktLexeme:
    __slots__ = (
        "hi", "ur", "ro", "pos", "origin", "in_hi", "in_ur", "literary", "formal", "archaic",
        "rude", "colloq", "syn_raw", "ant_raw", "thesaurus", "gloss_tokens", "primary_glosses", "sense_count",
    )

    def __init__(self):
        self.hi = ""
        self.ur = ""
        self.ro = ""
        self.pos = ""
        self.origin = "mix"
        self.in_hi = False
        self.in_ur = False
        self.literary = False
        self.formal = False
        self.archaic = False
        self.rude = False
        self.colloq = False
        self.syn_raw: list[tuple[str, str, str]] = []  # (word, thesaurus_src, pos)
        self.ant_raw: list[str] = []
        self.thesaurus: set[str] = set()
        self.gloss_tokens: set[str] = set()
        self.primary_glosses: set[tuple[str, str]] = set()
        self.sense_count = 0


def parse_wiktionary(hi_path: str | None, ur_path: str | None, ur_to_hi_tsv: dict[str, list[str]]):
    """Parses Hindi and Urdu kaikki.org JSONL(.gz) files into hi_key-indexed metadata."""
    lex: dict[str, WiktLexeme] = {}
    ur_to_hi_all: dict[str, str] = {}
    for uk, ks in ur_to_hi_tsv.items():
        if ks:
            ur_to_hi_all[uk] = ks[0]

    def get_lex(k: str) -> WiktLexeme:
        x = lex.get(k)
        if x is None:
            x = WiktLexeme()
            lex[k] = x
        return x

    def ingest(path: str, lang: str):
        is_hi = lang == "Hindi"
        with open_text(path) as f:
            for line in f:
                if not line.strip():
                    continue
                e = json.loads(line)
                pos_raw = (e.get("pos") or "").lower()
                pos = _SHORT_POS.get(pos_raw, "")
                if not pos:
                    continue
                word = clean_word(e.get("word") or "")
                if not word:
                    continue
                senses = e.get("senses") or []
                if not senses:
                    continue
                # Skip pure inflection/form-of stubs with no real meaning
                if all(s.get("form_of") or s.get("alt_of") for s in senses) and not any(s.get("synonyms") for s in senses):
                    continue

                hi_word = clean_deva_head(word) if is_hi else ""
                ur_word = "" if is_hi else clean_ur_head(word)
                ro = ""
                for fm in e.get("forms") or []:
                    ftags = set(fm.get("tags") or [])
                    form_s = clean_word(fm.get("form") or "")
                    if is_hi and not ur_word and ("Urdu" in ftags) and "table-tags" not in ftags:
                        cand = clean_ur_head(re.split(r"[،,/]", form_s)[0])
                        if cand:
                            ur_word = cand
                    if (not is_hi) and not hi_word and (ftags & {"Hindi", "Devanagari"}) and "table-tags" not in ftags:
                        cand = clean_deva_head(re.split(r"[،,/]", form_s)[0])
                        if cand:
                            hi_word = cand

                if not is_hi and not hi_word and ur_word:
                    uk = ur_key(ur_word)
                    if uk in ur_to_hi_all:
                        hi_word = ur_to_hi_all[uk]
                if not hi_word:
                    continue
                hk = hi_key(hi_word)
                if not hk:
                    continue

                if ur_word:
                    ur_to_hi_all.setdefault(ur_key(ur_word), hk)

                x = get_lex(hk)
                if not x.hi:
                    x.hi = hi_word
                if ur_word and not x.ur:
                    x.ur = ur_word
                if not x.ro:
                    x.ro = to_roman(hi_word)
                if is_hi:
                    x.in_hi = True
                else:
                    x.in_ur = True
                if not x.pos:
                    x.pos = pos

                orig = detect_origin(e, hi_word, ur_word or x.ur)
                # Prefer explicit non-mix origin from Hindi or Urdu Wiktionary
                if x.origin == "mix" or (orig != "mix" and is_hi):
                    x.origin = orig

                all_tags = set()
                has_good_sense = False
                first_good = True
                for s in senses:
                    stags = {t.lower() for t in (s.get("tags") or [])}
                    qual = (s.get("qualifier") or "").lower()
                    for qt in qual.split(","):
                        if qt.strip():
                            stags.add(qt.strip())
                    all_tags |= stags
                    glosses = s.get("glosses") or []
                    gtxt = " ".join(glosses)
                    if _RUDE_RE.search(gtxt) or (stags & {"vulgar", "slur", "ethnic slur", "derogatory", "offensive"}):
                        x.rude = True
                    if not (stags & _SKIP_TAGS) and not s.get("form_of") and not s.get("alt_of"):
                        has_good_sense = True
                        x.sense_count += 1
                        x.gloss_tokens |= _extract_gloss_tokens(gtxt)
                        if first_good and pos in _TSV_CONTENT_POS:
                            for pg in _primary_glosses(glosses[0] if glosses else ""):
                                x.primary_glosses.add((pos, pg))
                            first_good = False
                    for syn in s.get("synonyms") or []:
                        sw = clean_word(syn.get("word") or "")
                        src = (syn.get("source") or "").strip()
                        if src.startswith("Thesaurus:"):
                            x.thesaurus.add(src)
                        if sw and len(sw) <= 32:
                            x.syn_raw.append((sw, src, pos))
                    for ant in s.get("antonyms") or []:
                        aw = clean_word(ant.get("word") or "")
                        if aw and len(aw) <= 32:
                            x.ant_raw.append(aw)
                for syn in e.get("synonyms") or []:
                    sw = clean_word(syn.get("word") or "")
                    src = (syn.get("source") or "").strip()
                    if src.startswith("Thesaurus:"):
                        x.thesaurus.add(src)
                    if sw and len(sw) <= 32:
                        x.syn_raw.append((sw, src, pos))
                for ant in e.get("antonyms") or []:
                    aw = clean_word(ant.get("word") or "")
                    if aw and len(aw) <= 32:
                        x.ant_raw.append(aw)

                if has_good_sense:
                    # Only mark literary/formal/archaic when ALL good senses aren't plain/colloquial
                    if all_tags & _LIT_TAGS and not (all_tags & _COLLOQ_TAGS):
                        x.literary = True
                    if all_tags & _FORMAL_TAGS and not (all_tags & _COLLOQ_TAGS):
                        x.formal = True
                    if all_tags & _AR_TAGS and not (all_tags & _COLLOQ_TAGS):
                        x.archaic = True
                    if all_tags & _COLLOQ_TAGS:
                        x.colloq = True

    if hi_path and os.path.exists(hi_path):
        ingest(hi_path, "Hindi")
    if ur_path and os.path.exists(ur_path):
        ingest(ur_path, "Urdu")
    return lex, ur_to_hi_all


# ---- Twin database assembly
def _resolve_syn_key(raw_word: str, ur_to_hi_all: dict[str, str], lex: dict[str, WiktLexeme], by_hi_tsv: dict[str, dict]) -> str:
    w = clean_word(raw_word)
    if not w:
        return ""
    if re.search(r"[\u0900-\u0963]", w):
        hk = hi_key(w)
        if hk and (hk in by_hi_tsv or hk in lex):
            return hk
    elif re.search(r"[\u0600-\u06ff]", w):
        uk = ur_key(w)
        if uk in ur_to_hi_all:
            return ur_to_hi_all[uk]
    return ""


def _build_graph(
    by_hi_tsv: dict[str, dict],
    ur_to_hi_tsv: dict[str, list[str]],
    lex: dict[str, WiktLexeme],
    ur_to_hi_all: dict[str, str],
    clusters: list[list[tuple[str, int]]],
    override_stops: dict[str, int],
    english: dict[str, str] | None = None,
):
    english = english or {}
    all_keys = set(by_hi_tsv.keys()) | set(lex.keys())
    for cl in clusters:
        for w, _ in cl:
            all_keys.add(hi_key(w))

    # Build display metadata & stop/origin per key
    meta: dict[str, dict] = {}
    for k in all_keys:
        t = by_hi_tsv.get(k)
        w = lex.get(k)
        hi = (t["hi"] if t else (w.hi if w else "")) or k
        ur = (t["ur"] if t else (w.ur if w else "")) or ""
        ro = (t["ro"] if t else (w.ro if w else "")) or to_roman(hi)
        rank = t["rank"] if t else None
        origin = "en" if (k in english or (t and t.get("is_loan"))) else (w.origin if w else orthography_origin(hi, ur))
        if not t:
            ur = english.get(k) or ur
        stop = score_stop(
            origin=origin,
            rank=rank,
            in_hi_wikt=bool(w.in_hi) if w else bool(t),
            in_ur_wikt=bool(w.in_ur) if w else False,
            is_literary=bool(w.literary) if w else False,
            is_formal=bool(w.formal) if w else False,
            is_archaic=bool(w.archaic) if w else False,
            override=override_stops.get(k),
        )
        meta[k] = {
            "hi": hi, "ur": ur, "ro": to_roman(hi), "rank": rank, "origin": origin, "stop": stop,
            "in_tsv": t is not None, "rude": bool((t and t["rude"]) or (w and w.rude)),
            "archaic": bool(w and w.archaic), "pos": (t["pos"] if t else ({w.pos} if w and w.pos else set())),
        }

    # Ensure override cluster display forms exist cleanly
    for cl in clusters:
        for word, stop in cl:
            k = hi_key(word)
            if k in meta:
                meta[k]["stop"] = stop
                if not meta[k]["in_tsv"] and not meta[k]["hi"]:
                    meta[k]["hi"] = word

    # Build bidirectional antonym block-list from Wiktionary
    antonyms: dict[str, set[str]] = collections.defaultdict(set)
    for a, w in lex.items():
        for aw in w.ant_raw:
            b = _resolve_syn_key(aw, ur_to_hi_all, lex, by_hi_tsv)
            if b and b != a:
                antonyms[a].add(b)
                antonyms[b].add(a)

    # Directed candidate edges: edges[a][b] = max confidence
    edges: dict[str, dict[str, int]] = collections.defaultdict(dict)

    def add_edge(a: str, b: str, conf: int, bidir: bool = True):
        if not a or not b or a == b or a not in meta or b not in meta:
            return
        if conf < 95 and b in antonyms.get(a, ()):
            return
        if meta[b]["rude"] and not meta[a]["rude"]:
            return
        if meta[b]["archaic"] and conf < 90:
            return
        if conf > edges[a].get(b, 0):
            edges[a][b] = conf
        if bidir:
            if not (meta[a]["rude"] and not meta[b]["rude"]) and not (meta[a]["archaic"] and conf < 90):
                if conf > edges[b].get(a, 0):
                    edges[b][a] = conf

    # Tier 1: curated overrides (always bidirectional, highest confidence)
    for cl in clusters:
        ks = [hi_key(w) for w, _ in cl]
        for i, a in enumerate(ks):
            for b in ks[i + 1 :]:
                add_edge(a, b, 100, bidir=True)

    # Tier 2: Wiktionary sense-level synonyms (no blind Thesaurus expansion)
    raw_links: dict[str, set[str]] = collections.defaultdict(set)
    for a, w in lex.items():
        if w.rude:
            continue
        for sw, src, pos in w.syn_raw:
            b = _resolve_syn_key(sw, ur_to_hi_all, lex, by_hi_tsv)
            if not b or b == a:
                continue
            # POS compatibility guard against homographs
            pos_a = meta[a]["pos"]
            pos_b = meta[b]["pos"]
            if pos_a and pos_b and not (pos_a & pos_b):
                continue
            if not (pos_a & _TSV_CONTENT_POS or pos in _TSV_CONTENT_POS):
                continue
            raw_links[a].add(b)

    for a, bs in raw_links.items():
        wa = lex.get(a)
        for b in bs:
            wb = lex.get(b)
            mutual = a in raw_links.get(b, ())
            shared_th = bool(wa and wb and (wa.thesaurus & wb.thesaurus))
            gloss_ov = bool(wa and wb and (wa.gloss_tokens & wb.gloss_tokens))
            if mutual:
                add_edge(a, b, 85, bidir=True)
            elif shared_th and gloss_ov:
                add_edge(a, b, 72, bidir=True)
            elif gloss_ov:
                add_edge(a, b, 65, bidir=True)
            elif wb and wb.sense_count <= 2 and len(bs) <= 12:
                add_edge(a, b, 55, bidir=False)

    # Tier 3: Cross-register shared (POS, first-sense primary English gloss)
    gloss_index: dict[tuple[str, str], list[str]] = collections.defaultdict(list)
    for k in all_keys:
        if meta[k]["rude"] or meta[k]["origin"] == "en":
            continue
        gs = set()
        if k in by_hi_tsv:
            gs |= by_hi_tsv[k]["glosses"]
        if k in lex:
            gs |= lex[k].primary_glosses
        for g in gs:
            if g[0] in ("n", "v", "adj", "adv"):
                gloss_index[g].append(k)

    for g, members in gloss_index.items():
        uniq = list(dict.fromkeys(members))
        if not (2 <= len(uniq) <= 4):
            continue
        for i, a in enumerate(uniq):
            for b in uniq[i + 1 :]:
                oa, ob = meta[a]["origin"], meta[b]["origin"]
                cross_fam = (oa == "pa" and ob in ("sa", "ia")) or (ob == "pa" and oa in ("sa", "ia")) or (oa == "sa" and ob == "ia") or (ob == "sa" and oa == "ia")
                if cross_fam:
                    add_edge(a, b, 45, bidir=True)

    # Tier 4: words.tsv 'same' column fallback (content POS only, skip English loans)
    for k, info in by_hi_tsv.items():
        if not (info["pos"] & _TSV_CONTENT_POS) or info["rude"] or info.get("is_loan"):
            continue
        for s in info["same"]:
            b = _resolve_syn_key(s, ur_to_hi_all, lex, by_hi_tsv)
            if not b or b == k or meta[b]["origin"] == "en":
                continue
            if not (meta[b]["pos"] & _TSV_CONTENT_POS):
                continue
            if not (info["pos"] & meta[b]["pos"]):
                continue
            if meta[k]["origin"] != meta[b]["origin"] or abs(meta[k]["stop"] - meta[b]["stop"]) >= 1:
                add_edge(k, b, 32, bidir=True)

    return meta, edges


def _pick_balanced_twins(a: str, candidates: dict[str, int], meta: dict[str, dict], limit: int = 6) -> list[str]:
    """Selects up to [limit] twins balancing register spread (0-1 / 2 / 3-4), confidence, and rank."""
    self_stop = meta[a]["stop"]

    def sort_key(item):
        b, conf = item
        mb = meta[b]
        diff = mb["stop"] != self_stop
        return (
            -1 if conf >= 95 else 0,
            0 if mb["origin"] != "en" else 1,
            -(conf // 15),
            0 if diff else 1,
            0 if mb["in_tsv"] else 1,
            mb["rank"] if mb["rank"] is not None else 99999,
            b,
        )

    ranked = [b for b, _ in sorted(candidates.items(), key=sort_key)]
    picked: list[str] = []
    seen: set[str] = set()
    # A curated English loan always has a place, so the page shows all three sides.
    if meta[a]["origin"] != "en":
        for b in ranked:
            if candidates[b] >= 95 and meta[b]["origin"] == "en":
                picked.append(b)
                seen.add(b)
                break
    by_band = {0: [], 1: [], 2: []}
    for b in ranked:
        st = meta[b]["stop"]
        band = 0 if st <= 1 else (1 if st == 2 else 2)
        by_band[band].append(b)
    self_band = 0 if self_stop <= 1 else (1 if self_stop == 2 else 2)
    other_bands = [bd for bd in (0, 1, 2) if bd != self_band]
    for bd in other_bands + [self_band]:
        for b in by_band[bd][:2]:
            if b not in seen and len(picked) < limit:
                picked.append(b)
                seen.add(b)
    for b in ranked:
        if b not in seen and len(picked) < limit:
            picked.append(b)
            seen.add(b)
    return picked


def _format_twin(b: str, meta: dict[str, dict], hi_to_ur_map: dict[str, str] | None = None) -> str | None:
    mb = meta[b]
    hi = clean_deva_head(mb["hi"])
    if not hi:
        return None
    stop = mb["stop"]
    if mb["in_tsv"]:
        return f"{hi}:{stop}"
    ur = clean_ur_head(mb["ur"]) or _deva_to_ur_fallback(hi, hi_to_ur_map)
    if not ur:
        return None
    ro = to_roman(hi).replace("|", "").replace(",", "").replace(":", "").replace("\t", " ").strip()
    if not ro:
        return None
    return f"{hi}:{stop}:{ur}:{ro}" + (":en" if mb["origin"] == "en" else "")


def write_twins_tsv(out_path: str, meta: dict[str, dict], edges: dict[str, dict[str, int]], by_hi_tsv: dict[str, dict], limit: int = 6):
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    hi_to_ur_map = {k: clean_ur_head(v["ur"]) for k, v in by_hi_tsv.items() if clean_ur_head(v["ur"])}
    rows = []
    for k in sorted(by_hi_tsv.keys(), key=lambda x: by_hi_tsv[x]["rank"]):
        m = meta[k]
        cand = edges.get(k, {})
        twins_fmt = []
        if cand:
            for b in _pick_balanced_twins(k, cand, meta, limit=limit):
                s = _format_twin(b, meta, hi_to_ur_map)
                if s:
                    twins_fmt.append(s)
        # Emit row if it has twins OR a non-neutral register stop (0,1,3,4)
        if twins_fmt or m["stop"] != 2:
            rows.append(f"{k}\t{m['stop']}\t{m['origin']}\t{','.join(twins_fmt)}")
    with open(out_path, "w", encoding="utf8") as f:
        f.write(LICENSE_HEADER)
        for r in rows:
            f.write(r + "\n")
    return len(rows)


def write_full_export(out_path: str, meta: dict[str, dict], edges: dict[str, dict[str, int]], limit: int = 10):
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    count = 0
    with open(out_path, "w", encoding="utf8") as f:
        f.write(LICENSE_HEADER)
        f.write("# Full Wiktionary-wide export: hi\tur\tro\tstop\torigin\ttwins\n")
        for k in sorted(meta.keys()):
            cand = edges.get(k, {})
            if not cand:
                continue
            m = meta[k]
            hi = clean_deva_head(m["hi"])
            if not hi:
                continue
            ur = clean_ur_head(m["ur"]) or _deva_to_ur_fallback(hi)
            ro = (m["ro"] or to_roman(hi)).replace("\t", " ").replace("|", "").replace(",", "").replace(":", "").strip()
            twins_fmt = []
            for b in _pick_balanced_twins(k, cand, meta, limit=limit):
                mb = meta[b]
                bhi = clean_deva_head(mb["hi"])
                if bhi:
                    twins_fmt.append(f"{bhi}:{mb['stop']}")
            if twins_fmt:
                f.write(f"{hi}\t{ur}\t{ro}\t{m['stop']}\t{m['origin']}\t{','.join(twins_fmt)}\n")
                count += 1
    return count


# ---- Optional IndoWordNet (GNU FDL) aligned synsets parser
_IWN_LINE_RE = re.compile(r"^([0-9]+)\t([^\t]+)\t[^\t]*\t([a-zA-Z]+)")


def parse_indowordnet(iwn_dir: str) -> list[tuple[str, str, list[str], list[str]]]:
    """Parses pyiwn synsets/all.hindi and synsets/all.urdu into aligned (id, pos, hi_lemmas, ur_lemmas)."""
    hi_file = os.path.join(iwn_dir, "synsets", "all.hindi")
    ur_file = os.path.join(iwn_dir, "synsets", "all.urdu")

    def read_lang(path: str) -> dict[str, tuple[str, list[str]]]:
        out = {}
        with open(path, encoding="utf8") as f:
            for line in f:
                line = line.strip()
                if not line or "null" in line.split("\t")[0:2]:
                    continue
                m = _IWN_LINE_RE.match(line)
                if not m:
                    continue
                sid, words_s, pos = m.group(1), m.group(2), m.group(3).lower()
                lemmas = [w.strip().replace("_", " ") for w in words_s.split(",") if w.strip()]
                if lemmas:
                    out[sid] = (pos, lemmas)
        return out

    hi_map = read_lang(hi_file)
    ur_map = read_lang(ur_file)
    aligned = []
    for sid in sorted(set(hi_map) & set(ur_map), key=int):
        pos, hls = hi_map[sid]
        _, uls = ur_map[sid]
        aligned.append((sid, pos, hls, uls))
    return aligned


def write_iwn_export(iwn_dir: str, out_path: str) -> int:
    aligned = parse_indowordnet(iwn_dir)
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    with open(out_path, "w", encoding="utf8") as f:
        f.write(IWN_HEADER)
        for sid, pos, hls, uls in aligned:
            f.write(f"{sid}\t{pos}\t{','.join(hls)}\t{','.join(uls)}\n")
    return len(aligned)


# ---- Stats & Validate
def cmd_stats(twins_path: str):
    stops = collections.Counter()
    origins = collections.Counter()
    total = 0
    with_twins = 0
    edges = 0
    cross = 0
    extra = 0
    samples = {}
    iconic = {"समय", "वक़्त", "किताब", "पुस्तक", "दोस्त", "मित्र", "पानी", "जल", "धन्यवाद", "शुक्रिया", "प्रतीक्षा", "इंतज़ार", "मुश्किल", "कठिन", "स्वास्थ्य", "सेहत"}
    with open(twins_path, encoding="utf8") as f:
        for line in f:
            if not line.strip() or line.startswith("#"):
                continue
            k, st_s, orig, tw_s = line.rstrip("\n").split("\t")
            st = int(st_s)
            total += 1
            stops[st] += 1
            origins[orig] += 1
            if tw_s:
                with_twins += 1
                items = tw_s.split(",")
                edges += len(items)
                for it in items:
                    parts = it.split(":")
                    tst = int(parts[1])
                    if tst != st:
                        cross += 1
                    if len(parts) >= 4:
                        extra += 1
                if k in iconic:
                    samples[k] = f"stop={st} ({orig}) -> {tw_s}"
    print(f"Rows: {total} | With twins: {with_twins} | Total edges: {edges} | Cross-register: {cross} | Extra non-words.tsv twins: {extra}")
    print(f"Stops: {dict(sorted(stops.items()))}")
    print(f"Origins: {dict(sorted(origins.items()))}")
    for k in sorted(samples):
        print(f"  {k}: {samples[k]}")


def cmd_validate(twins_path: str, words_path: str):
    by_hi_tsv, _, _ = load_words_tsv(words_path)
    errors = []
    seen = set()
    graph: dict[str, set[str]] = collections.defaultdict(set)
    with open(twins_path, encoding="utf8") as f:
        first = f.readline()
        if "CC BY-SA 4.0" not in first:
            errors.append("Missing CC BY-SA 4.0 license header")
        for i, raw in enumerate(f, 2):
            line = raw.rstrip("\n")
            if not line or line.startswith("#"):
                continue
            c = line.split("\t")
            if len(c) != 4:
                errors.append(f"L{i}: expected 4 cols, got {len(c)}")
                continue
            k, st_s, orig, tw_s = c
            if k in seen:
                errors.append(f"L{i}: duplicate key {k}")
            seen.add(k)
            if k not in by_hi_tsv:
                errors.append(f"L{i}: key {k} not in words.tsv")
            if st_s not in {"0", "1", "2", "3", "4"}:
                errors.append(f"L{i}: invalid stop {st_s}")
            if orig not in VALID_ORIGINS:
                errors.append(f"L{i}: invalid origin {orig}")
            if tw_s:
                for it in tw_s.split(","):
                    parts = it.split(":")
                    if len(parts) not in (2, 4) and not (len(parts) == 5 and parts[4] == "en"):
                        errors.append(f"L{i}: malformed twin {it}")
                        continue
                    thi, tst = parts[0], parts[1]
                    if tst not in {"0", "1", "2", "3", "4"}:
                        errors.append(f"L{i}: invalid twin stop {it}")
                    if hi_key(thi) == k:
                        errors.append(f"L{i}: self-link {k}")
                    if len(parts) == 2 and hi_key(thi) not in by_hi_tsv:
                        errors.append(f"L{i}: compact twin {thi} missing from words.tsv")
                    if len(parts) >= 4:
                        if not re.search(r"[\u0600-\u06ff]", parts[2]):
                            errors.append(f"L{i}: extra twin {thi} missing Urdu script")
                        if not parts[3].strip():
                            errors.append(f"L{i}: extra twin {thi} missing roman")
                    graph[k].add(hi_key(thi))
    anchors = [("किताब", "पुस्तक"), ("वक़्त", "समय"), ("शुक्रिया", "धन्यवाद"), ("पानी", "जल"), ("दोस्त", "मित्र"), ("सेहत", "स्वास्थ्य")]
    for a, b in anchors:
        ka, kb = hi_key(a), hi_key(b)
        if kb not in graph.get(ka, ()) or ka not in graph.get(kb, ()):
            errors.append(f"Anchor missing bidirectional link: {a} <-> {b}")
    if errors:
        for e in errors[:30]:
            print("ERROR:", e)
        sys.exit(1)
    print(f"OK: {len(seen)} rows validated, 0 errors, {len(anchors)} bidirectional anchors verified")


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    sub = ap.add_subparsers(dest="cmd", required=True)

    pb = sub.add_parser("build")
    pb.add_argument("--words", default=os.path.join(ASSETS, "dictionary/words.tsv"))
    pb.add_argument("--out", default=os.path.join(ASSETS, "dictionary/twins.tsv"))
    pb.add_argument("--hindi", default=None)
    pb.add_argument("--urdu", default=None)
    pb.add_argument("--overrides", default=os.path.join(HERE, "twins_overrides.tsv"))
    pb.add_argument("--limit", type=int, default=6)
    pb.add_argument("--full-export", default=None)
    pb.add_argument("--indowordnet", default=None)
    pb.add_argument("--iwn-export", default=None)

    ps = sub.add_parser("stats")
    ps.add_argument("twins")

    pv = sub.add_parser("validate")
    pv.add_argument("twins")
    pv.add_argument("words")

    args = ap.parse_args()
    if args.cmd == "stats":
        cmd_stats(args.twins)
        return
    if args.cmd == "validate":
        cmd_validate(args.twins, args.words)
        return

    by_hi_tsv, ur_to_hi_tsv, _ = load_words_tsv(args.words)
    clusters, override_stops = load_overrides(args.overrides)
    lex, ur_to_hi_all = parse_wiktionary(args.hindi, args.urdu, ur_to_hi_tsv)
    meta, edges = _build_graph(
        by_hi_tsv, ur_to_hi_tsv, lex, ur_to_hi_all, clusters, override_stops, load_english(args.overrides)
    )
    n = write_twins_tsv(args.out, meta, edges, by_hi_tsv, limit=args.limit)
    print(f"Wrote {n} rows to {args.out} ({os.path.getsize(args.out):,} bytes)")
    if args.full_export:
        nf = write_full_export(args.full_export, meta, edges)
        print(f"Wrote {nf} full Wiktionary-wide twin rows to {args.full_export} ({os.path.getsize(args.full_export):,} bytes)")
    if args.indowordnet and args.iwn_export:
        ni = write_iwn_export(args.indowordnet, args.iwn_export)
        print(f"Wrote {ni} IndoWordNet aligned synsets (GNU FDL) to {args.iwn_export}")


if __name__ == "__main__":
    main()
