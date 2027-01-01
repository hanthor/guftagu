import spec

GOOD = """### P1-01 · One
- Must: it works.
- Status: built
- Owner: code
- Have: README.md
- Source: Phase 1 guide

### P1-02 · Two
- Must: it works.
- Status: missing
- Owner: code
- Needs: P1-01
- Source: Phase 1 guide

### P1-03 · Three
- Must: it works.
- Status: missing
- Owner: content
- Needs: P1-02
- Source: Phase 1 guide
"""


def read(text):
    return spec.parse(text, 'phase-1.md')


def faults(old='', new='', archetypes=None):
    assert old in GOOD
    entries, wrong = read(GOOD.replace(old, new, 1))
    return wrong + spec.problems(entries, archetypes or {'tale': 'partial', 'song': 'built'})


def test_the_specification_holds():
    assert spec.check() == []


def test_the_status_page_can_be_written():
    page = spec.status_page(spec.load()[0])
    assert page.startswith('# Where the specification stands') and '| **All** |' in page


def test_every_phase_has_entries():
    assert all(sum(row[2:]) for row in spec.tally(spec.load()[0]))


def test_a_good_entry_has_no_faults():
    assert faults() == []


def test_claims_are_checked():
    assert 'does not exist' in faults('README.md', 'NOWHERE.md')[0]
    assert 'is not in README.md' in faults('README.md', 'README.md#no such words here')[0]
    assert 'needs P9-99' in faults('Needs: P1-01', 'Needs: P9-99')[0]
    assert 'needs P1-02, which is missing' in faults('Have: README.md', 'Have: README.md\n- Needs: P1-02')[0]
    assert 'is built, but art is' in faults('Have: README.md', 'Have: README.md\n- Check: art >= 99999')[0]
    assert 'cannot measure' in faults('Have: README.md', 'Have: README.md\n- Check: magic >= 1')[0]
    assert 'the audit calls song built' in faults('Needs: P1-01', 'Needs: P1-01\n- Audit: song')[0]
    assert 'needs a Gap' in faults('Status: built', 'Status: partial')[0]
    assert 'not a field' in faults('- Owner: code', '- Owner: code\n- Colour: red')[0]


def test_nothing_waits_for_itself():
    assert any('waits for itself' in f for f in faults('Needs: P1-01', 'Needs: P1-03'))


def test_what_most_waits_for_comes_first():
    entries, _ = read(GOOD)
    assert [e.id for e in spec.ready(entries)] == ['P1-02'], 'P1-03 waits for something that is missing'
    assert spec.waiting(entries, entries[0]) == {'P1-02', 'P1-03'}


def test_links_go_to_the_heading():
    assert read(GOOD)[0][0].link == 'phase-1.md#p1-01--one'


def test_every_activity_is_on_the_way_through_its_level():
    entries, _ = read(GOOD.replace('Status: missing', 'Status: partial'))
    road = lambda *steps, aside='': '\n'.join(f'RoadItem("{s}", "A title")' for s in steps) + aside
    assert spec.path_problems(entries, road('P1-01', 'P1-02', 'P1-03')) == []
    assert spec.path_problems(entries, road('P1-01', 'P1-02', aside='"P1-03" to "why"')) == []
    assert ["P1-02: learners don't see it" in f for f in spec.path_problems(entries, road('P1-01', 'P1-03'))] == [True]
    assert ['P1-02: stands after P1-03' in f for f in spec.path_problems(entries, road('P1-01', 'P1-03', 'P1-02'))] == [True]
    assert 'not in the specification' in spec.path_problems(entries, road('P1-01', 'P1-02', 'P1-03', 'P1-09'))[0]
    assert 'both ALL and ASIDE' in spec.path_problems(entries, road('P1-01', 'P1-02', 'P1-03', aside='"P1-03" to "why"'))[0]
