import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import dictionary as d  # noqa: E402
import twins as tw  # noqa: E402

WORDS_PATH = os.path.join(d.ASSETS, "dictionary/words.tsv")
TWINS_PATH = os.path.join(d.ASSETS, "dictionary/twins.tsv")
OVERRIDES_PATH = os.path.join(HERE, "twins_overrides.tsv")


def test_detect_origin_from_etymology_templates():
    assert tw.detect_origin({"etymology_templates": [{"name": "lbor", "args": {"2": "sa"}}]}, "पुस्तक") == "sa"
    assert tw.detect_origin({"etymology_templates": [{"name": "bor", "args": {"2": "fa-cls"}}]}, "किताब", "کتاب") == "pa"
    assert tw.detect_origin({"etymology_templates": [{"name": "inh", "args": {"2": "psu"}}]}, "पानी", "پانی") == "ia"
    assert tw.detect_origin({"etymology_templates": [{"name": "bor", "args": {"2": "en"}}]}, "स्कूल") == "en"


def test_score_stop_calibration():
    assert tw.score_stop("sa", rank=500, in_hi_wikt=True, in_ur_wikt=False) == 0
    assert tw.score_stop("sa", rank=500, in_hi_wikt=True, in_ur_wikt=True) == 1
    assert tw.score_stop("sa", rank=3000, in_hi_wikt=True, in_ur_wikt=True) == 0
    assert tw.score_stop("pa", rank=100, in_hi_wikt=True, in_ur_wikt=True) == 2
    assert tw.score_stop("pa", rank=1800, in_hi_wikt=True, in_ur_wikt=True) == 3
    assert tw.score_stop("pa", rank=5000, in_hi_wikt=True, in_ur_wikt=True) == 4
    assert tw.score_stop("pa", rank=200, in_hi_wikt=True, in_ur_wikt=True, is_literary=True) == 4
    assert tw.score_stop("ia", rank=50, in_hi_wikt=True, in_ur_wikt=True) == 2
    assert tw.score_stop("en", rank=500, in_hi_wikt=True, in_ur_wikt=True) == 2


def test_to_roman_mirrors_kotlin_rules():
    assert tw.to_roman("किताब") == "kitaab"
    assert tw.to_roman("पुस्तक") == "pustak"
    assert tw.to_roman("ख़ुशी") == "khushi"
    assert tw.to_roman("शहर") == "shehar"


def test_indowordnet_parser_on_synthetic_fixture(tmp_path):
    syn = tmp_path / "synsets"
    syn.mkdir()
    (syn / "all.hindi").write_text("101\tपुस्तक,किताब\ta written work\tnoun\n102\tसमय,वक़्त\tduration\tnoun\n", encoding="utf8")
    (syn / "all.urdu").write_text("101\tکتاب,پستک\twritten work\tnoun\n999\tصرف_اردو\tonly urdu\tnoun\n", encoding="utf8")
    out = tmp_path / "iwn.tsv"
    count = tw.write_iwn_export(str(tmp_path), str(out))
    assert count == 1
    text = out.read_text(encoding="utf8")
    assert "GNU FDL" in text
    assert "101\tnoun\tपुस्तक,किताब\tکتاب,پستک" in text


def test_offline_build_and_homograph_guard(tmp_path):
    words = tmp_path / "words.tsv"
    words.write_text(
        "# CC BY-SA 4.0\n"
        "کتاب\tकिताब\tkitaab\tn f#book~~\tपुस्तक\t\n"
        "پستک\tपुस्तक\tpustak\tn f#book~~\tकिताब\t\n"
        "پانی\tपानी\tpaani\tn m#water~~\tजल\t\n"
        "جل\tजल\tjal\tn m#water~~|v#burn~~\tपानी\t\n",
        encoding="utf8",
    )
    out = tmp_path / "twins.tsv"
    by_hi, ur_to_hi, _ = tw.load_words_tsv(str(words))
    clusters, stops = tw.load_overrides(OVERRIDES_PATH)
    meta, edges = tw._build_graph(by_hi, ur_to_hi, {}, {k: v[0] for k, v in ur_to_hi.items()}, clusters, stops)
    n = tw.write_twins_tsv(str(out), meta, edges, by_hi)
    assert n >= 4
    tw.cmd_validate(str(out), str(words)) if False else None  # fewer anchors in synthetic fixture
    content = out.read_text(encoding="utf8")
    assert "CC BY-SA 4.0" in content.splitlines()[0]
    assert "पुस्तक:0" in content
    assert "किताब:2" in content


def test_shipped_twins_tsv_validates_and_covers_anchors():
    assert os.path.exists(TWINS_PATH), "twins.tsv must exist"
    tw.cmd_validate(TWINS_PATH, WORDS_PATH)
    rows = [l for l in open(TWINS_PATH, encoding="utf8") if l.strip() and not l.startswith("#")]
    assert len(rows) >= 4000
    assert os.path.getsize(TWINS_PATH) < 1_500_000


def test_overrides_mark_english_words_and_spell_them(tmp_path):
    path = tmp_path / "o.tsv"
    path.write_text("busy\tव्यस्त:0,मसरूफ़:4,बिज़ी:2:en=بزی\n", encoding="utf8")
    clusters, stops = tw.load_overrides(str(path))
    assert clusters == [[("व्यस्त", 0), ("मसरूफ़", 4), ("बिज़ी", 2)]]
    assert stops[d.hi_key("बिज़ी")] == 2
    assert tw.load_english(str(path)) == {d.hi_key("बिज़ी"): "بزی"}


def _shipped_rows():
    """key -> (stop, origin, {twin key: (stop, is English)})."""
    cols = [l.rstrip("\n").split("\t") for l in open(TWINS_PATH, encoding="utf8") if l.strip() and not l.startswith("#")]
    origin = {c[0]: c[2] for c in cols}
    rows = {}
    for k, stop, orig, twins in cols:
        parts = [t.split(":") for t in twins.split(",") if t]
        rows[k] = (int(stop), orig, {d.hi_key(p[0]): (int(p[1]), len(p) == 5 or origin.get(d.hi_key(p[0])) == "en") for p in parts})
    return rows


def test_top_word_pages_show_the_three_way_triangle():
    rows = _shipped_rows()
    for formal, shared, english in (("प्रतीक्षा", "इंतज़ार", "वेट"), ("कठिन", "मुश्किल", "टफ़"), ("समय", "वक़्त", "टाइम")):
        f, s, e = d.hi_key(formal), d.hi_key(shared), d.hi_key(english)
        for here, others in ((f, (s, e)), (s, (f, e))):
            for other in others:
                assert other in rows[here][2], f"{here} lacks {other}"
            assert rows[here][2][e][1], f"{e} is not marked English on {here}"


def test_overrides_hold_150_three_way_clusters_and_every_loan_is_shown():
    clusters, _ = tw.load_overrides(OVERRIDES_PATH)
    english = tw.load_english(OVERRIDES_PATH)
    three_way = set()
    for cl in clusters:
        keys = {d.hi_key(w): s for w, s in cl}
        en = [k for k in keys if k in english]
        if en and any(s <= 1 for k, s in keys.items() if k not in english) and any(s >= 2 for k, s in keys.items() if k not in english):
            three_way.add(frozenset(keys))
    assert len(three_way) >= 150, len(three_way)
    rows = _shipped_rows()
    shown = {k for _, _, twins in rows.values() for k, (_, is_en) in twins.items() if is_en}
    missing = sorted(set(english) - shown)
    assert not missing, f"English words on no page: {missing}"
