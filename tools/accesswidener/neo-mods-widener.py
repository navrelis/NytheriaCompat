"""Turns Nytheria Compat's access transformer cache (accessTransformers_<hash>.txt in <game dir>/.nytheria_compat, intermediary
names, written by AccessTransformerLoader.convertTransformers for ModLock's four NeoForge mods) into classTweaker lines in named
names, for the static section of src/main/resources/nytheria_compat.classtweaker.

    py -3 tools/accesswidener/neo-mods-widener.py <accessTransformers_*.txt> <Loom mappings.tiny (official, intermediary, named)>
"""
import re
import sys

cache, tiny = sys.argv[1], sys.argv[2]
to_named, to_official, members, by_name = {}, {}, {}, {}
with open(tiny, encoding="utf-8") as f:
    header = f.readline().rstrip("\n").split("\t")
    i, n = header.index("intermediary") - 3, header.index("named") - 3
    owner = None
    for line in f:
        p = line.rstrip("\n").split("\t")
        if p[0] == "c":
            owner = p[1 + i]
            to_named[owner], to_official[owner] = p[1 + n], p[1]
        elif len(p) > 3 and p[0] == "" and p[1] in ("f", "m"):
            # member descriptors in the tiny file use its first namespace (official)
            members[(owner, p[3 + i], p[2])] = p[3 + n]
            by_name[p[3 + i]] = p[3 + n]  # intermediary member names are unique, also for an override the file lists only once


def remap(desc, names):
    return re.sub(r"L([^;]+);", lambda m: "L" + names.get(m.group(1), m.group(1)) + ";", desc)


lines = []
with open(cache, encoding="utf-8") as f:
    for line in f:
        kind, owner, name, desc, access = line.rstrip("\n").split("\t")
        if kind == "c":
            out = f"{access.lower()} class {to_named[owner]}"
        else:
            known = all(c in to_named for c in re.findall(r"L(net/minecraft/[^;]+);", desc))
            member = name if name == "<init>" and known else members.get((owner, name, remap(desc, to_official)), by_name.get(name) if re.fullmatch(r"(method|field)_\d+", name) else None)
            if member is None:  # a stale SRG or Mojang name in a mod's transformer: matches nothing at runtime either
                print(f"skipped {line.strip()}", file=sys.stderr)
                continue
            out = f"{access.lower()} {'field' if kind == 'f' else 'method'} {to_named[owner]} {member} {remap(desc, to_named)}"
        if out not in lines:
            lines.append(out)
print("\n".join(lines))
