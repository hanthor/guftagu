# `just` lists these. Gradle needs a JDK and the Android SDK; set GRADLE if yours isn't on the path.
gradle := env("GRADLE", "gradle")
goals_test := "--tests app.guftagu.GoalsTest --rerun"

_default:
    @just --list

# Count the content at each level, by kind, by Hindi or Urdu, and by topic
count:
    @python3 tools/library/count.py

# Show how the content stands against its goals
goals:
    @cat docs/goals.md

# Rewrite docs/goals.md after changing content
goals-write:
    GOALS_WRITE=1 {{gradle}} :core:jvmTest {{goals_test}}

# Measure the downloaded packs again (after changing packs or level rules), then rewrite the goals
goals-packs folder:
    GOALS_PACKS="$(realpath '{{folder}}')" GOALS_WRITE=1 {{gradle}} :core:jvmTest {{goals_test}}

# The full activity audit: framework activities, gaps and lints
audit:
    python3 tools/library/ramp_audit.py --full

# Look at every drawing after changing drawings.txt or art.txt: writes build/drawings.html
draw:
    DRAWINGS_PAGE="$(pwd)/build/drawings.html" {{gradle}} :core:jvmTest --tests app.guftagu.DrawingsSheet --rerun

# The tests CI runs on the app and the tools
test:
    {{gradle}} :core:jvmTest :ui:jvmTest testDebugUnitTest
    python3 -m pytest -q agent tools/library

# How far each phase of the specification has come
spec:
    @python3 tools/library/spec.py

# What to build next: just next, or just next code, content or people
next owner="code":
    @python3 tools/library/spec.py --next --owner {{owner}}

# Rewrite docs/spec/status.md after changing the specification or the content
spec-write:
    @python3 tools/library/spec.py --write && python3 tools/library/spec.py --check
