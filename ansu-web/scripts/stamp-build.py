"""构建后写入版本标记，供启动脚本判断生产包是否可用。

用法：python scripts/stamp-build.py
执行后会：
1. 生成 .src-version 与 dist/.build-version（同一个版本号）；
2. 校验 dist 的 CSS 里确实包含字体变量，避免打了旧包。
"""

from datetime import datetime
from pathlib import Path
import sys

web = Path(__file__).resolve().parent.parent
dist = web / "dist"

if not (dist / "index.html").exists():
    print("dist 不存在，请先执行 npm run build", file=sys.stderr)
    sys.exit(1)

version = datetime.now().strftime("%Y%m%d%H%M")
(web / ".src-version").write_text(version + "\n", encoding="ascii", newline="\n")
(dist / ".build-version").write_text(version + "\n", encoding="ascii", newline="\n")

css_files = list((dist / "assets").glob("*.css"))
joined = "".join(p.read_text(encoding="utf-8", errors="ignore") for p in css_files)
ok = "--font-sans" in joined
print(f"version={version} css={len(css_files)} font_var={'ok' if ok else 'MISSING'}")
if not ok:
    print("警告：dist 中未找到 --font-sans，可能是旧构建产物", file=sys.stderr)
