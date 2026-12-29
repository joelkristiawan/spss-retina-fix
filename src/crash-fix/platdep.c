/* Replacement for the compatibility library lib/libplatdep.dylib in SPSS 26.
 *
 * Based on src/spssfix.c from https://github.com/kemalsanli/spss-macos-fix
 * Copyright (c) 2026 Kemal Sanli, MIT License (see LICENSE in this folder).
 *
 * Same behaviour as the one it replaces: re-exports IBM's libplatdep.orig.dylib, reports the
 * locale as en_US, and resolves "localhost" to 127.0.0.1.
 *
 * The fix is in how it is linked (see build.sh in the repository root). IBM's code asks for the locale while libraries
 * are still loading. Without a link to Foundation, that can happen before Swift has chosen its
 * hash seed; the locale is cached under one seed, looked up under another, and macOS aborts with
 * "Duplicate keys of type 'String'" about half the time. Linking Foundation makes dyld
 * initialize it, and Swift, first.
 */
#include <CoreFoundation/CoreFoundation.h>
#include <netdb.h>
#include <string.h>

static CFLocaleRef fix_CFLocaleCopyCurrent(void) {
    CFLocaleRef l = CFLocaleCreate(kCFAllocatorDefault, CFSTR("en_US"));
    if (l) return l;
    l = CFLocaleGetSystem();
    return l ? (CFLocaleRef)CFRetain(l) : NULL;
}

static int fix_getaddrinfo(const char *host, const char *service, const struct addrinfo *hints, struct addrinfo **res) {
    if (!host || strcmp(host, "localhost") != 0) return getaddrinfo(host, service, hints, res);
    struct addrinfo h;
    if (hints) h = *hints; else memset(&h, 0, sizeof h);
    h.ai_family = AF_INET;
    return getaddrinfo("127.0.0.1", service, &h, res);
}

__attribute__((used, section("__DATA,__interpose"))) static const struct { const void *now, *was; } fixes[] = {
    {(const void *)fix_CFLocaleCopyCurrent, (const void *)CFLocaleCopyCurrent},
    {(const void *)fix_getaddrinfo, (const void *)getaddrinfo},
};
