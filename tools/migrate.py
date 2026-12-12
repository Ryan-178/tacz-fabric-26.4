#!/usr/bin/env python3
"""TACZ 1.20.1(Forge) → 26.4(Fabric) 机械改写器。

只做“语义等价、可以正则安全替换”的那部分改写；凡是会改变语义的（ItemStack 的 NBT ↔
DataComponents、Forge 事件、Capability）一律不动，留给编译器报错后人工/分批处理。

用法：
    python3 tools/migrate.py --dry-run            # 只统计，不写文件
    python3 tools/migrate.py --packages api resource item entity util
    python3 tools/migrate.py --list-rules
"""

import argparse
import collections
import pathlib
import re
import sys

UPSTREAM = pathlib.Path("/home/user/Doubao/chats/38459983957076738/upstream/TACZ-1.20.1-forge/src/main/java/com/tacz/guns")
TARGET = pathlib.Path("/home/user/Doubao/chats/38459983957076738/TACZ-fabric-26.4/src/main/java/com/tacz/guns")

# 已经移植/正在移植的包，批量搬运时跳过
DEFAULT_SKIP = {"client", "compat", "network", "config", "command", "init", "fabric", "block", "mixin"}

NBT_NUMERIC = {
    "getByte": ("0", "byte"),
    "getShort": ("0", "short"),
    "getInt": ("0", "int"),
    "getLong": ("0L", "long"),
    "getFloat": ("0.0F", "float"),
    "getDouble": ("0.0D", "double"),
}


def build_rules():
    rules = []

    def add(name, pattern, repl, flags=0):
        rules.append((name, re.compile(pattern, flags), repl))

    # 0) Forge 事件总线 / 逻辑侧：换成我们自己的替身（必须在“剥离 forge import”之前）
    add("eventbus-import",
        r"import\s+net\.minecraftforge\.common\.MinecraftForge;",
        "import com.tacz.guns.fabric.event.TaczEventBus;")
    add("eventbus-post", r"MinecraftForge\.EVENT_BUS\.post\(", "TaczEventBus.post(")
    add("logicalside-import",
        r"import\s+net\.minecraftforge\.fml\.LogicalSide;",
        "import com.tacz.guns.fabric.event.LogicalSide;")
    # Dist 也常和 LogicalSide 一起出现，改成我们自己的判定
    add("dist-import", r"import\s+net\.minecraftforge\.api\.distmarker\.Dist;", "")
    add("dist-client", r"FMLEnvironment\.dist\s*==\s*Dist\.CLIENT", "com.tacz.guns.GunMod.isClient()")

    # 1) Forge 专属 import 直接删（Forge 事件总线、注解、Dist 都靠这条）
    add("strip-forge-import",
        r"^import\s+(?:net\.minecraftforge|org\.apache\.logging\.log4j\.Marker)[^\n]*\n", "", re.M)

    # 2) ResourceLocation → Identifier
    add("rl-new-two-args",
        r"new\s+ResourceLocation\(\s*([^,()]+?)\s*,\s*([^,()]+?)\s*\)",
        r"Identifier.fromNamespaceAndPath(\1, \2)")
    add("rl-new-one-arg", r"new\s+ResourceLocation\(\s*([^,()]+?)\s*\)", r"Identifier.parse(\1)")
    add("rl-type", r"\bResourceLocation\b", "Identifier")
    add("rl-import", r"import\s+net\.minecraft\.resources\.Identifier;",
        "import net.minecraft.resources.Identifier;")

    # 3) CompoundTag 取值：getX(k) → getXOr(k, default)，与 1.20.1 “缺失返回 0” 的语义一致
    for getter, (default, _) in NBT_NUMERIC.items():
        add(f"nbt-{getter}",
            r"\.%s\(\s*([^,()]+?)\s*\)" % getter,
            r".%sOr(\1, %s)" % (getter, default))
    add("nbt-getString", r'\.getString\(\s*([^,()]+?)\s*\)', r'.getStringOr(\1, "")')
    add("nbt-getBoolean", r"\.getBoolean\(\s*([^,()]+?)\s*\)", r".getBooleanOr(\1, false)")
    add("nbt-getCompound", r"\.getCompound\(\s*([^,()]+?)\s*\)", r".getCompoundOrEmpty(\1)")
    add("nbt-getList", r"\.getList\(\s*([^,()]+?)\s*\)", r".getListOrEmpty(\1)")

    # 4) NumericTag#getAsX → xValue()
    add("numeric-tag",
        r"\.getAs(Byte|Short|Int|Long|Float|Double)\(\)",
        lambda m: ".%sValue()" % m.group(1).lower())

    # 5) StringTag#getAsString() → value()
    add("string-tag-cast", r"\(\(StringTag\)\s*([\w.]+)\)\.getAsString\(\)", r"((StringTag) \1).value()")

    # 6) Forge 事件总线 → 自研 TaczEventBus（post 返回值语义已在 TaczEventBus 里对齐）
    add("eventbus-post", r"MinecraftForge\.EVENT_BUS\.post\(", "TaczEventBus.post(")
    add("eventbus-field", r"\bMinecraftForge\.EVENT_BUS\b", "TaczEventBus")
    add("logicalside-import",
        r"import\s+net\.minecraftforge\.fml\.LogicalSide;",
        "import com.tacz.guns.fabric.event.LogicalSide;")
    add("dist-import", r"import\s+net\.minecraftforge\.api\.distributor\.Dist;\n", "")

    # 7) Level#isClientSide 字段 → 方法
    add("isclientside-field", r"\.isClientSide(?!\s*[\(\w])", ".isClientSide()")

    return rules


