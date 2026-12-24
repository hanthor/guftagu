#!/bin/bash
# Builds the iPhone app on a Mac and sends it to TestFlight. See docs/iphone-release.md.
#   tools/testflight.sh             does nothing until the Apple details below are set
#   tools/testflight.sh --dry-run   only says the version and which details are missing, on any computer
set -euo pipefail

root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
fail() { echo "$1" >&2; exit 1; }

dry=false
case "$#:${1:-}" in
  0:) ;;
  1:--dry-run) dry=true ;;
  *) fail "Usage: testflight.sh [--dry-run]" ;;
esac

# The same place, read in the same way, as the Android release.
version=$(sed -n 's/.*versionName = "\([0-9.]*\)".*/\1/p' "$root/app/build.gradle.kts")
build=$(sed -n 's/.*versionCode = \([0-9]*\).*/\1/p' "$root/app/build.gradle.kts")
[ -n "$version" ] || fail "No versionName found in app/build.gradle.kts."
[ -n "$build" ] || fail "No versionCode found in app/build.gradle.kts."

missing='' given=0
for name in APPLE_TEAM_ID APP_STORE_KEY_ID APP_STORE_ISSUER_ID APP_STORE_KEY; do
  if [ -n "${!name:-}" ]; then given=$((given + 1)); else missing="$missing $name"; fi
done

if $dry; then
  echo "Version $version, build $build"
  echo "Missing:${missing:- nothing}"
  exit 0
fi
if [ "$given" = 0 ]; then echo "TestFlight is not set up, so nothing was sent."; exit 0; fi
[ -z "$missing" ] || fail "Nothing was sent. Missing:$missing"

# Only this user can open what mktemp makes.
work=$(mktemp -d "${TMPDIR:-/tmp}/testflight.XXXXXX")
trap 'rm -rf "$work"' EXIT
base64 --decode <<< "$APP_STORE_KEY" > "$work/key.p8" 2> /dev/null || fail "Nothing was sent. APP_STORE_KEY is not base64."
# The build doesn't need to see it.
unset APP_STORE_KEY

cat > "$work/ExportOptions.plist" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
	<key>method</key>
	<string>app-store-connect</string>
	<key>destination</key>
	<string>upload</string>
	<key>signingStyle</key>
	<string>automatic</string>
	<key>teamID</key>
	<string>$APPLE_TEAM_ID</string>
	<key>manageAppVersionAndBuildNumber</key>
	<false/>
</dict>
</plist>
EOF

signing=(
  -allowProvisioningUpdates
  -authenticationKeyPath "$work/key.p8"
  -authenticationKeyID "$APP_STORE_KEY_ID"
  -authenticationKeyIssuerID "$APP_STORE_ISSUER_ID"
)
echo "Building version $version, build $build"
xcodebuild archive -quiet -project "$root/iosApp/iosApp.xcodeproj" -scheme iosApp -configuration Release \
  -destination 'generic/platform=iOS' -archivePath "$work/Guftagu.xcarchive" "${signing[@]}" \
  MARKETING_VERSION="$version" CURRENT_PROJECT_VERSION="$build" DEVELOPMENT_TEAM="$APPLE_TEAM_ID"
echo "Sending it to TestFlight"
xcodebuild -exportArchive -quiet -archivePath "$work/Guftagu.xcarchive" -exportPath "$work/export" \
  -exportOptionsPlist "$work/ExportOptions.plist" "${signing[@]}"
echo "Sent version $version, build $build. Apple checks it now, and says so only by email if it refuses it."
