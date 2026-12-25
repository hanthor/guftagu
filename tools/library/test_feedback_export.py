import json
from pathlib import Path

from feedback_export import filter_rows, load_rows, render, summarize


SAMPLE_ROWS = [
    {
        "id": 1,
        "kind": "clip",
        "target": "dar",
        "tags": json.dumps(["audio", "too_hard"]),
        "note": "Hard to hear at 0:12",
        "phase": 2,
        "spectrum": 1,
        "app": "hi",
        "surface": "android",
        "day": 20810,
    },
    {
        "id": 2,
        "kind": "word",
        "target": "paani",
        "tags": json.dumps(["wrong_word"]),
        "note": "",
        "phase": 1,
        "spectrum": 0,
        "app": "en",
        "surface": "web",
        "day": 20812,
    },
    {
        "id": 3,
        "kind": "clip",
        "target": "dar",
        "tags": "idea",
        "note": "Add slower playback note",
        "phase": 2,
        "spectrum": 2,
        "app": "ur",
        "surface": "web",
        "day": 20815,
    },
]


def test_load_wrangler_and_plain_json(tmp_path: Path):
    plain = tmp_path / "plain.json"
    plain.write_text(json.dumps(SAMPLE_ROWS), encoding="utf-8")
    assert len(load_rows(plain)) == 3

    wrangler = tmp_path / "wrangler.json"
    wrangler.write_text(json.dumps([{"results": SAMPLE_ROWS, "success": True}]), encoding="utf-8")
    assert len(load_rows(wrangler)) == 3


def test_filters_and_summary(tmp_path: Path):
    path = tmp_path / "wrangler.json"
    path.write_text(json.dumps([{"results": SAMPLE_ROWS, "success": True}]), encoding="utf-8")
    rows = load_rows(path)

    only_clips = filter_rows(rows, kind="clip")
    assert len(only_clips) == 2

    only_audio = filter_rows(rows, tag="audio")
    assert [r["id"] for r in only_audio] == [1]

    with_notes = filter_rows(rows, only_notes=True, since_day=20811)
    assert [r["id"] for r in with_notes] == [3]

    summary = summarize(filter_rows(rows))
    assert summary["total"] == 3
    assert summary["top_targets"][0] == ("clip:dar", 2)
    assert ("web", 2) in summary["by_surface"]

    md = render(summary, markdown=True)
    assert "# Feedback Summary (3 items)" in md
    assert "### `clip:dar` (2)" in md
    assert "Hard to hear at 0:12" in md
    assert "Add slower playback note" in md

    txt = render(summary, markdown=False)
    assert "Feedback Summary: 3 items" in txt
    assert "clip:dar (2):" in txt
