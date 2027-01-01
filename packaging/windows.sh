#!/bin/bash
# Makes the Windows app and its Setup on Linux.
# First: ./gradlew -Pdesktop -Pwindows :desktop:classpath, and sound.sh windows-x64. Needs makensis, mingw-w64 and python3 with lief.
# Usage: windows.sh <jpackageapplauncherw.exe out of jdk.jpackage.jmod> <windows jre> <ffmpeg.exe> <out folder>
set -euo pipefail
top="$(cd "$(dirname "$0")/.." && pwd)"; mkdir -p "$4"; out="$(realpath "$4")"; name="Imperial Entertainment"; icon="$top/desktop/icons/1-wave.ico"
version="$(sed -n 's/^app\.version=//p' "$top/gradle.properties")"; work="$(mktemp -d)"
python3 "$top/packaging/prune.py" "$top/desktop/build/classpath.txt" "$work/input" windows-x64
mkdir "$work/input/parts"; cp "$3" "$work/input/parts/ffmpeg.exe"; cp "$top/licences/LICENCES.txt" "$work/input/parts/"
python3 "$top/packaging/winapp.py" "$1" "$2" "$work/input" "$icon" "$name" "$version" "$out"; rm -rf "$work"; du -sh "$out/$name"
makensis -V2 -DVERSION="$version" -DAPP="$out/$name" -DOUT="$out/Imperial-Entertainment-Setup.exe" -DICON="$icon" -DLICENCE="$top/LICENSE" "$top/packaging/windows.nsi"