def migrate_text(text, stats, filename):
    for name, pattern, repl in build_rules():
        text, n = pattern.subn(repl, text)
        if n:
            stats[name] += n
    # 删掉 Forge 专属注解（@Mod / @SubscribeEvent / @OnlyIn / @EventBusSubscriber …）
    text, n = re.subn(r"^\s*@(?:Mod|SubscribeEvent|OnlyIn|EventBusSubscriber|Mod\.EventBusSubscriber)(?:\([^)\n]*\))?\s*\n",
                      "", text, flags=re.M)
    if n:
        stats["strip-forge-annotation"] += n
    return text


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--packages", nargs="*", default=None, help="要迁移的顶层包（默认全部除 skip）")
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--no-overwrite", action="store_true", help="目标已存在则跳过（保护手工适配过的文件）")
    parser.add_argument("--list-rules", action="store_true")
    args = parser.parse_args()

    if args.list_rules:
        for name, pattern, _ in build_rules():
            print(f"{name:22s} {pattern.pattern}")
        return 0

    packages = args.packages
    if not packages:
        packages = sorted(p.name for p in UPSTREAM.iterdir()
                          if p.is_dir() and p.name not in DEFAULT_SKIP)

    stats = collections.Counter()
    files = 0
    for pkg in packages:
        src_dir = UPSTREAM / pkg
        if not src_dir.is_dir():
            print(f"skip (not a dir): {pkg}", file=sys.stderr)
            continue
        for src in sorted(src_dir.rglob("*.java")):
            rel = src.relative_to(UPSTREAM)
            dst = TARGET / rel
            text = src.read_text(encoding="utf-8")
            new = migrate_text(text, stats, str(rel))
            files += 1
            if not args.dry_run:
                if args.no_overwrite and dst.exists():
                    stats["skipped-existing"] += 1
                    continue
                dst.parent.mkdir(parents=True, exist_ok=True)
                dst.write_text(new, encoding="utf-8")

    print(f"{'[dry-run] ' if args.dry_run else ''}处理 {files} 个文件，改写统计：")
    for name, n in stats.most_common():
        print(f"  {name:22s} {n}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
