#!/usr/bin/env python3
"""把 class 文件常量池里的 `MethodParameters` 属性名改写成未知属性名。

背景（本机实测）：
  JDK 21/25 的 javac 会给「内部类构造函数里由编译器补的合成参数（mandated）」生成
  MethodParameters 属性，且参数名索引为 0（没有名字）。d8（build-tools 33 的 3.3.20
  与 34 的 8.2.2 都试过）解析到空名字会抛内部 NPE：
      java.lang.NullPointerException: Cannot invoke "String.length()" because "<parameter1>" is null
  于是整个 dex 生成失败。

做法：
  MethodParameters 只是给反射（Parameter.getName/isNamePresent）用的可选元数据，
  JVM 规范要求虚拟机忽略不认识的属性。这里在常量池里做一个「等长改名」，
  既不改动 class 文件结构（零风险），又让 d8 不再把它当已知属性解析。

用法：python3 fix_class_jdk.py <classes 目录> [更多目录]
"""
import os
import sys

OLD = b"MethodParameters"
NEW = b"H1HomeNoMethodPa"
assert len(OLD) == len(NEW), "等长替换的前提被破坏"

# 常量池各 tag 的负载长度（Utf8 特殊处理；Long/Double 占两个槽位）
CP_TAG_SIZE = {
    3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4,
    11: 4, 12: 4, 15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2,
}


def fix_one(path):
    """返回改写的常量池条目数；-1 表示放弃（结构不认识）。"""
    with open(path, "rb") as f:
        data = bytearray(f.read())
    if len(data) < 10 or data[:4] != b"\xca\xfe\xba\xbe":
        return -1
    count = int.from_bytes(data[8:10], "big")
    pos = 10
    hits = 0
    i = 1
    while i < count:
        if pos >= len(data):
            return -1
        tag = data[pos]
        pos += 1
        if tag == 1:
            ln = int.from_bytes(data[pos:pos + 2], "big")
            start = pos + 2
            if ln == len(OLD) and data[start:start + ln] == OLD:
                data[start:start + ln] = NEW
                hits += 1
            pos = start + ln
        else:
            size = CP_TAG_SIZE.get(tag)
            if size is None:
                return -1
            if tag in (5, 6):
                i += 1
            pos += size
        i += 1
    if hits:
        with open(path, "wb") as f:
            f.write(bytes(data))
    return hits


def main(argv):
    if len(argv) < 2:
        print(__doc__)
        return 2
    files = total = bad = 0
    for root in argv[1:]:
        for dirpath, _dirs, names in os.walk(root):
            for n in names:
                if not n.endswith(".class"):
                    continue
                files += 1
                r = fix_one(os.path.join(dirpath, n))
                if r < 0:
                    bad += 1
                else:
                    total += r
    print("  改写 MethodParameters：%d 个 class 中共 %d 处%s"
          % (files, total, ("，跳过 %d 个（结构未知）" % bad) if bad else ""))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
