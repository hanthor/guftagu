import activity_votes as av


def t(keep=0, improve=0, drop=0, advice=None, **why):
    return {"keep": keep, "improve": improve, "drop": drop, "advice": advice, "why": why}


def test_what_most_want_changed_comes_first_and_only_real_activities_count():
    found = av.rows({"activities": {
        "P1-10:yesno": t(9, 1, advice="keep"), "P2-09:routines": t(1, 1, 5, "drop", dull=4, too_long=6), "P3-09:lists": t(2, 4, advice="improve"), "P4-13:week": t(0, 0, 1),
        "P1-99:x": t(drop=9, advice="drop"), "P1-10:@someone <b>": t(drop=9), "P5-10:reads": t()}})
    assert [r["id"] for r in found] == ["P2-09:routines", "P3-09:lists", "P4-13:week", "P1-10:yesno"]
    text = av.body(found, 5)
    assert "| Routines (`P2-09:routines`) | drop | 1 | 1 | 5 | Takes too long (6), Not interesting (4) |" in text
    assert "too few votes" in text and "@someone" not in text


def test_the_reasons_and_activities_are_read_from_the_app():
    assert len(av.reasons()) == 8 and av.reasons()["dull"] == "Not interesting"
    assert len(av.entries()) > 60 and len(av.entries()["P1-24"]) == 3


def publish(monkeypatch, issues):
    import json
    did = []
    monkeypatch.setattr(av.subprocess, "check_output", lambda *a, **k: json.dumps(issues))
    monkeypatch.setattr(av.subprocess, "check_call", lambda cmd: did.append(cmd[2]))
    av.publish(av.MARK + "\nnew")
    return did


def test_one_issue_is_kept_and_a_stranger_s_is_left_alone(monkeypatch):
    def issue(state="OPEN", body="old", bot=True):
        return {"number": 7, "title": av.TITLE, "body": av.MARK + "\n" + body, "state": state, "author": {"is_bot": bot}}
    assert publish(monkeypatch, []) == ["create"]
    assert publish(monkeypatch, [issue()]) == ["edit"]
    assert publish(monkeypatch, [issue(body="new")]) == []
    assert publish(monkeypatch, [issue("CLOSED", "new")]) == []
    assert publish(monkeypatch, [issue("CLOSED")]) == ["create"]
    assert publish(monkeypatch, [issue(bot=False)]) == ["create"]
