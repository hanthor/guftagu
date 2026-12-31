import re
import shutil

import linestocheck as c

CORE = 'core/src/commonTest/kotlin/app/guftagu/'


def texts(name, kinds, only=None):
    """The Urdu of every line in an asset file that starts with one of [kinds], in the blocks that start with [only]."""
    on, out = only is None, []
    for l in (c.ASSETS / name).read_text(encoding='utf8').splitlines():
        if l.startswith('#') and only:
            on = l.startswith(only)
        elif on and l[:1] in kinds:
            cell = [x.strip() for x in l[1:].split('|')]
            out.append(cell[{'=': 4, '<': 2}[l[0]] if only else 0])
    return out


def test_no_talk_or_chai_line_is_missing():
    sheet = c.SHEET.read_text(encoding='utf8')
    talk, chai = texts('real.txt', '=<', '# talk') + texts('real.txt', '=<', '# act'), texts('make.txt', '>*=~+!-.')
    assert talk and chai
    for ur in set(talk + chai):
        assert sheet.count(f'{ur}\n') + sheet.count(f'| {ur} |') >= (talk + chai).count(ur), ur


def test_an_act_says_who_is_speaking_to_whom():
    assert '- Who: A student, to the head teacher\n' in c.sheet()


def test_the_committed_sheet_is_up_to_date():
    assert c.SHEET.read_text(encoding='utf8') == c.sheet(), 'run: python3 tools/library/linestocheck.py'


def section(start):
    return c.sheet().split(f'\n## {start}\n')[1].split('\n## ')[0]


def test_both_genders_of_the_lesson_are_to_be_heard():
    how = section('How to hear each line')
    for said in ('"About myself I say"', '"karta hoon"', '"karti hoon"', '`{one/other}`'):
        assert said in how, said
    assert 'address a man' not in c.sheet()


def test_removing_a_line_says_which_tests_it_fails():
    how = section('For whoever corrects or removes a line')
    kt = (c.ROOT / 'core/src/commonTest/kotlin/app/guftagu/RealTest.kt').read_text(encoding='utf8')
    least = int(re.search(r'lines\.size >= (\d+)', kt)[1])
    assert f'at least {least} phrases' in how
    for id, _, found in c.talk():
        assert (f'`{id}`' in how) == (len(found) <= least or id == 'no'), id
    for path in ('core/src/commonTest/kotlin/app/guftagu/RealTest.kt', 'core/src/commonTest/kotlin/app/guftagu/MakeTest.kt',
                 'app/src/test/java/app/guftagu/RealTest.kt', 'app/src/test/java/app/guftagu/MakeTest.kt'):
        assert (c.ROOT / path).exists() and path in how, path


def copy(tmp_path, monkeypatch):
    """The files the sheet is made from, in a folder of their own, for a test to change."""
    for path in ('app/src/main/assets/languages/ur/real.txt', 'app/src/main/assets/languages/ur/make.txt', 'library/catalog.json', 'library/titles.txt', CORE + 'RealTest.kt', CORE + 'MakeTest.kt'):
        (tmp_path / path).parent.mkdir(parents=True, exist_ok=True)
        shutil.copy(c.ROOT / path, tmp_path / path)
    monkeypatch.setattr(c, 'ROOT', tmp_path)
    monkeypatch.setattr(c, 'ASSETS', tmp_path / 'app/src/main/assets/languages/ur')

    def want(test, pattern, *numbers):
        """Changes the numbers that [pattern]'s groups find in a core test."""
        text = (tmp_path / CORE / test).read_text(encoding='utf8')
        found = re.search(pattern, text)
        for i in range(len(numbers), 0, -1):
            text = text[:found.start(i)] + str(numbers[i - 1]) + text[found.end(i):]
        (tmp_path / CORE / test).write_text(text, encoding='utf8')
    return want


def test_the_sheet_follows_the_numbers_the_tests_want(tmp_path, monkeypatch):
    want = copy(tmp_path, monkeypatch)
    sizes = {id: len(found) for id, _, found in c.talk()}
    least = min(sizes.values()) - 1
    want('RealTest.kt', r'lines\.size >= (\d+)', least)
    want('MakeTest.kt', r'assertEquals\((\d+), m\.steps\.size\); assertEquals\((\d+), m\.slips\.size\)', 17, 15)
    how = section('For whoever corrects or removes a line')
    assert f'at least {least} phrases' in how
    assert 'expect 17 steps and 15 slips' in how
    # Every set has more than the test wants, so none is named as unable to lose a phrase.
    assert 'No set is down to that now' in how
    for id in sizes:
        assert (f'`{id}`' in how) == (id == 'no'), id
    want('RealTest.kt', r'lines\.size >= (\d+)', max(sizes.values()))
    how = section('For whoever corrects or removes a line')
    for id in sizes:
        assert f'`{id}`' in how, id


def test_the_recordings_check_can_be_run_as_written():
    how = section('For whoever corrects or removes a line')
    for said in ('pack zips', 'absolute path', '"*LearnerTest.twoMonths"', '"*RealLinesTest"', '`installed`', '--rerun', 'Devanagari'):
        assert said in how, said


def test_the_lines_on_who_is_speaking_to_whom_are_to_be_heard():
    sheet = c.sheet()
    assert '(set `you`)' in sheet
    for id in c.FORMS:
        assert f'(set `{id}`)' in sheet, id
        lines = texts('real.txt', '=', f'# form | {id}')
        assert len(lines) >= 9, id
        for ur in lines:
            assert f"- Urdu: {ur.replace('[', '').replace(']', '')}\n" in sheet, ur
