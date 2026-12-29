# Shared by install.sh and uninstall.sh.
APP="${SPSS_APP:-/Applications/IBM/SPSS/Statistics/26/SPSSStatistics.app}"
PLIST="$APP/Contents/Info.plist"
BIN="$APP/Contents/bin"
LIB="$APP/Contents/lib"
SHIM="$LIB/libplatdep.dylib"
OPT='-javaagent:$APPDIR/Contents/bin/spss-hidpi.jar'

die() { echo "$*" >&2; exit 1; }
sum() { md5 -q "$1"; }

parse_target() {
  case "${1:-all}" in
    all)       DO_RETINA=1; DO_CRASH=1 ;;
    retina)    DO_RETINA=1; DO_CRASH=0 ;;
    crash-fix) DO_RETINA=0; DO_CRASH=1 ;;
    *) die "usage: $0 [all|retina|crash-fix]" ;;
  esac
}

check_app() {
  [ -f "$PLIST" ] || die "SPSS not found at $APP (set SPSS_APP to its path)"
  if pgrep -f "$APP/Contents/(MacOS/stats|bin/spssengine)" >/dev/null; then die "Quit SPSS first, then run this again."; fi
  if [ "$DO_RETINA" = 1 ]; then [ -w "$PLIST" ] && [ -w "$BIN" ] || die "Needs administrator rights: run with sudo."; fi
  if [ "$DO_CRASH" = 1 ]; then [ -w "$LIB" ] || die "Needs administrator rights: run with sudo."; fi
}

# Position of our entry in Info.plist's JVMOptions, or nothing.
opt_index() {
  i=0
  while v=$(/usr/libexec/PlistBuddy -c "Print :JVMOptions:$i" "$PLIST" 2>/dev/null); do
    case "$v" in *spss-hidpi.jar*) echo "$i"; return 0 ;; esac
    i=$((i + 1))
  done
}
