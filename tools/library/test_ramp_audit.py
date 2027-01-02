import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ramp_audit


def test_every_voice_is_placed_and_smoothed():
    data = ramp_audit.audit()
    voices = {c['id']: c for c in data['voices']}
    assert len(voices) == 14
    assert all(c['phase'] in range(2, 7) for c in voices.values()), 'no native clip in Phase 1'
    assert voices['mol']['phase'] == 5
    assert voices['mol']['load'] > voices['order']['load']
    assert voices['pahaad']['load'] < voices['shumal']['load']
    assert voices['pahaad']['phase'] in (2, 3)


def test_all_phases_have_content():
    data = ramp_audit.audit()
    for p in range(1, 7):
        assert sum(data['by_phase'][str(p)].values()) > 0, f'Phase {p} is empty'
    for r in range(0, 5):
        assert sum(data['by_register'][str(r)].values()) > 0, f'Register {r} is empty'


def test_units_have_valid_entry_phases():
    data = ramp_audit.audit()
    assert len(data['units']) == 13
    by_id = {u['id']: u['entry_phase'] for u in data['units']}
    assert by_id['welcome'] >= 3
    assert by_id['food'] == 2
    assert by_id['calls'] == 5


def test_subphase_and_mode_matrices():
    data = ramp_audit.audit()
    assert data['subphases'] == ['1A', '1B', '2A', '2B', '2C', '3A', '3B', '3C', '4', '5', '6']
    assert data['modes'] == [
        'solo_input', 'solo_active', 'nurturer_1phone', 'nurturer_2phone', 'ai_rehearsal', 'world_bridge'
    ]
    assert set(data['by_subphase_mode'].keys()) == set(data['subphases'])
    for sp, row in data['by_subphase_mode'].items():
        assert set(row.keys()) == set(data['modes']), f'Missing mode columns in {sp}'
    assert data['by_subphase']['1A'].get('voices', 0) == 0, 'No native clips in 1A'
    assert data['by_subphase']['1A']['watch'] == 147
    assert data['by_subphase']['2B']['watch'] == 148
    assert data['by_subphase']['3B']['watch'] == 142
    assert data['by_subphase']['1A']['books'] == 5
    assert data['by_subphase']['1B']['phonemes'] == 6
    assert data['by_subphase']['1A']['structured_input'] == 5
    assert data['by_subphase']['1B']['structured_input'] == 20
    assert data['by_subphase']['2A']['structured_input'] == 2
    assert data['by_subphase']['2A']['strips'] == 57
    assert data['by_subphase']['2A']['strips_solo'] == 57
    assert data['summary']['rounds_count'] == 61
    assert data['summary']['video_guides_count'] == 0


def test_all_28_archetypes_accounted_for():
    data = ramp_audit.audit()
    archs = data['archetypes']
    assert len(archs) == 28
    ids = [a['id'] for a in archs]
    assert len(set(ids)) == 28, 'Duplicate archetype IDs'
    valid_statuses = {'built', 'partial', 'spec', 'missing'}
    by_id = {a['id']: a for a in archs}
    for a in archs:
        assert a['status'] in valid_statuses
        assert a['subphase'] in data['subphases']
    assert by_id['native_massaging_and_words_5']['item_count'] > 0
    assert by_id['input_output_flooding_3a']['item_count'] > 0
    assert by_id['dirty_dozen']['item_count'] == 114
    assert by_id['tpr_listen_do']['status'] == 'built'
    assert by_id['tpr_listen_do']['item_count'] == 38
    assert by_id['pragmatic_strips']['item_count'] == 114
    assert by_id['power_tools_rescue']['status'] == 'built'
    assert by_id['procedural_routines']['status'] == 'built'
    assert by_id['phonemic_acuity']['status'] == 'built'
    assert by_id['phonemic_acuity']['item_count'] == 6
    assert by_id['photos_pronouns_si']['status'] == 'built'
    assert by_id['photos_pronouns_si']['item_count'] == 27
    assert by_id['barrier_info_gap']['status'] == 'built'
    assert by_id['bridge_stories_3a']['status'] == 'built'
    assert by_id['bridge_stories_3a']['item_count'] == 20
    assert by_id['silent_cartoon_3a']['status'] == 'built'
    assert by_id['silent_cartoon_3a']['item_count'] == 7
    assert by_id['personal_sketches_2c']['status'] == 'built'
    assert by_id['personal_sketches_2c']['item_count'] == 12
    for aid in ('scripts_and_reminiscing_3a', 'walk_of_life_tours_4', 'observation_and_holes_4', 'phase6_sprints_media_lifestyle'):
        assert by_id[aid]['status'] == 'built', f'{aid} should be built'
        assert by_id[aid]['item_count'] > 0, f'{aid} should have item_count > 0'
    assert sum(1 for a in archs if a['status'] == 'spec') == 0
    assert sum(1 for a in archs if a['status'] == 'missing') == 0


