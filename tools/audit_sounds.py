#!/usr/bin/env python3
"""检查每把枪 / 每种弹药 / 配件 display 里写的音效 id 是否真的有 ogg 文件。"""
import json, os, re, collections

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PK = os.path.join(ROOT, "src/main/resources/resourcepacks/tacz_default_gun/assets/tacz")


def load(p):
    with open(p, encoding='utf-8') as f:
        return json.loads(re.sub(r'(^|\s)//.*$', '', f.read(), flags=re.M))


sound_files = set()
for base, _, files in os.walk(os.path.join(PK, 'sounds')):
    for f in files:
        if f.endswith('.ogg'):
            rel = os.path.relpath(os.path.join(base, f), os.path.join(PK, 'sounds')).replace(os.sep, '/')
            sound_files.add(rel[:-len('.ogg')])

missing = collections.defaultdict(list)
total = 0

for d, kind in [('display/guns', '枪'), ('display/ammo', '弹药'), ('display/attachments', '配件'),
                ('display/attachment_variants', '配件变体'), ('display/slot_adapters', '槽位适配器'),
                ('display/blocks', '方块')]:
    full = os.path.join(PK, d)
    if not os.path.isdir(full):
        continue
    for f in sorted(os.listdir(full)):
        if not f.endswith('.json'):
            continue
        j = load(os.path.join(full, f))
        sounds = j.get('sounds')
        if not isinstance(sounds, dict):
            continue
        for key, value in sounds.items():
            if not isinstance(value, str):
                continue
            total += 1
            path = value.split(':', 1)[1] if ':' in value else value
            if path not in sound_files:
                missing[kind].append(f"{f}: sounds.{key} -> {value}")

print(f"音效引用: {total} 条, 实际 ogg: {len(sound_files)} 个")
if missing:
    for k, v in missing.items():
        print(f"\n[{k}] 缺失 {len(v)} 条")
        for x in v[:10]:
            print('  ', x)
        if len(v) > 10:
            print(f'   ... 还有 {len(v)-10} 条')
else:
    print("结果: 全部音效引用都有对应 ogg")
