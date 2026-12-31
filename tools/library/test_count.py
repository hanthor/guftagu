import count


def test_every_video_and_download_is_counted_once():
    tables = {t[0]: t[2] for t in count.count()}
    kinds = {r[0]: r[-1] for r in tables['What there is at each level']}
    assert kinds['Videos'] == len(count.videos())
    assert sum(r[-1] for r in tables['Recordings to download, by topic']) == kinds['Recordings to download']
    assert sum(r[-1] for r in tables['Hindi and Urdu']) == kinds['Videos'] + kinds['Recordings to download']


def test_every_kind_the_audit_counts_is_shown():
    shown = {k for _, keys in count.KINDS for k in keys}
    counted = {k for level in count.ramp_audit.audit()['by_phase'].values() for k in level}
    assert counted <= shown