def test_automated_lints_catch_real_gaps_with_zero_hard_errors():
    data = ramp_audit.audit()
    lints = data['lints']
    errors = [l for l in lints if l['severity'] == 'error']
    assert errors == [], f'Unexpected error lints: {errors}'

    codes_items = {(l['code'], l['item']) for l in lints}
    assert ('L02_REGISTER_ZERO_HOLE', 'watch') not in codes_items
    assert ('L12_PHASE_CURVE_CLIFF', 'make.txt') not in codes_items
    assert ('L12_PHASE_CURVE_CLIFF', 'dialogues.txt') not in codes_items
    assert not any(l['code'] == 'L06_EMPTY_ASSET_FILE' for l in lints), 'Unexpected empty asset warning'
    assert not any(l['code'] == 'L10_AGENT_PHASE_DRIFT' for l in lints), 'Unexpected agent phase drift warning'
    for uid in ('home', 'friends', 'language', 'farewell'):
        assert ('L09_UNIT_CONTENT_HOLES', f'unit:{uid}') in codes_items
    r0 = data['by_register']['0']
    r4 = data['by_register']['4']
    for kind in ('phrases', 'dialogues', 'stories', 'shows', 'real'):
        assert r0.get(kind, 0) > 0 and r4.get(kind, 0) > 0, f'Parity missing for {kind}: R0={r0.get(kind)}, R4={r4.get(kind)}'
        assert abs(r0.get(kind, 0) - r4.get(kind, 0)) <= 4, f'Parity imbalance for {kind}: R0={r0.get(kind)}, R4={r4.get(kind)}'


def test_fit_candidate_places_items_and_warns():
    # 1. Simple short single-speaker Urdu clip -> Phase 2 (2C)
    c1 = ramp_audit.fit_candidate('clip', text='یہ چائے بہت اچھی ہے', seconds=12, roles=0)
    assert c1['phase'] == 2 and c1['subphase'] == '2C'
    assert c1['archetype'] == 'graded_bridge_stories'

    # 2. Two-speaker call -> Phase 5 (5)
    c2 = ramp_audit.fit_candidate('clip', text='یہ چائے بہت اچھی ہے', seconds=120, roles=2)
    assert c2['phase'] == 5 and c2['subphase'] == '5'
    assert c2['archetype'] == 'native_massaging_and_words_5'

    # 3. Illustrated short book -> Phase 1 (1A)
    c3 = ramp_audit.fit_candidate('book', text='یہ ایک بلی ہے', visual=True)
    assert c3['phase'] == 1 and c3['subphase'] == '1A'
    assert c3['listen_only'] == 'full'

    # 4. Story with rare/literary words & shared_plot=False -> warns on shared plot & diglossia
    rare_words = ' '.join(['استثناء', 'مناظرات', 'تلمیحات', 'استدلال', 'تخصیص', 'مبادرت'] * 5)
    c4 = ramp_audit.fit_candidate('story', text=rare_words, shared_plot=False)
    assert c4['phase'] in (3, 4)
    assert any('Shared Story' in w or 'plot preview' in w or 'Diglossia' in w for w in c4['warnings'])

    # 5. Everyday 4-panel strip -> Phase 2 (2A), pragmatic_strips, adapted
    c5 = ramp_audit.fit_candidate('strip', title='Bus stop', visual=True)
    assert c5['phase'] == 2 and c5['subphase'] == '2A'
    assert c5['archetype'] == 'pragmatic_strips'
    assert c5['listen_only'] == 'adapted'

    # 6. Devanagari-only input -> graceful fallback note without crashing
    c6 = ramp_audit.fit_candidate('story', text='एक लड़का बाज़ार गया और उसने आम ख़रीदे।')
    assert c6['metrics']['script'] == 'deva'
    assert any('Devanagari-only' in w for w in c6['warnings'])


