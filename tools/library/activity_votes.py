#!/usr/bin/env python3
"""Keeps one GitHub issue with what people would improve or drop, from the public totals of the votes on activities.

The totals hold counts and fixed reasons only, so nothing a stranger wrote reaches the issue, and no secret is needed to read them.
An id counts only if it is an activity in core's Road.kt. The issue is a list for the owner to decide from: it is labelled
`hive-lite/hold`, and nothing starts by itself because of it. Without --apply it prints the list.
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path
import re
import subprocess
import urllib.request

TOP = Path(__file__).resolve().parents[2]
CORE = TOP / "core/src/commonMain/kotlin/app/guftagu"
URL = "https://guftagu-votes.trogdor30001.workers.dev/activities"
TITLE = "Activities to improve or drop, by vote"
MARK = "<!-- guftagu-activity-votes -->"
LABELS = ["feedback-trend", "hive-lite/hold"]
RANK = {"drop": 0, "improve": 1, None: 2, "keep": 3}


def reasons() -> dict[str, str]:
    """The fixed reasons, by the names the service knows them by."""
    text = (CORE / "Ratings.kt").read_text(encoding="utf-8")
    return dict(re.findall(r'[A-Z]+\("(\w+)", "([^"]+)"\)', text[text.index("enum class Flaw"):text.index("data class Rating")]))


def entries() -> dict[str, list[str]]:
    """The titles of the activities under each entry of the specification. Pages are constants in the code, so an id's own title needs its entry to have one only."""
    text = (CORE / "Road.kt").read_text(encoding="utf-8")
    out: dict[str, list[str]] = {}
    for entry, title in re.findall(r'(?:RoadItem|sets)\("(P\d-\d\d)", (?:"([^"]+)"|[\w.]+)', text):
        out.setdefault(entry, []).append(title)
    return out


def rows(totals: dict) -> list[dict]:
    """Every activity somebody voted on, with what most people want changed first."""
    titles, why, out = entries(), reasons(), []
    for id_, t in (totals.get("activities") or {}).items():
        entry, _, page = str(id_).partition(":")
        if entry not in titles or not re.fullmatch(r"[\w:-]{1,81}", page):
            continue
        keep, improve, drop = (max(0, int(t.get(k) or 0)) for k in ("keep", "improve", "drop"))
        if keep + improve + drop == 0:
            continue
        said = sorted(((why[w], int(n)) for w, n in (t.get("why") or {}).items() if w in why), key=lambda x: (-x[1], x[0]))
        advice = t.get("advice") if t.get("advice") in RANK else None
        out.append({"id": id_, "title": titles[entry][0] if len(titles[entry]) == 1 else "", "keep": keep, "improve": improve, "drop": drop, "advice": advice, "why": said})
    return sorted(out, key=lambda r: (RANK[r["advice"]], -(2 * r["drop"] + r["improve"]) / (r["keep"] + r["improve"] + r["drop"]), r["id"]))


def body(found: list[dict], enough: int) -> str:
    lines = [MARK, f"What learners and guides say of each activity, updated once a day. A suggestion needs {enough} people who first took part before that day, and more than half of them. "
             "It is a suggestion only: decide here which to improve or drop.", "", "The same list with pictures: https://guftagu.org/rated", "",
             "| Activity | Suggested | Keep | Improve | Drop | Reasons |", "|---|---|---:|---:|---:|---|"]
    for r in found:
        name = f"{r['title']} (`{r['id']}`)" if r["title"] else f"`{r['id']}`"
        lines.append(f"| {name} | {r['advice'] or 'too few votes'} | {r['keep']} | {r['improve']} | {r['drop']} | {', '.join(f'{w} ({n})' for w, n in r['why'])} |")
    return "\n".join(lines) + "\n"


def publish(text: str) -> str:
    """Writes the open issue again if it changed, or opens one. A closed one stays closed, and the next change opens a new one only if it says something else."""
    found = json.loads(subprocess.check_output(["gh", "issue", "list", "--state", "all", "--limit", "20", "--search", f'in:title "{TITLE}"', "--json", "number,title,body,state,author"], text=True))
    ours = sorted((i for i in found if i["title"] == TITLE and MARK in (i["body"] or "") and i["author"].get("is_bot")), key=lambda i: -i["number"])
    if any(i["body"].replace("\r\n", "\n").strip() == text.strip() for i in ours[:1]):
        return "nothing new"
    if ours and ours[0]["state"] == "OPEN":
        subprocess.check_call(["gh", "issue", "edit", str(ours[0]["number"]), "--body", text])
        return f"updated #{ours[0]['number']}"
    subprocess.check_call(["gh", "issue", "create", "--title", TITLE, "--body", text, *[a for label in LABELS for a in ("--label", label)]])
    return "opened"


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("file", nargs="?", type=Path, help="totals saved from the service, instead of asking it")
    p.add_argument("--apply", action="store_true", help="write the GitHub issue")
    a = p.parse_args()
    if a.file:
        totals = json.loads(a.file.read_text(encoding="utf-8"))
    else:
        with urllib.request.urlopen(urllib.request.Request(URL, headers={"user-agent": "guftagu-activity-votes"}), timeout=30) as r:
            totals = json.load(r)
    found = rows(totals)
    if not found:
        print("Nobody has voted yet.")
        return
    text = body(found, int(totals.get("enough") or 5))
    print(publish(text) if a.apply else text)


if __name__ == "__main__":
    main()
