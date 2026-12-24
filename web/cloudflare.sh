#!/bin/sh
# Builds the web version on Cloudflare's machines, which have Node but no Java. Run from web/; see "Put it online" in README.md.
set -e
T=$(mktemp -d); mkdir "$T/jdk"
get() { curl -sfL --retry 4 --retry-all-errors "$@"; }
# Two places to get Java, because one of them turned build machines away for a day in December 2026.
get -o "$T/jdk.tgz" https://aka.ms/download-jdk/microsoft-jdk-21-linux-x64.tar.gz || get -o "$T/jdk.tgz" https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse
tar xzf "$T/jdk.tgz" -C "$T/jdk" --strip-components=1
get -o "$T/gradle.zip" https://services.gradle.org/distributions/gradle-8.14.3-bin.zip
python3 -m zipfile -e "$T/gradle.zip" "$T"
(cd .. && JAVA_HOME="$T/jdk" sh "$T/gradle-8.14.3/bin/gradle" --no-daemon --configure-on-demand :core:compileProductionExecutableKotlinJs)
npm ci
node packs.mjs ../dist
node build.mjs ../dist
