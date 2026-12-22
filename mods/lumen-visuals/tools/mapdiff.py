#!/usr/bin/env python3
"""Сравнение кода Minecraft между версиями для портирования Lumen.

  python3 tools/mapdiff.py <база.tiny> <цель.tiny> [src/main/java]

Берёт классы из @Mixin(...) и показывает для каждого, какие методы и поля
пропали, переименованы или поменяли сигнатуру в целевой версии.
Файлы .tiny — это mappings/mappings.tiny из yarn-<версия>-v2.jar (maven.fabricmc.net).
"""
import re, sys, pathlib

def load(path):
    named2int, cls = {}, {}  # named class -> intermediary; intermediary -> {named, members}
    cur = None
    for line in open(path, encoding='utf8'):
        p = line.rstrip('\n').split('\t')
        if p[0] == 'c':
            cur = {'named': p[2], 'm': {}, 'f': {}}
            cls[p[1]] = cur
            named2int[p[2]] = p[1]
        elif cur is not None and len(p) >= 5 and p[0] == '' and p[1] in ('m', 'f'):
            cur[p[1]][p[3]] = (p[2], p[4])  # intermediary member -> (desc, named)
    return named2int, cls

def main():
    base, target = load(sys.argv[1]), load(sys.argv[2])
    src = pathlib.Path(sys.argv[3] if len(sys.argv) > 3 else 'src/main/java')
    imports = {}
    targets = set()
    for f in src.rglob('*.java'):
        text = f.read_text(encoding='utf8')
        imp = dict((m.group(2), m.group(1) + m.group(2)) for m in re.finditer(r'import\s+([\w.]+\.)(\w+);', text))
        wild = re.findall(r'import\s+([\w.]+)\.\*;', text)
        for m in re.finditer(r'@Mixin\(\s*(?:value\s*=\s*)?\{?([^)}]*)', text):
            for c in re.findall(r'(\w+(?:\.\w+)*)\.class', m.group(1)):
                full = imp.get(c.split('.')[0])
                if not full:
                    full = next((w + '.' + c for w in wild if (w + '.' + c).replace('.', '/') in base[0]), c)
                if '.' in c and c.split('.')[0] in imp: full = imp[c.split('.')[0]] + '$' + '$'.join(c.split('.')[1:])
                targets.add(full.replace('.', '/'))
    b_n2i, b_cls = base
    t_n2i, t_cls = target
    for named in sorted(targets):
        inter = b_n2i.get(named)
        if not inter:
            print(f'? {named}: нет в базовой версии'); continue
        tc = t_cls.get(inter)
        if not tc:
            print(f'✗ {named}: класса НЕТ в целевой версии'); continue
        out = []
        if tc['named'] != named: out.append(f'  класс называется {tc["named"]}')
        bc = b_cls[inter]
        for kind in ('m', 'f'):
            for mi, (desc, name) in bc[kind].items():
                if mi.startswith('<'): continue
                if mi not in tc[kind]:
                    alt = [f'{d}' for k, (d, n) in tc[kind].items() if n == name]
                    out.append(f'  - {name}{desc if kind == "m" else ""} пропал' + (f'; есть {name}{alt[0]}' if alt else ''))
                else:
                    tdesc, tname = tc[kind][mi]
                    if tname != name: out.append(f'  ~ {name} → {tname}')
                    if tdesc != desc: out.append(f'  ≠ {name}: {desc}  →  {tdesc}')
        if out:
            print(f'■ {named}'); print('\n'.join(out))

main()
