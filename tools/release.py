"""Decides whether the Android app needs a release, and writes its version and notes. Used by .github/workflows/app.yml; see Releases in the README.

    gh api repos/hanthor/guftagu/releases --paginate --jq '.[].tag_name' | python3 tools/release.py plan [--next]
    python3 tools/release.py raise 1.38

`plan` prints version=, release= and raise= for GitHub Actions. A version in app/build.gradle.kts with no release yet is to be published as it is.
With --next, if that one is out and the app has changed since, the next version is to be made.
`raise` puts that version in app/build.gradle.kts, and a section in CHANGELOG.md with the title of every change to the app since the last release.
"""
import pathlib, re, subprocess, sys

GRADLE = 'app/build.gradle.kts'
# What ends up in the APK. Tests, the web version and the iPhone app don't.
APP = ['app', 'core', 'ui', 'library/catalog.json', 'library/titles.txt', 'build.gradle.kts', 'settings.gradle.kts', 'gradle.properties',
       ':(exclude,glob)*/src/*[tT]est/**', ':(exclude,glob)*/src/ios*/**', ':(exclude,glob)*/src/js*/**']


def git(*args):
    return subprocess.run(['git', *args], check=True, capture_output=True, text=True).stdout


def parts(version):
    return tuple(int(n) for n in version.split('.'))


def name(gradle):
    return re.search(r'versionName = "([0-9.]+)"', gradle)[1]


def code(gradle):
    return int(re.search(r'versionCode = (\d+)', gradle)[1])


def newest(tags):
    """The newest app release; the recording packs have releases too."""
    return max((t for t in tags if re.fullmatch(r'v\d+(\.\d+)+', t)), key=lambda t: parts(t[1:]), default=None)


def following(version):
    *first, last = parts(version)
    return '.'.join(map(str, [*first, last + 1]))


def plan(tags, make_next):
    gradle = pathlib.Path(GRADLE).read_text()
    version, last = name(gradle), newest(tags)
    if f'v{version}' not in tags:
        # Android and Obtainium can only install an update whose versionCode is higher.
        if last and code(gradle) <= (old := code(git('show', f'{last}:{GRADLE}'))):
            sys.exit(f'::error::versionCode is {code(gradle)}, but {last} already has {old}. Raise it.')
        return version, True, False
    if make_next and git('diff', '--name-only', last, 'HEAD', '--', *APP):
        return following(last[1:]), True, True
    return version, False, False


def notes(since):
    """A line for each change to the app, oldest first, without the marks only we use."""
    lines = []
    for title in git('log', '--reverse', '--no-merges', '--format=%s', f'{since}..HEAD', '--', *APP).splitlines():
        if re.match(r'Release \d|(ci|docs|test|chore)\b.*?:|\w+\((ios|web|ci|docs)\)!?:', title):
            continue
        title = re.sub(r'^(feat|fix|perf|refactor)(\([^)]*\))?!?: ', '', title)
        title = re.sub(r' \([A-Z]\d*-?[\d.]+\)', '', title)
        lines.append(f'- {title[:1].upper()}{title[1:]}')
    return '\n'.join(lines) or '- Small fixes.'


def raise_to(version):
    last = newest(git('tag', '--list', 'v*').split())
    path = pathlib.Path(GRADLE)
    gradle = path.read_text()
    number = max(code(gradle), code(git('show', f'{last}:{GRADLE}'))) + 1
    text = notes(last)
    gradle = re.sub(r'versionCode = \d+', f'versionCode = {number}', gradle)
    path.write_text(re.sub(r'versionName = "[0-9.]+"', f'versionName = "{version}"', gradle))
    log = pathlib.Path('CHANGELOG.md')
    log.write_text(log.read_text().replace('# Changes\n', f'# Changes\n\n## {version}\n\n{text}\n', 1))


if __name__ == '__main__':
    match sys.argv[1:]:
        case ['plan', *rest] if rest in ([], ['--next']):
            version, release, bump = plan(sys.stdin.read().split(), bool(rest))
            print(f'version={version}\nrelease={str(release).lower()}\nraise={str(bump).lower()}')
        case ['raise', version] if re.fullmatch(r'\d+(\.\d+)+', version):
            raise_to(version)
        case _:
            sys.exit(__doc__)
