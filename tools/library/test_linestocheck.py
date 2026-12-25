import re

import linestocheck as c


def texts(name, kinds, only=None):
    """The Urdu of every line in an asset file that starts with one of [kinds], in the blocks that start with [only]."""
    on, out = only is None, []
    for l in (c.ROOT / 'app/src/main/assets' / name).read_text(encoding='utf8').splitlines():
        if l.startswith('#') and only:
            on = l.startswith(only)
        elif on and l[:1] in kinds:
            cell = [x.strip() for x in l[1:].split('|')]
            out.append(cell[{'=': 4, '<': 2}[l[0]] if only else 0])
    return out


def test_no_talk_or_chai_line_is_missing():
    sheet = c.SHEET.read_text(encoding='utf8')
    talk, chai = texts('real.txt', '=<', '# talk'), texts('make.txt', '>*=~+!-.')
    assert talk and chai
    for ur in set(talk + chai):
        assert sheet.count(f'{ur}\n') + sheet.count(f'| {ur} |') >= (talk + chai).count(ur), ur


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
