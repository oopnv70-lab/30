#!/usr/bin/env python3
"""检查 Kotlin 函数：返回类型不是 Result<T> 时，runCatching 的结果必须被解包。

防止 AnyKernel3Packer 那类 `expected 'X', actual 'Result<X>'` 的 Return type mismatch
再次混进构建。合法写法有两种：
  1. fun f(): Result<T> = runCatching { ... }            // 直接返回 Result
  2. fun f(): T = runCatching { ... }.getOrDefault(...)  // 解包
"""
import pathlib
import re
import sys

ROOT = pathlib.Path("app/src/main/kotlin")
SIGNATURE = re.compile(r'fun\s+\w+\s*\([^)]*\)\s*:\s*([\w.]+)\s*=\s*runCatching\s*\{')
UNWRAP = re.compile(
    r'\.(getOrDefault|getOrThrow|getOrElse|fold|map|mapCatching|onSuccess|onFailure'
    r'|isSuccess|isFailure|exceptionOrNull|getOrNull)\b'
)


def matching_brace(text: str, start: int) -> int:
    depth = 1
    i = start
    while i < len(text) and depth:
        c = text[i]
        if c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
        i += 1
    return i


def main() -> int:
    problems = []
    for path in sorted(ROOT.rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        for m in SIGNATURE.finditer(text):
            rtype = m.group(1)
            if rtype.startswith("Result") or rtype.startswith("kotlin.Result"):
                continue
            end = matching_brace(text, m.end())
            tail = text[end:end + 200].lstrip()
            if not UNWRAP.match(tail):
                line = text[:m.start()].count("\n") + 1
                problems.append(f"{path}:{line}: 返回类型 {rtype} 且 runCatching 结果未解包")

    if problems:
        print("\n".join(problems))
        print("函数返回类型不是 Result<T> 时，runCatching 的结果必须解包（getOrDefault/getOrThrow/fold 等）")
        return 1
    print("runCatching 返回类型检查通过")
    return 0


if __name__ == "__main__":
    sys.exit(main())
