"""萌典（教育部重編國語辭典修訂本）JSON → StarDict（給 KOReader）。
用法：python3 -I momobook/tools/moedict2stardict.py <dict-revised.json.xz> <輸出資料夾>
資料授權 CC BY-ND 3.0 TW（教育部），只供自己裝置使用，不要散布轉好的檔案。
"""
from __future__ import annotations

import html
import json
import lzma
import os
import re
import struct
import sys

PUA = re.compile(r"\{\[[0-9a-f]{4}\]\}")


def clean(s: str) -> str:
    return html.escape(PUA.sub("□", s or "").replace("`", "").replace("~", ""))


def main() -> None:
    if len(sys.argv) != 3:
        print("Usage: python3 -I moedict2stardict.py <dict-revised.json.xz> <out_dir>", file=sys.stderr)
        sys.exit(2)

    src, out = sys.argv[1], sys.argv[2]
    with lzma.open(src) as fp:
        data = json.load(fp)

    entries: dict[str, list[str]] = {}
    for entry in data:
        title = PUA.sub("", entry.get("title", "")).replace("`", "").replace("~", "").strip()
        if not title:
            continue
        parts: list[str] = []
        for het in entry.get("heteronyms", []):
            head = []
            if het.get("bopomofo"):
                head.append(clean(het["bopomofo"]))
            if het.get("pinyin"):
                head.append(clean(het["pinyin"]))
            if head:
                parts.append("<p><b>" + "　".join(head) + "</b></p>")
            cur_type = None
            items: list[str] = []
            for d in het.get("definitions", []):
                ty = d.get("type", "")
                if ty != cur_type and ty:
                    if items:
                        parts.append("<ol>" + "".join(items) + "</ol>")
                        items = []
                    parts.append("<p>〔" + clean(ty) + "〕</p>")
                    cur_type = ty
                li = clean(d.get("def", ""))
                for key in ("example", "quote"):
                    for x in d.get(key, []) or []:
                        li += "<br/><i>" + clean(x) + "</i>"
                for x in d.get("link", []) or []:
                    li += "<br/>" + clean(x)
                items.append("<li>" + li + "</li>")
            if items:
                parts.append("<ol>" + "".join(items) + "</ol>")
        if parts:
            entries.setdefault(title, []).append("".join(parts))

    def sort_key(w: str) -> tuple[bytes, bytes]:
        b = w.encode("utf-8")
        return (b.lower(), b)

    os.makedirs(out, exist_ok=True)
    base = os.path.join(out, "moedict")
    idx = bytearray()
    off = 0
    with open(base + ".dict", "wb") as f:
        for w in sorted(entries, key=sort_key):
            body = "<hr/>".join(entries[w]).encode("utf-8")
            f.write(body)
            idx += w.encode("utf-8") + b"\0" + struct.pack(">II", off, len(body))
            off += len(body)
    with open(base + ".idx", "wb") as f:
        f.write(idx)
    with open(base + ".ifo", "w", encoding="utf-8", newline="\n") as f:
        f.write(
            "StarDict's dict ifo file\nversion=2.4.2\n"
            f"wordcount={len(entries)}\nidxfilesize={len(idx)}\n"
            "bookname=萌典（教育部重編國語辭典修訂本）\nsametypesequence=h\n"
            "description=資料來源：教育部《重編國語辭典修訂本》，萌典 g0v/moedict-data 整理；CC BY-ND 3.0 TW，僅供個人使用。\n"
        )
    print(len(entries), "entries", off, "bytes")


if __name__ == "__main__":
    main()
