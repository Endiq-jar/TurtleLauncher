#!/usr/bin/env python3
"""Guard theme foreground contrast for launcher and Miuix surfaces."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
manager = (ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/context/LauncherThemeManager.kt").read_text()
miuix = (ROOT / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/ui/miuix/MiuixTheme.kt").read_text()

pattern = re.compile(
    r'Preset\("([^"]+)",\s*"[^"]+",\s*color\("(#[0-9A-Fa-f]{6})"\),\s*'
    r'color\("(#[0-9A-Fa-f]{6})"\),\s*color\("(#[0-9A-Fa-f]{6})"\),\s*'
    r'color\("(#[0-9A-Fa-f]{6})"\),\s*Motif\.\w+(?:,\s*light\s*=\s*true)?\)'
)
presets = pattern.findall(manager)
assert len(presets) == 13, f"Expected 13 themes, found {len(presets)}"


def rgb(hex_color):
    return tuple(int(hex_color[index:index + 2], 16) for index in (1, 3, 5))


def blend(first, second, amount):
    return tuple(int(a * (1 - amount) + b * amount) for a, b in zip(first, second))


def soften(source, amount):
    gray = int(source[0] * .2126 + source[1] * .7152 + source[2] * .0722)
    return blend(source, (gray, gray, gray), amount)


def luminance(color):
    channels = [channel / 255 for channel in color]
    channels = [channel / 12.92 if channel <= .04045 else ((channel + .055) / 1.055) ** 2.4 for channel in channels]
    return sum(channel * weight for channel, weight in zip(channels, (.2126, .7152, .0722)))


def contrast(first, second):
    high, low = sorted((luminance(first), luminance(second)), reverse=True)
    return (high + .05) / (low + .05)


black, white = (0, 0, 0), (255, 255, 255)
for key, raw_top_hex, raw_bottom_hex, raw_accent_hex, raw_highlight_hex in presets:
    raw_top, raw_bottom = rgb(raw_top_hex), rgb(raw_bottom_hex)
    if key == "light":
        top = blend(raw_top, rgb("#E8ECE9"), .12)
        bottom = blend(raw_bottom, rgb("#D8DEDB"), .12)
    else:
        top = blend(raw_top, rgb("#333940"), .58)
        bottom = blend(raw_bottom, rgb("#383E45"), .46)
    accent = soften(rgb(raw_accent_hex), .34)
    highlight = soften(rgb(raw_highlight_hex), .38)
    surface = blend(top, bottom, .48)
    elevated = blend(top, bottom, .70)
    accent_variant = blend(accent, top, .22)

    # Runtime uses WCAG relative luminance to choose whichever of black/white reads best.
    assert max(contrast(black, accent), contrast(white, accent)) >= 4.5, key
    assert max(contrast(black, accent_variant), contrast(white, accent_variant)) >= 4.5, key
    assert max(contrast(black, highlight), contrast(white, highlight)) >= 4.5, key

    muted = rgb("#59666D") if key == "light" else rgb("#AEB8C1")
    assert contrast(muted, elevated) >= 4.5, f"{key}: muted text on elevated surface is below 4.5:1"

assert "val onAccent: Int get() = readableForeground(accent)" in manager
assert "internal fun readableForeground(background: Int)" in manager
assert "contrastRatio(Color.BLACK, background) >= contrastRatio(Color.WHITE, background)" in manager
assert "onPrimaryVariant = com.endiq.turtlelauncher.context.LauncherThemeManager.readableForeground(accentVariant)" in miuix
assert "onSecondary = com.endiq.turtlelauncher.context.LauncherThemeManager.readableForeground(theme.highlight)" in miuix
assert "onSurfaceSecondary = muted" in miuix
assert "onSurfaceVariantSummary = muted" in miuix
assert "onSurfaceVariantActions = muted" in miuix
print("All 13 theme palettes meet 4.5:1 contrast for text on accent, highlight, variant, and muted surfaces.")
