#!/bin/sh
# Installs the SPSS 26 fixes:  sudo ./install.sh [all|retina|crash-fix]
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
. "$HERE/common.sh"
parse_target "$1"
check_app
DIST="$HERE/dist"

# Earlier builds of our fix. The add-on is built on each Mac, so it is recognized by its function
# name instead (from https://github.com/kemalsanli/spss-macos-fix).
OUR_SUM=37baf264fe40ffc7e185e02fcaf8924a

# Check everything before changing anything.
if [ "$DO_CRASH" = 1 ]; then
  [ -f "$LIB/libplatdep.orig.dylib" ] && [ -f "$SHIM" ] || {
    [ "$1" = crash-fix ] && die "This install has no compatibility add-on to fix (see README); nothing changed."
    echo "Crash fix skipped: no compatibility add-on in this install (see README)."; DO_CRASH=0; }
fi
if [ "$DO_CRASH" = 1 ]; then
  case "$(sum "$SHIM")" in
    "$(sum "$DIST/libplatdep.dylib")"|"$OUR_SUM") CRASH_STATE=done ;;
    *)
      LC_ALL=C grep -q spssfix_CFLocaleCopyCurrent "$SHIM" ||
        die "libplatdep.dylib is not a version this fix was made for; nothing changed."
      CRASH_STATE=todo ;;
  esac
fi

if [ "$DO_CRASH" = 1 ]; then
  if [ "$CRASH_STATE" = todo ]; then
    cp -p "$SHIM" "$SHIM.before-crash-fix"
    cp "$DIST/libplatdep.dylib" "$SHIM.new"; chmod 755 "$SHIM.new"; mv -f "$SHIM.new" "$SHIM"
    echo "Crash fix installed."
  else
    echo "Crash fix already installed."
  fi
fi

if [ "$DO_RETINA" = 1 ]; then
  cp "$DIST/spss-hidpi.jar" "$DIST/libspss-hidpi.dylib" "$BIN/"
  chmod 644 "$BIN/spss-hidpi.jar"; chmod 755 "$BIN/libspss-hidpi.dylib"
  if [ -n "$(opt_index)" ]; then
    echo "Retina fix updated (was already switched on)."
  else
    cp -p "$PLIST" "$PLIST.before-hidpi"
    /usr/libexec/PlistBuddy -c "Add :JVMOptions:0 string $OPT" "$PLIST"
    plutil -lint -s "$PLIST" || { cp -p "$PLIST.before-hidpi" "$PLIST"; die "Could not edit Info.plist; restored it."; }
    echo "Retina fix installed."
  fi
fi
echo "Open SPSS as usual."
