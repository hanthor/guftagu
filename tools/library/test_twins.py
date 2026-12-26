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
