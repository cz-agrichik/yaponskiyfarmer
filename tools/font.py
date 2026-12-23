"""Вырезает шрифт приложения из полного M PLUS Rounded 1c: всё, что в нём уже есть, и все кандзи из текстов игры.
Нужен, когда в текстах появились новые кандзи: без них телефон подставит свой шрифт, а при русском языке это могут быть китайские начертания.
Полный шрифт (MPLUSRounded1c-Medium.ttf и -ExtraBold.ttf): https://github.com/google/fonts/tree/main/ofl/mplusrounded1c
Запуск из папки проекта:  pip install fonttools  и  python tools/font.py <папка с полным шрифтом>"""
import pathlib, sys
from fontTools import subset
from fontTools.ttLib import TTFont

root = pathlib.Path(__file__).resolve().parent.parent
texts = [p for d in ("core/src/main", "app/src/main/java") for p in (root / d).rglob("*") if p.suffix in (".txt", ".csv", ".kt")]
han = {c for p in texts for c in p.read_text(encoding="utf8") if "\u4e00" <= c <= "\u9fff" or c == "々"} - {"龯"}  # 龯 — граница диапазона в коде
for full, small in (("Medium", 500), ("ExtraBold", 800)):
    out = root / f"app/src/main/res/font/mplus_rounded_{small}.ttf"
    font = TTFont(pathlib.Path(sys.argv[1]) / f"MPLUSRounded1c-{full}.ttf")
    options = subset.Options(layout_features=["*"], name_IDs=["*"], notdef_outline=True, hinting=False)
    cut = subset.Subsetter(options)
    cut.populate(unicodes=set(TTFont(out).getBestCmap()) | {ord(c) for c in han})
    cut.subset(font)
    font.save(out)
    print(out.name, len(TTFont(out).getBestCmap()), "знаков,", out.stat().st_size // 1024, "КБ")
