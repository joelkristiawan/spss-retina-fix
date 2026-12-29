# spss-retina

Keeping an older IBM SPSS Statistics usable on a current Mac: sharp on Retina displays, and with a
statistics engine that starts reliably.

| Before | After |
|---|---|
| ![Blurry SPSS table](docs/before.jpg) | ![Sharp SPSS table](docs/after.jpg) |

You need your own licensed copy of SPSS. This repository contains no IBM files and changes nothing
about licensing. It is not affiliated with or endorsed by IBM.

## What has been tested

| | |
|---|---|
| SPSS | Statistics 26.0.0.2 |
| macOS | 27.3, Apple Silicon (SPSS is an Intel app, so it runs under Rosetta 2) |
| Displays | built-in Retina and an external 4K/5K display |

Other SPSS versions are untested. The scripts are written for 26.

## Credit: the compatibility add-on we build on

We run SPSS with the compatibility add-on from
[kemalsanli/spss-macos-fix](https://github.com/kemalsanli/spss-macos-fix) by Kemal Sanli (MIT).
It renames IBM's `libplatdep.dylib` to `libplatdep.orig.dylib` and puts a small replacement in
front of it that reports the locale as `en_US` and resolves `localhost` to `127.0.0.1`, so that
the statistics engine can start and talk to the user interface.

**Install that first**, following its own instructions, then run our installer. Our crash fix is a
rebuild of that add-on and keeps its behaviour. Running its script again afterwards replaces our
rebuild, so run our installer again too.

Our test installation also had a few other edited settings that are not part of that add-on. We
have not tested what SPSS does without them.

## Quick start

Quit SPSS, then:

```bash
sudo ./install.sh
```

Open SPSS as usual. To undo:

```bash
sudo ./uninstall.sh
```

Both accept `retina` or `crash-fix` to handle one fix only. If SPSS is not in
`/Applications/IBM/SPSS/Statistics/26/`, pass its path:

```bash
sudo SPSS_APP="/path/to/SPSSStatistics.app" ./install.sh
```

The installer uses the prebuilt files in `dist/`, so no developer tools are needed.

## How old SPSS is made to work on new macOS

### 1. Blurry text and charts on Retina

SPSS 26 runs on a bundled Java 8. macOS offers it a 2x display, but two things lose that:

- **Java never sees the Retina screen.** It finds the display through a lookup that current macOS no
  longer answers, so it reports a scale of 1. Settings such as `-Dsun.java2d.uiScale=2.0` do not
  help. We replace that one lookup with a CoreGraphics call (`src/retina/native/scale.c`).
- **SPSS draws tables and charts into 1x images.** We give those images a 2x copy that Java picks on
  Retina screens (`src/retina/java`). Layout and export still see the original size.

Both are applied in memory by a Java agent. On disk, the installer adds two files to
`Contents/bin` and one line to `Info.plist`.

### 2. The engine crashing at startup

The symptom is a random failure to start, with this in the log:

```
Fatal error: Duplicate keys of type 'String' were found in a Dictionary.
```

The engine asks for the system locale while its libraries are still loading. With the add-on
described above, that can happen before Swift, which macOS uses internally, has chosen its random
hash seed. The answer is cached under one seed and looked up under another, and macOS aborts.

The fix (`src/crash-fix/platdep.c`) is the same add-on, rebuilt so that it links Foundation. That
makes macOS initialize it first. IBM's own library is not touched.

On an install without the add-on, the installer skips this fix. Install the add-on first (see Credit).

### If you are trying another old version

1. Check the architecture with `file` on the files in `Contents/MacOS`. Intel apps need Rosetta 2.
2. If it will not start, read the `hs_err_pid*.log` files in `Contents/bin`. The "Problematic frame"
   line and the native stack show where it died.
3. If it is blurry, check what Java thinks the screen scale is before changing Java options.
4. Work on a copy of the app, and keep a way back.

## Limits

- Not checked on screen: the table editor, chart editor, printing and exporting.
- Toolbar icons stay a little soft because they are low-resolution images.
- Reinstalling or updating SPSS removes the fixes. Run the installer again.
- The installer only replaces the add-on's `libplatdep.dylib` or our own, and otherwise changes nothing.
- Apple has said Rosetta 2 will be largely withdrawn after macOS 27. Expect SPSS 26, and these
  fixes, to stop working on macOS 28.

## Building from source

Needs the Xcode command line tools, a JDK that can target Java 8, and SPSS 26 installed.

```bash
./build.sh
```

```bash
./tests/run.sh
```

`build.sh` overwrites `dist/`. The installer only treats a rebuilt `libplatdep.dylib` as already
installed if it matches `dist/` or the original release, so uninstall the crash fix before
installing a changed one.

## Layout

```
spss-retina/
├── install.sh, uninstall.sh, common.sh
├── build.sh
├── dist/            prebuilt files the installer copies
├── src/
│   ├── retina/      Java agent and the display scale replacement
│   └── crash-fix/   rebuilt compatibility add-on, with its MIT license
├── tests/
└── docs/            before and after images
```
