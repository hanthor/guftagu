"""Acceptance tests from the spec, run through a real client connection. python -m pytest agent"""
import asyncio, json, os, re, sys, tempfile
os.environ['GUFTAGU_AGENT_DB'] = os.path.join(tempfile.mkdtemp(), 'agent.db')
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import corpus, server
from mcp import Client
corpus.load(server.DB, server.PACKS)
MCP = server.build()

def run(f):
    async def go():
        async with Client(MCP) as c:
            async def call(name, **a):
                r = await c.call_tool(name, a); return r.structured_content, bool(r.is_error)
            return await f(c, call)
    return asyncio.run(go())
def rows(q, *a):
    with server.Open() as db: return [dict(r) for r in db.execute(q, a)]

def test_no_spoilers_and_the_gate():
    async def f(c, call):
        for i in range(12):
            d, bad = await call('start_listening_turn', learner_handle='anon-1', include_inline_audio_base64=i == 0)
            assert not bad and 'Do not reveal transcript or English translation yet.' in d['agent_guidance']['avoid'] and d['agent_guidance']['next_tool']
            if i == 0: assert len(d.pop('audio_base64')) > 1000
            said = json.dumps(d, ensure_ascii=False)
            for s in rows('SELECT * FROM clip_segments WHERE clip_id=?', d['clip_id']):
                for k in ('devanagari', 'nastaliq', 'english_idiomatic', 'spoken_roman'): assert not s[k] or len(s[k].split()) < 5 or s[k] not in said
            t = d['turn_id']
            r, bad = await call('reveal_transcript', turn_id=t, include_english=True); assert bad and r['error']['code'] == 'GIST_REQUIRED' and 'segments' not in r
            try: await c.read_resource(f"hindiurdu://dialogues/{d['clip_id']}/transcript"); assert False
            except AssertionError: raise
            except Exception: pass
            r, bad = await call('confirm_listen', turn_id=t); assert r['listen_count'] == 1
            r, bad = await call('reveal_transcript', turn_id=t, scripts=['nastaliq']); assert not bad and r['agent_guidance']['stage'] == 'script_notice' and set(r['segments'][0]) == {'seq', 'start_ms', 'end_ms', 'speaker', 'nastaliq'}
            r, _ = await call('reveal_transcript', turn_id=t, include_english=True); assert r['agent_guidance']['stage'] == 'meaning_unlocked' and (r['text_checked'] == bool(r['segments'][0]['english_idiomatic']))
            await c.read_resource(f"hindiurdu://dialogues/{d['clip_id']}/transcript")
        t = (await call('start_listening_turn', learner_handle='anon-1'))[0]['turn_id']; assert not (await call('reveal_transcript', turn_id=t, force=True))[1]
        assert len(rows("SELECT DISTINCT clip_id FROM turn_states WHERE learner_handle='anon-1'")) == 13, 'never the same clip twice while there are others'
    run(f)

def test_one_recast():
    async def f(c, call):
        d, _ = await call('evaluate_task_response', learner_handle='anon-2', task_id='mehmaan', user_utterance='tum andar aao, yeh tumhari ghar ka hai')
        assert d['agent_guidance']['max_explicit_corrections'] == 0 and d['agent_guidance']['max_corrections_afterwards'] == 3 and d['register_fit'] == 'too_informal' and isinstance(d['single_recast']['natural_phrase'], str) and d['deferred_grammar_notes'] == []
        for t in rows('SELECT * FROM tasks'):
            for turn in json.loads(t['turns_json']):
                for r in turn['replies']:
                    for k in ('roman', 'devanagari', 'nastaliq'):
                        d, _ = await call('evaluate_task_response', learner_handle='anon-2', task_id=t['task_id'], user_utterance=r[k])
                        assert (d['communicative_goal_met'] is True) == (r['kind'] != 'off'), (t['task_id'], r[k])
        d, _ = await call('evaluate_task_response', learner_handle='anon-2', task_id='mehmaan', user_utterance='kela neela samundar'); assert d['communicative_goal_met'] is None and d['single_recast'] is None
    run(f)

def test_frustration_eases_things():
    async def f(c, call):
        first, _ = await call('start_listening_turn', learner_handle='anon-3'); assert first['scaffolding_level'] == 'medium'
        words = [w for r in rows("SELECT lemmas_json FROM clip_segments WHERE clip_id='dar'") for w in json.loads(r['lemmas_json'])]
        for sig in ('frustrated', 'frustrated'): d, _ = await call('log_learner_interaction', learner_handle='anon-3', known_lemmas=words, struggled_lemmas=['अंधविश्वास'], affective_signal=sig)
        assert d['scaffolding_level'] == 'high'
        d, _ = await call('start_listening_turn', learner_handle='anon-3'); assert d['scaffolding_level'] == 'high' and d['clip_id'] == 'dar', 'familiar words first'
        p = json.loads((await c.read_resource('hindiurdu://learners/anon-3/profile')).contents[0].text); assert p['words_known'] and p['reinforce']
        other = json.loads((await c.read_resource('hindiurdu://learners/anon-3/profile')).contents[0].text); assert other == p
    run(f)

