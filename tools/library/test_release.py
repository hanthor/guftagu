import pathlib, subprocess, sys

import pytest

SCRIPT = pathlib.Path(__file__).resolve().parents[2] / 'tools/release.py'


@pytest.fixture
def repo(tmp_path):
    """A small repository whose version 1.9 is out."""
    def git(*args):
        subprocess.run(['git', '-c', 'user.name=t', '-c', 'user.email=t@example.com', *args], cwd=tmp_path, check=True, capture_output=True)

    class Repo:
        def write(self, path, text):
            (tmp_path / path).parent.mkdir(parents=True, exist_ok=True)
            (tmp_path / path).write_text(text)

        def version(self, name, code):
            self.write('app/build.gradle.kts', f'        versionCode = {code}\n        versionName = "{name}"\n')

        def commit(self, title, path=None):
            if path:
                self.write(path, title)
            git('add', '-A')
            git('commit', '-qm', title)

        def read(self, path):
            return (tmp_path / path).read_text()

        def run(self, *args, tags='library v1.9 v1.8'):
            return subprocess.run([sys.executable, SCRIPT, *args], cwd=tmp_path, input=tags, capture_output=True, text=True)

        def plan(self, *args, **more):
            out = self.run('plan', *args, **more)
            assert out.returncode == 0, out.stderr
            return dict(line.split('=') for line in out.stdout.split())

    r = Repo()
    git('init', '-q')
    r.version('1.9', 20)
    r.write('CHANGELOG.md', '# Changes\n\n## 1.9\n\n- Before\n')
    r.commit('Release 1.9')
    git('tag', 'v1.9')
    return r


def test_nothing_new(repo):
    assert repo.plan('--next')['release'] == 'false'


@pytest.mark.parametrize('path', ['docs/a.md', 'web/a.mjs', 'core/src/commonTest/a.kt', 'app/src/test/a.kt', 'core/src/iosMain/a.kt'])
def test_what_is_not_in_the_app_makes_no_release(repo, path):
    repo.commit('Change', path)
    assert repo.plan('--next')['release'] == 'false'


@pytest.mark.parametrize('path', ['core/src/commonMain/a.kt', 'app/src/main/assets/a.txt', 'library/catalog.json'])
def test_a_change_to_the_app_waits_for_the_daily_run(repo, path):
    repo.commit('Change', path)
    assert repo.plan()['release'] == 'false'
    assert repo.plan('--next') == {'version': '1.10', 'release': 'true', 'raise': 'true'}


def test_a_version_raised_by_hand_is_published_as_it_is(repo):
    repo.version('2.0', 21)
    repo.commit('Release 2.0')
    for args in ([], ['--next']):
        assert repo.plan(*args) == {'version': '2.0', 'release': 'true', 'raise': 'false'}


def test_a_forgotten_version_code_stops_it(repo):
    repo.version('2.0', 20)
    out = repo.run('plan')
    assert out.returncode and 'versionCode is 20' in out.stderr


def test_raise(repo):
    repo.commit('Busy pictures (P1-20) (#312)', 'core/src/commonMain/a.kt')
    repo.commit('fix(library): keep held recordings (#300)', 'app/src/main/b.kt')
    repo.commit('feat(ios): reminders (#307)', 'core/src/commonMain/c.kt')
    repo.commit('Web only (#5)', 'web/a.mjs')
    assert repo.run('raise', '1.10').returncode == 0
    assert repo.read('app/build.gradle.kts') == '        versionCode = 21\n        versionName = "1.10"\n'
    assert repo.read('CHANGELOG.md') == (
        '# Changes\n\n## 1.10\n\n- Busy pictures (#312)\n- Keep held recordings (#300)\n\n## 1.9\n\n- Before\n')
    repo.commit('Guftagu 1.10')
    assert repo.plan(tags='v1.10 v1.9')['release'] == 'false'
