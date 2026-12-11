"""把站酷快乐体裁成只含界面用到的字，放进 app/assets/kuaile.ttf。

在 GitHub Actions 上跑：下载 Google Fonts 仓库里的 ZCOOL KuaiLe（SIL OFL 1.1，可商用），
扫一遍 Java 源码里出现的所有汉字和符号，只保留这些字，体积从几 MB 降到几十 KB。
"""
import pathlib
import re
import sys
import urllib.request

from fontTools import subset

ROOT = pathlib.Path(__file__).resolve().parent.parent
BASE = "https://raw.githubusercontent.com/google/fonts/main/ofl/zcoolkuaile/"
assets = ROOT / "app" / "assets"
assets.mkdir(parents=True, exist_ok=True)
full = ROOT / "build-font.ttf"

urllib.request.urlretrieve(BASE + "ZCOOLKuaiLe-Regular.ttf", full)
urllib.request.urlretrieve(BASE + "OFL.txt", assets / "kuaile-OFL.txt")

chars = set("0123456789 ")
for f in (ROOT / "app" / "src").rglob("*.java"):
    for s in re.findall(r'"([^"\\]*(?:\\.[^"\\]*)*)"', f.read_text(encoding="utf-8")):
        chars.update(c for c in s if ord(c) > 0x2E80)
text = "".join(sorted(chars))
print(f"保留 {len(text)} 个字符")

opts = subset.Options()
opts.layout_features = ["*"]
font = subset.load_font(str(full), opts)
sub = subset.Subsetter(opts)
sub.populate(text=text)
sub.subset(font)
subset.save_font(font, str(assets / "kuaile.ttf"), opts)
full.unlink()
print("字体大小", (assets / "kuaile.ttf").stat().st_size, "字节")
sys.exit(0)
