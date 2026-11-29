"""Compare JPEGs produced by the Android and iOS table save renderers."""

import argparse
import base64
import hashlib
import re
from io import BytesIO
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageStat

CASES = ("plain-text", "merged-grid", "merged-rotated-text",
         "text-fit-short", "text-fit-medium", "text-fit-long", "text-fit-explicit-break")
SIZE = (240, 320)
RECORD = re.compile(r"DZLOG_RENDER_PARITY ([a-z-]+) (\d+)/(\d+) ([A-Za-z0-9+/]+={0,2})")


def read_outputs(path):
    chunks = {}
    for name, index, total, payload in RECORD.findall(path.read_text(encoding="utf-8")):
        index, total = int(index), int(total)
        size, parts = chunks.setdefault(name, (total, {}))
        if size != total or not 1 <= index <= total or parts.setdefault(index, payload) != payload:
            raise ValueError(f"{path}: conflicting records for {name}.")
    expected = {"source", *CASES}
    if chunks.keys() != expected:
        raise ValueError(f"{path}: expected {sorted(expected)}, found {sorted(chunks)}.")
    images = {}
    for name, (total, parts) in chunks.items():
        if len(parts) != total:
            raise ValueError(f"{path}: missing chunks for {name}.")
        images[name] = base64.b64decode("".join(parts[n] for n in range(1, total + 1)), validate=True)
    return images


def decode(jpeg, name):
    with Image.open(BytesIO(jpeg)) as image:
        if image.format != "JPEG" or image.size != SIZE:
            raise ValueError(f"{name}: expected a {SIZE[0]} × {SIZE[1]} JPEG.")
        return image.convert("RGB")


def merged_grid_contrasts(image):
    luminance = image.convert("L")
    # This fixture has one opaque white table and a darker frame.
    bounds = luminance.point(lambda value: 255 if value >= 235 else 0).getbbox()
    if bounds is None:
        raise ValueError("merged-grid: white table background is missing.")
    x0, y0, x1, y1 = bounds
    if x1 - x0 < 18 or y1 - y0 < 8:
        raise ValueError("merged-grid: white table is too small to measure.")
    separators = [round(x0 + (x1 - x0) * fraction) for fraction in (1 / 3, 2 / 3)]
    row_centers = [round(y0 + (y1 - y0) * fraction) for fraction in (1 / 4, 3 / 4)]
    return tuple(tuple(255 - min(luminance.getpixel((x + dx, y)) for dx in range(-2, 3))
                       for x in separators) for y in row_centers)


def validate_merged_grid(platform, image):
    upper, lower = merged_grid_contrasts(image)
    # Allow JPEG artifacts, but fail if the exact dividers covered by either
    # merged cell come back, or if an exposed divider stops being visible.
    if max(upper[0], lower[1]) > 20 or min(upper[1], lower[0]) < 45:
        raise ValueError(f"{platform}: unexpected merged grid contrast {upper}, {lower}.")
    return upper, lower


def table_bounds_vs_source(source, result):
    # Measure painted content against the same source, not against another
    # platform's JPEG encoder. Ignore low-contrast compression noise.
    bounds = ImageChops.difference(source, result).convert("L").point(
        lambda value: 255 if value >= 28 else 0
    ).getbbox()
    if bounds is None:
        raise ValueError("No painted table bounds found.")
    return bounds


def validate_table_placement(name, source, android, ios):
    reference = table_bounds_vs_source(source, android)
    actual = table_bounds_vs_source(source, ios)
    offsets = tuple(b - a for a, b in zip(reference, actual))
    # Diagnostic fixture at 240 x 320 only: existing rotation differs by
    # up to 5 px. Guard against a placement regression, not exact pixels.
    if max(abs(offset) for offset in offsets) > 6:
        raise ValueError(f"{name}: iOS table edge offsets exceed 6 px: {offsets}.")
    return offsets


def compare(android_log, ios_log, output):
    android, ios = read_outputs(android_log), read_outputs(ios_log)
    if android["source"] != ios["source"]:
        raise ValueError("Input JPEG bytes differ between Android and iOS.")
    source = decode(android["source"], "source")
    gap, header = 12, 42
    width, height = SIZE
    board = Image.new("RGB", (3 * (width + gap) + gap, len(CASES) * (height + header + gap) + gap),
                      "#edf0f3")
    labels = ImageDraw.Draw(board)
    failures = []
    summary = [f"Source SHA-256: {hashlib.sha256(android['source']).hexdigest()}"]
    for index, name in enumerate(CASES):
        left, right = decode(android[name], f"Android {name}"), decode(ios[name], f"iOS {name}")
        for platform, result in (("Android", left), ("iOS", right)):
            if max(high for _, high in ImageChops.difference(source, result).getextrema()) <= 24:
                raise ValueError(f"{platform} {name}: no significant change from the source.")
        diff = ImageChops.difference(left, right)
        amplified = diff.point([min(255, value * 4) for value in range(256)] * 3)
        y = gap + index * (height + header + gap)
        labels.text((gap, y), name, fill="#243141")
        for column, (title, image) in enumerate(
            (("Android", left), ("iOS", right), ("Absolute RGB difference x4", amplified))
        ):
            x = gap + column * (width + gap)
            labels.text((x, y + 19), title, fill="#46536a")
            board.paste(image, (x, y + header))
        mean = sum(ImageStat.Stat(diff).mean) / 3
        summary.append(f"{name}: mean absolute RGB difference {mean:.3f} / 255")
        try:
            offsets = validate_table_placement(name, source, left, right)
            summary.append(f"  iOS table edge offsets (left, top, right, bottom): {offsets} px")
        except ValueError as exc:
            failures.append(str(exc))
            summary.append(f"  FAIL: {exc}")
        if name == "merged-grid":
            for platform, result in (("Android", left), ("iOS", right)):
                try:
                    upper, lower = validate_merged_grid(platform, result)
                    summary.append(f"  {platform} internal line contrast (left, right): "
                                   f"upper {upper}, lower {lower}")
                except ValueError as exc:
                    failures.append(str(exc))
                    summary.append(f"  FAIL: {exc}")

    output.mkdir(parents=True, exist_ok=True)
    for platform, records in (("android", android), ("ios", ios)):
        for name in CASES:
            (output / f"{platform}-{name}.jpg").write_bytes(records[name])
    (output / "source.jpg").write_bytes(android["source"])
    board.save(output / "comparison.png")
    (output / "summary.txt").write_text("\n".join(summary) + "\n", encoding="utf-8")
    print("\n".join(summary))
    if failures:
        raise ValueError("; ".join(failures))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("android_log", type=Path)
    parser.add_argument("ios_log", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    try:
        compare(args.android_log, args.ios_log, args.output)
    except (OSError, ValueError) as exc:
        parser.exit(1, f"{exc}\n")


if __name__ == "__main__":
    main()
