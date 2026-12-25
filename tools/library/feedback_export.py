#!/usr/bin/env python3
"""Summarize exported D1 feedback rows from `wrangler d1 execute --json` or a plain JSON list."""

from __future__ import annotations

import argparse
from collections import Counter, defaultdict
import json
from pathlib import Path
import sys


def load_rows(path: Path | None) -> list[dict]:
    """Load feedback rows from a Wrangler D1 JSON export or a flat JSON array."""
    raw = sys.stdin.read() if path is None or str(path) == "-" else path.read_text(encoding="utf-8")
    data = json.loads(raw)
    if isinstance(data, list):
        # Wrangler `--json` wraps query output as [{"results": [...], "success": true, ...}]
        if data and isinstance(data[0], dict) and "results" in data[0]:
            rows: list[dict] = []
            for chunk in data:
                if isinstance(chunk, dict) and isinstance(chunk.get("results"), list):
                    rows.extend(r for r in chunk["results"] if isinstance(r, dict))
            return rows
        return [r for r in data if isinstance(r, dict)]
    if isinstance(data, dict) and isinstance(data.get("results"), list):
        return [r for r in data["results"] if isinstance(r, dict)]
    raise ValueError("Expected a JSON list of rows or Wrangler D1 --json output.")


def parse_tags(value: object) -> list[str]:
    if isinstance(value, list):
        return [str(t) for t in value if str(t).strip()]
    if isinstance(value, str):
        text = value.strip()
        if not text:
            return []
        if text.startswith("["):
            try:
                parsed = json.loads(text)
                if isinstance(parsed, list):
                    return [str(t) for t in parsed if str(t).strip()]
            except json.JSONDecodeError:
                pass
        return [t.strip() for t in text.split(",") if t.strip()]
    return []


def filter_rows(
    rows: list[dict],
    *,
    kind: str | None = None,
    tag: str | None = None,
    only_notes: bool = False,
    since_day: int | None = None,
) -> list[dict]:
    out = []
    for row in rows:
        row_kind = str(row.get("kind") or "")
        row_tags = parse_tags(row.get("tags"))
        row_note = str(row.get("note") or "").strip()
        row_day = row.get("day")
        if kind and row_kind != kind:
            continue
        if tag and tag not in row_tags:
            continue
        if only_notes and not row_note:
            continue
        if since_day is not None and (not isinstance(row_day, int) or row_day < since_day):
            continue
        out.append({**row, "tags": row_tags, "note": row_note})
    return out


def summarize(rows: list[dict]) -> dict:
    by_kind = Counter(r.get("kind") or "unknown" for r in rows)
    by_tag = Counter(t for r in rows for t in r["tags"])
    by_phase = Counter(str(r["phase"]) for r in rows if r.get("phase") is not None)
    by_spectrum = Counter(str(r["spectrum"]) for r in rows if r.get("spectrum") is not None)
    by_surface = Counter(str(r["surface"]) for r in rows if r.get("surface"))
    by_target = Counter(f"{r.get('kind')}:{r.get('target')}" for r in rows)
    notes: dict[str, list[dict]] = defaultdict(list)
    for r in rows:
        if r["note"]:
            notes[f"{r.get('kind')}:{r.get('target')}"].append(r)
    return {
        "total": len(rows),
        "by_kind": by_kind.most_common(),
        "by_tag": by_tag.most_common(),
        "by_phase": sorted(by_phase.items()),
        "by_spectrum": sorted(by_spectrum.items()),
        "by_surface": by_surface.most_common(),
        "top_targets": by_target.most_common(20),
        "notes": dict(sorted(notes.items())),
    }


def _fmt_counts(items: list[tuple[str, int]], markdown: bool) -> list[str]:
    if not items:
        return ["- (none)"] if markdown else ["  (none)"]
    if markdown:
        return [f"- `{k}`: {v}" for k, v in items]
    return [f"  {k}: {v}" for k, v in items]


def render(summary: dict, *, markdown: bool = False) -> str:
    lines: list[str] = []
    if markdown:
        lines.append(f"# Feedback Summary ({summary['total']} items)")
        for title, key in [
            ("By kind", "by_kind"),
            ("By tag", "by_tag"),
            ("By phase", "by_phase"),
            ("By spectrum", "by_spectrum"),
            ("By surface", "by_surface"),
            ("Top targets", "top_targets"),
        ]:
            lines.append("")
            lines.append(f"## {title}")
            lines.extend(_fmt_counts(summary[key], True))
        lines.append("")
        lines.append("## Free-form notes")
        if not summary["notes"]:
            lines.append("- (none)")
        else:
            for target, items in summary["notes"].items():
                lines.append("")
                lines.append(f"### `{target}` ({len(items)})")
                for r in items:
                    meta = []
                    if r["tags"]:
                        meta.append(", ".join(r["tags"]))
                    if r.get("phase") is not None:
                        meta.append(f"phase={r['phase']}")
                    if r.get("spectrum") is not None:
                        meta.append(f"spectrum={r['spectrum']}")
                    if r.get("surface"):
                        meta.append(str(r["surface"]))
                    if r.get("day") is not None:
                        meta.append(f"day={r['day']}")
                    prefix = f"[{'; '.join(meta)}] " if meta else ""
                    lines.append(f"- {prefix}{r['note']}")
    else:
        lines.append(f"Feedback Summary: {summary['total']} items")
        for title, key in [
            ("By kind", "by_kind"),
            ("By tag", "by_tag"),
            ("By phase", "by_phase"),
            ("By spectrum", "by_spectrum"),
            ("By surface", "by_surface"),
            ("Top targets", "top_targets"),
        ]:
            lines.append(f"\n{title}:")
            lines.extend(_fmt_counts(summary[key], False))
        lines.append("\nFree-form notes:")
        if not summary["notes"]:
            lines.append("  (none)")
        else:
            for target, items in summary["notes"].items():
                lines.append(f"  {target} ({len(items)}):")
                for r in items:
                    tags = f" [{','.join(r['tags'])}]" if r["tags"] else ""
                    day = f" (day {r['day']})" if r.get("day") is not None else ""
                    lines.append(f"    -{tags}{day} {r['note']}")
    return "\n".join(lines) + "\n"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Summarize Guftagu D1 feedback exports.")
    parser.add_argument("input", nargs="?", type=Path, help="JSON file (or - / omit for stdin)")
    parser.add_argument("--kind", help="Filter by feedback kind (e.g. clip, book, word)")
    parser.add_argument("--tag", help="Filter by feedback tag (e.g. wrong_word, audio)")
    parser.add_argument("--only-notes", action="store_true", help="Include only entries with free-form notes")
    parser.add_argument("--since-day", type=int, help="Include only entries with day >= N (days since 1970)")
    parser.add_argument("--markdown", action="store_true", help="Render output as Markdown")
    args = parser.parse_args(argv)

    rows = load_rows(args.input)
    filtered = filter_rows(
        rows,
        kind=args.kind,
        tag=args.tag,
        only_notes=args.only_notes,
        since_day=args.since_day,
    )
    sys.stdout.write(render(summarize(filtered), markdown=args.markdown))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