def test_scripts_are_complete():
    for s in rows('SELECT * FROM clip_segments'): assert s['spoken_roman'].strip() and s['devanagari'].strip() and s['nastaliq'].strip() and re.search('[a-z]', s['spoken_roman']) and not re.search('[\u0900-\u0963]', s['spoken_roman']), s
    for c in rows('SELECT clip_id, MIN(seq) a, MAX(seq) z, COUNT(*) n FROM clip_segments GROUP BY 1'): assert c['a'] == 0 and c['z'] == c['n'] - 1
    assert all(c['licence'] and c['credit'] for c in rows('SELECT * FROM clips'))

def test_every_call_can_be_played_through():
    async def f(c, call):
        for clip in rows('SELECT * FROM clips WHERE speakers=2')[::4]:
            for part in (0, 1):
                d, bad = await call('step_into_call', learner_handle='anon-4', clip_id=clip['clip_id'], take_part=part); assert not bad; at = -1; n = 0; heard = set()
                while not d['finished']:
                    assert d['play']['start_ms'] < d['play']['end_ms'] <= clip['duration_ms'] + 50 and d['play']['start_ms'] > at - 5000; at = d['play']['start_ms']
                    heard |= {s['seq'] for s in d['agent_only_heard']}
                    d, bad = await call('next_call_line', turn_id=d['turn_id'], learner_said='जी'); assert not bad; n += 1; assert n < 200
                    assert d['real_reply'] and not heard & {s['seq'] for s in d['real_reply']}, 'the real reply is never given early'
        d, _ = await call('step_into_call', learner_handle='anon-4'); assert d['play']
    run(f)

def test_listing_prompts_and_phrases():
    async def f(c, call):
        tools = {t.name: t for t in (await c.list_tools()).tools}; assert {'start_listening_turn', 'confirm_listen', 'reveal_transcript', 'get_pragmatic_breakdown', 'evaluate_task_response', 'log_learner_interaction', 'step_into_call', 'next_call_line'} <= set(tools)
        assert tools['start_listening_turn'].meta['ui']['resourceUri'] == server.PLAYER
        assert (await c.read_resource(server.PLAYER)).contents[0].mime_type == 'text/html;profile=mcp-app'
        d, _ = await call('get_pragmatic_breakdown', phrase='daal mein kuchh kaala hai', target_register='street_hindustani'); assert d['found'] and len(d['register_variants']) == 2
        d, _ = await call('get_pragmatic_breakdown', phrase='xyzzy', target_register='formal_urdu'); assert not d['found']
        for n, a in (('sla_listen_and_notice', {'topic': 'cooking'}), ('sla_task_roleplay', {'task_id': 'bazaar'}), ('sla_real_call', {}), ('sla_script_bridge', {'clip_id': 'dar'}), ('sla_shadowing_drill', {'clip_id': 'dar', 'segment_seq': '0'})): assert (await c.get_prompt(n, a)).messages
        listed = {p.name: p for p in (await c.list_prompts()).prompts}
        for x in json.load(open(os.path.join(os.path.dirname(server.__file__), 'activities.json'), encoding='utf8')):
            assert not listed[x['name']].arguments[0].required
            said = [(await c.get_prompt(x['name'], a)).messages[0].content.text for a in ({}, {x['takes']: 'chai {0}'})]
            assert said[0].startswith(x['open_without']) and 'chai {0}' in said[1] and '{' + x['takes'] not in said[1] and all(t.endswith(x['text']) for t in said)
        assert (await c.call_tool('start_listening_turn', {'learner_handle': 'a@b.com'})).is_error, 'an email is not a handle'
    run(f)

def test_the_script_a_person_wrote_is_the_one_trusted():
    assert 'trust the Nastaliq' in server.machine({'from_hindi': 0}) and 'roman and Devanagari were made by machine' in server.machine({'from_hindi': 0})
    assert 'trust the Devanagari' in server.machine({'from_hindi': 1}) and 'roman and Urdu script were made by machine' in server.machine({'from_hindi': 1})

def test_an_older_database_still_opens(tmp_path):
    path = str(tmp_path / 'old.db'); db = corpus.connect(path); db.execute('ALTER TABLE clips DROP COLUMN from_hindi'); db.commit(); db.close()
    corpus.load(path, server.PACKS); db = corpus.connect(path)
    assert db.execute('SELECT COUNT(*) FROM clips').fetchone()[0] > 10
