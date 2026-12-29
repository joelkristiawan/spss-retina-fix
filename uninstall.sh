#!/bin/sh
# Removes the SPSS 26 fixes:  sudo ./uninstall.sh [all|retina|crash-fix]
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
. "$HERE/common.sh"
parse_target "$1"
check_app

if [ "$DO_RETINA" = 1 ]; then
  i=$(opt_index)
  [ -z "$i" ] || /usr/libexec/PlistBuddy -c "Delete :JVMOptions:$i" "$PLIST"
  rm -f "$BIN/spss-hidpi.jar" "$BIN/libspss-hidpi.dylib"
  # Drop our backup only if the settings now match it.
  if [ -f "$PLIST.before-hidpi" ] && [ "$(plutil -convert xml1 -o - "$PLIST")" = "$(plutil -convert xml1 -o - "$PLIST.before-hidpi")" ]; then
    rm "$PLIST.before-hidpi"
  fi
  echo "Retina fix removed."
fi

if [ "$DO_CRASH" = 1 ]; then
  if [ -f "$SHIM.before-crash-fix" ]; then
    mv -f "$SHIM.before-crash-fix" "$SHIM"; echo "Crash fix removed."
  else
    echo "Crash fix: nothing to undo."
  fi
fi
