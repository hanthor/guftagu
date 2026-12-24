import base64, os, pathlib, plistlib, re, subprocess

import pytest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SCRIPT = ROOT / 'tools/testflight.sh'
GRADLE = (ROOT / 'app/build.gradle.kts').read_text()
NAME = re.search(r'versionName = "(.+?)"', GRADLE)[1]
CODE = re.search(r'versionCode = (\d+)', GRADLE)[1]
KEY = 'a made-up key'
APPLE = {
    'APPLE_TEAM_ID': 'TEAM567890', 'APP_STORE_KEY_ID': 'KEYID67890', 'APP_STORE_ISSUER_ID': '11111111-2222-3333-4444-555555555555',
    'APP_STORE_KEY': base64.b64encode(KEY.encode()).decode(),
}

# Stands in for Xcode: keeps what it was given, a line for each argument, and sends nothing.
XCODEBUILD = '''#!/bin/bash
n=$(ls "$CALLS" | grep -c args)
printf '%s\\n' "$@" > "$CALLS/args$n"
env > "$CALLS/env$n"
while [ $# -gt 0 ]; do
  case $1 in
    -authenticationKeyPath) cp "$2" "$CALLS/key$n";;
    -exportOptionsPlist) cp "$2" "$CALLS/options";;
  esac
  shift
done
exit "${XCODE_EXIT:-0}"
'''


@pytest.fixture
def run(tmp_path):
    for d in ('bin', 'calls', 'tmp', 'elsewhere'):
        (tmp_path / d).mkdir()
    fake = tmp_path / 'bin/xcodebuild'
    fake.write_text(XCODEBUILD)
    fake.chmod(0o755)

    def go(*args, script=SCRIPT, **given):
        env = {k: v for k, v in os.environ.items() if k not in APPLE}
        env |= {'PATH': f'{tmp_path}/bin:{env["PATH"]}', 'CALLS': str(tmp_path / 'calls'), 'TMPDIR': str(tmp_path / 'tmp')} | given
        done = subprocess.run(['bash', str(script), *args], cwd=tmp_path / 'elsewhere', env=env, capture_output=True, text=True)
        done.said = done.stdout + done.stderr
        done.calls = [p.read_text().splitlines() for p in sorted((tmp_path / 'calls').glob('args*'))]
        assert not any(v in done.said for v in given.values() if v in APPLE.values())
        assert not list((tmp_path / 'tmp').iterdir()), 'the key was left behind'
        return done
    return go


def test_dry_run_tells_the_version_and_what_is_missing(run):
    done = run('--dry-run', APPLE_TEAM_ID=APPLE['APPLE_TEAM_ID'])
    assert done.returncode == 0 and not done.calls
    assert f'version {NAME}, build {CODE}\n' in done.stdout.lower()
    assert [k for k in APPLE if k in done.said] == [k for k in APPLE if k != 'APPLE_TEAM_ID']


def test_without_apple_details_nothing_is_sent(run):
    # GitHub gives a secret that isn't there as an empty value.
    for given in ({}, dict.fromkeys(APPLE, '')):
        done = run(**given)
        assert done.returncode == 0 and not done.calls
        assert 'nothing was sent' in done.stdout and len(done.said.splitlines()) == 1


@pytest.mark.parametrize('missing', APPLE)
def test_a_missing_detail_is_named(run, missing):
    done = run(**{k: v for k, v in APPLE.items() if k != missing})
    assert done.returncode == 1 and not done.calls
    assert re.findall(r'\bAPP\w+_\w+', done.said) == [missing]


def test_a_version_is_archived_and_uploaded(run, tmp_path):
    done = run(**APPLE)
    assert done.returncode == 0, done.said
    archive, export = done.calls
    after = lambda call, flag: call[call.index(flag) + 1]
    assert 'archive' in archive and after(archive, '-scheme') == 'iosApp' and after(archive, '-configuration') == 'Release'
    assert after(archive, '-destination') == 'generic/platform=iOS' and pathlib.Path(after(archive, '-project')).is_dir()
    assert {f'MARKETING_VERSION={NAME}', f'CURRENT_PROJECT_VERSION={CODE}', 'DEVELOPMENT_TEAM=' + APPLE['APPLE_TEAM_ID']} <= set(archive)
    assert '-exportArchive' in export and after(export, '-archivePath') == after(archive, '-archivePath')
    for n, call in enumerate(done.calls):
        assert '-allowProvisioningUpdates' in call
        assert after(call, '-authenticationKeyID') == APPLE['APP_STORE_KEY_ID'] and after(call, '-authenticationKeyIssuerID') == APPLE['APP_STORE_ISSUER_ID']
        assert (tmp_path / f'calls/key{n}').read_text() == KEY
        assert 'APP_STORE_KEY=' not in (tmp_path / f'calls/env{n}').read_text()
    assert plistlib.loads((tmp_path / 'calls/options').read_bytes()) == {
        'method': 'app-store-connect', 'destination': 'upload', 'signingStyle': 'automatic', 'teamID': APPLE['APPLE_TEAM_ID'], 'manageAppVersionAndBuildNumber': False}


def test_a_failed_archive_is_not_uploaded(run):
    done = run(**APPLE, XCODE_EXIT='65')
    assert done.returncode == 65 and len(done.calls) == 1


def test_a_key_that_is_not_base64_is_refused(run):
    done = run(**{**APPLE, 'APP_STORE_KEY': '-----BEGIN'})
    assert done.returncode == 1 and not done.calls and 'APP_STORE_KEY' in done.said and '-----BEGIN' not in done.said


@pytest.mark.parametrize('gone', ('versionName', 'versionCode'))
def test_a_version_that_cannot_be_read_stops_it(run, tmp_path, gone):
    (tmp_path / 'copy/tools').mkdir(parents=True)
    (tmp_path / 'copy/app').mkdir()
    copy = tmp_path / 'copy/tools/testflight.sh'
    copy.write_text(SCRIPT.read_text())
    (tmp_path / 'copy/app/build.gradle.kts').write_text(GRADLE.replace(gone, 'other'))
    done = run('--dry-run', script=copy)
    assert done.returncode == 1 and gone in done.said
