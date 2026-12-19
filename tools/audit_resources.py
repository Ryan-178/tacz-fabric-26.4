#!/usr/bin/env python3
"""枪包资源全量一致性审计：display → model/animation/texture 是否都能落到真实文件。"""
import json, os, re, sys, collections

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PK = os.path.join(ROOT, "src/main/resources/resourcepacks/tacz_default_gun/assets/tacz")
OWN = os.path.join(ROOT, "src/main/resources/assets/tacz")


def uncomment(s):
    # 枪包 json 里有 // 行注释
    return re.sub(r'(^|\s)//.*$', '', s, flags=re.M)


def load(p):
    with open(p, encoding='utf-8') as f:
        return json.loads(uncomment(f.read()))


geo, anim, tex = set(), set(), set()
for base, dirs, files in os.walk(PK):
    for f in files:
        p = os.path.join(base, f)
        rel = os.path.relpath(p, PK).replace(os.sep, '/')
        if rel.startswith('geo_models/') and f.endswith('.json'):
            geo.add(rel[len('geo_models/'):-len('.json')])
        elif rel.startswith('animations/') and f.endswith('.json'):
            inner = rel[len('animations/'):]
            for suffix in ('.animation.json', '.json'):
                if inner.endswith(suffix):
                    anim.add(inner[:-len(suffix)])
                    break
        elif rel.startswith('textures/') and f.endswith('.png'):
            tex.add(rel)

missing = collections.defaultdict(list)
checked = 0

def check_display(path, kind):
    global checked
    try:
        j = load(path)
    except Exception as e:
        missing['display解析失败'].append(f"{path}: {e}")
        return
    checked += 1
    m = j.get('model')
    if m:
        p = m.split(':', 1)[1] if ':' in m else m
        if p not in geo:
            missing[f'{kind} model'].append(f"{os.path.basename(path)} -> {m}")
    t = j.get('texture')
    if t:
        p = t.split(':', 1)[1] if ':' in t else t
        if not p.startswith('textures/'):
            p = 'textures/' + p
        if not p.endswith('.png'):
            p += '.png'
        if p not in tex:
            missing[f'{kind} texture'].append(f"{os.path.basename(path)} -> {t}")
    a = j.get('animation')
    if a:
        p = a.split(':', 1)[1] if ':' in a else a
        if p not in anim:
            missing[f'{kind} animation'].append(f"{os.path.basename(path)} -> {a}")

for d, kind in [('display/guns', '枪'), ('display/ammo', '弹药'),
                ('display/attachments', '配件'), ('display/attachment_variants', '配件变体'),
                ('display/slot_adapters', '槽位适配器'), ('display/blocks', '方块')]:
    full = os.path.join(PK, d)
    if not os.path.isdir(full):
        missing['目录缺失'].append(d)
        continue
    for f in sorted(os.listdir(full)):
        if f.endswith('.json'):
            check_display(os.path.join(full, f), kind)

print(f"审计 display 文件: {checked}")
print(f"geo_models: {len(geo)}  animations: {len(anim)}  textures: {len(tex)}")
if not missing:
    print("结果: 全部解析成功，没有指向不存在的资源")
else:
    for k, v in missing.items():
        print(f"\n[{k}] {len(v)} 条")
        for x in v[:12]:
            print("  ", x)
        if len(v) > 12:
            print(f"   ... 还有 {len(v) - 12} 条")
