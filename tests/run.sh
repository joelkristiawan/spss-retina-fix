#!/bin/sh
# Tests dist/ against the installed SPSS without changing it. Needs a JDK and clang (see build.sh).
set -e
cd "$(dirname "$0")/.."
. ./common.sh
ROOT="$(pwd)"
[ -n "$JDK" ] || JDK="$(/usr/libexec/java_home 2>/dev/null || echo "/Applications/Android Studio.app/Contents/jbr/Contents/Home")"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT

echo "== Retina patch, run inside SPSS's own Java"
"$JDK/bin/javac" -nowarn -source 8 -target 8 -cp dist/spss-hidpi.jar \
  -bootclasspath "$APP/Contents/JRE/lib/rt.jar" -d "$TMP" tests/SelfTest.java
"$APP/Contents/JRE/bin/java" -Xverify:all "-javaagent:$ROOT/dist/spss-hidpi.jar" \
  -cp "$TMP:$ROOT/dist/spss-hidpi.jar:$BIN/*" SelfTest

[ -f "$LIB/libplatdep.orig.dylib" ] || { echo "== crash fix: no add-on in this install, skipped"; exit 0; }
echo "== Crash fix: 100 startups asking for the locale while libraries load"
cp dist/libplatdep.dylib "$TMP/"; ln -s "$LIB/libplatdep.orig.dylib" "$TMP/"
cat > "$TMP/t.c" <<'C'
#include <CoreFoundation/CoreFoundation.h>
int main(void) { return CFLocaleCopyCurrent() ? 0 : 2; }
C
clang -arch x86_64 "$TMP/t.c" "$TMP/libplatdep.dylib" -framework CoreFoundation \
  -Wl,-rpath,"$TMP" -Wl,-rpath,"$LIB" -o "$TMP/t"
crashed=0; i=0
while [ $i -lt 100 ]; do
  DYLD_LIBRARY_PATH="$TMP:$LIB" "$TMP/t" >/dev/null 2>&1 || crashed=$((crashed + 1)); i=$((i + 1))
done 2>/dev/null
echo "$crashed of 100 crashed"
[ $crashed -eq 0 ]
