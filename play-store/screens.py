"""Картинки для магазина из скриншотов эмулятора: python play-store/screens.py <папка со скриншотами> <куда>.

Скриншоты — 1080×2400, по одному на строку SCREENS, в том же порядке, что и имена файлов. Как их снять — docs/RELEASE.md.
Выходят картинки 1080×1920: подпись, под ней — экран без строки состояния. Нужен Pillow.
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H, TOP, STATUS = 1080, 1920, 250, 74
SCREENS = [  # имя, подпись, фон
    ("farm", "Ферма, на которой\nучат японский", "#CDE9A8"),
    ("lesson", "Уроки, где можно\nспросить учителя", "#FFE3B0"),
    ("school", "Весь путь к N5\nперед глазами", "#FFD9A8"),
    ("kanji", "Кандзи: порядок черт\nи подсказка к каждому", "#D9CDEE"),
    ("words", "Слова складываются\nиз слогов", "#FBC9D6"),
    ("orders", "Урожай уезжает\nв город", "#BFE3C6"),
    ("friends", "Помогайте соседям\nи дружите с ними", "#FFD3DC"),
    ("reader", "Рассказы с переводом\nпо нажатию", "#FBE3B8"),
]
FONT = Path(__file__).parent.parent / "app/src/main/res/font/mplus_rounded_800.ttf"


def picture(shot: Path, text: str, back: str) -> Image.Image:
    out = Image.new("RGB", (W, H), back)
    screen = Image.open(shot).convert("RGB")
    k = screen.width / 1080
    screen = screen.crop((0, round(STATUS * k), screen.width, screen.height))
    h = H - TOP - 60
    w = round(screen.width * h / screen.height)
    screen = screen.resize((w, h), Image.LANCZOS)
    x = (W - w) // 2
    shade = Image.new("L", (W, H), 0)
    ImageDraw.Draw(shade).rounded_rectangle((x - 10, TOP + 6, x + w + 10, TOP + h + 26), 58, fill=70)
    out.paste(Image.new("RGB", (W, H), "#4A3B4F"), (0, 0), shade.filter(ImageFilter.GaussianBlur(16)))
    ImageDraw.Draw(out).rounded_rectangle((x - 10, TOP - 10, x + w + 10, TOP + h + 10), 58, fill="white")
    mask = Image.new("L", (w * 2, h * 2), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w * 2, h * 2), 96, fill=255)
    out.paste(screen, (x, TOP), mask.resize((w, h), Image.LANCZOS))
    ImageDraw.Draw(out).multiline_text((W / 2, TOP / 2 - 6), text, "#4A3B4F", ImageFont.truetype(str(FONT), 72), "mm", 14, "center")
    return out


if __name__ == "__main__":
    shots, to = sorted(Path(sys.argv[1]).glob("*.png")), Path(sys.argv[2])
    if len(shots) != len(SCREENS):
        sys.exit(f"нужно скриншотов: {len(SCREENS)}, а в папке {len(shots)}")
    to.mkdir(parents=True, exist_ok=True)
    for i, (shot, (name, text, back)) in enumerate(zip(shots, SCREENS), 1):
        picture(shot, text, back).save(to / f"screen-{i}-{name}.png", optimize=True)
        print(shot.name, "->", f"screen-{i}-{name}.png")
