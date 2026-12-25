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
