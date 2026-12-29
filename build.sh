#!/bin/sh
# Rebuilds everything in dist/ from src/. Needs the Xcode command line tools, a JDK that can
# target Java 8 (set JDK to choose one) and an installed SPSS 26 (set SPSS_APP if elsewhere).
set -e
cd "$(dirname "$0")"
. ./common.sh
if [ -z "$JDK" ]; then
  JDK="$(/usr/libexec/java_home 2>/dev/null || true)"
  [ -n "$JDK" ] || JDK="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
fi
[ -x "$JDK/bin/javac" ] || die "No JDK found; set JDK=/path/to/jdk"
RT="$APP/Contents/JRE/lib/rt.jar"
ORIG="$LIB/libplatdep.orig.dylib"
[ -f "$RT" ] || die "SPSS not found at $APP"
mkdir -p dist
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT

"$JDK/bin/javac" -nowarn -source 8 -target 8 -bootclasspath "$RT" -d "$TMP" src/retina/java/spsshidpi/*.java
printf 'Premain-Class: spsshidpi.Agent\n' > "$TMP.manifest"
"$JDK/bin/jar" cfm dist/spss-hidpi.jar "$TMP.manifest" -C "$TMP" spsshidpi; rm "$TMP.manifest"

clang -arch x86_64 -mmacosx-version-min=10.13 -O2 -Wall -dynamiclib src/retina/native/scale.c \
  -framework CoreGraphics -o dist/libspss-hidpi.dylib
codesign -s - -f dist/libspss-hidpi.dylib

if [ -f "$ORIG" ]; then
  clang -arch x86_64 -mmacosx-version-min=10.14 -O2 -Wall -dynamiclib src/crash-fix/platdep.c \
    -o dist/libplatdep.dylib -install_name @rpath/libplatdep.dylib -framework CoreFoundation \
    -Wl,-needed_framework,Foundation -Wl,-reexport_library,"$ORIG"
  codesign -s - -f dist/libplatdep.dylib
else
  echo "Skipped the crash fix: $ORIG not found."
fi
echo "Built into $(pwd)/dist"
