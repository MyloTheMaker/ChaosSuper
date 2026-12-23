"""Fails the build if code that runs on a dedicated server refers to client-only classes.

Scans the named (dev) jar: every class outside the client packages must not mention net/minecraft/client/ or our own
client package, because a dedicated server doesn't have those classes (NoClassDefFoundError, server crash).
"""
import glob, re, sys, zipfile

CLIENT_SIDE = ("dev/chaossuper/client/", "dev/chaossuper/mixin/client/", "dev/chaossuper/compat/jei/")
jars = [j for j in glob.glob("build/devlibs/*.jar") if "sources" not in j]
if not jars:
    print("no dev jar found; skipping"); sys.exit(0)
bad = {}
with zipfile.ZipFile(jars[0]) as z:
    for n in z.namelist():
        if not n.endswith(".class") or not n.startswith("dev/chaossuper/") or n.startswith(CLIENT_SIDE):
            continue
        data = z.read(n)
        hits = set(m.decode() for m in re.findall(rb"net/minecraft/client/[A-Za-z0-9_/$]+|dev/chaossuper/client/[A-Za-z0-9_/$]+", data))
        if hits:
            bad[n] = sorted(hits)
for n, h in sorted(bad.items()):
    print("::error::%s uses client-only %s" % (n, ", ".join(h[:6])))
print("server-safety check: %d problem class(es)" % len(bad))
sys.exit(1 if bad else 0)