def test_cli_modes_run_cleanly():
    import json
    import subprocess

    script = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'ramp_audit.py')
    checks = [
        (['--full'], 'Sub-Phase × Mode Coverage Matrix:'),
        (['--gaps'], 'Phase 1 Concrete Domain Coverage:'),
        (['--lint', '--strict'], 'Automated Anti-Pattern Lints'),
        (['--markdown'], '| Sub-Phase |'),
        (['--catalog'], 'Catalog:'),
        (['--fit', '--kind', 'clip', '--seconds', '15', '--text', 'یہ چائے بہت اچھی ہے'], 'Archetype:'),
    ]
    for args, marker in checks:
        proc = subprocess.run([sys.executable, script] + args, capture_output=True, text=True)
        assert proc.returncode == 0, f'{args} failed: {proc.stderr}'
        assert marker in proc.stdout, f'Marker {marker!r} missing from {args}'

    proc_json = subprocess.run([sys.executable, script, '--json'], capture_output=True, text=True)
    assert proc_json.returncode == 0
    parsed = json.loads(proc_json.stdout)
    for key in ('by_phase', 'by_register', 'voices', 'units', 'catalog', 'archetypes', 'lints', 'metadata'):
        assert key in parsed


def test_metadata_manifest_single_source_of_truth():
    data = ramp_audit.audit()
    md = data['metadata']
    assert md['entries'] == 611
    assert md['stories_total'] == 59
    assert md['stories_with_preview'] == 59
    assert 'Pakistan' in md['by_variety']
    assert 'Lucknow' in md['by_variety']

    lints = data['lints']
    assert not any(l['code'] == 'L15_METADATA_COVERAGE' for l in lints), [l for l in lints if l['code'] == 'L15_METADATA_COVERAGE']
    assert not any(l['code'] == 'L08_PHASE3_SHARED_STORY_GAP' and l['item'] == 'host_stories_3b' for l in lints)

    _, entries, errors = ramp_audit.parse_metadata()
    assert errors == []
    assert entries['talk:karachi_chai']['phase'] == 2
    assert entries['talk:karachi_chai']['register'] == range(2, 5)
    assert entries['talk:lahore_riksha']['phase'] == 3
    assert entries['talk:lahore_riksha']['register'] == range(2, 5)
    assert entries['talk:upi_shop']['phase'] == 2
    assert entries['talk:upi_shop']['register'] == range(0, 5)



def test_show_tables_mirror_the_metadata():
    _, entries, _ = ramp_audit.parse_metadata()
    shows = {k.split(':', 1)[1]: v for k, v in entries.items() if k.startswith('show:')}
    assert shows
    for sid, meta in shows.items():
        assert (sid, ramp_audit.show_phase(sid)) == (sid, meta['phase'])
        # The older shows' registers are only in the metadata.
        if sid not in ('neelesh', 'teacher', 'lyricist', 'shabana'):
            assert (sid, ramp_audit.show_register(sid)) == (sid, meta['register'])
