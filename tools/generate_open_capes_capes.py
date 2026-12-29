#!/usr/bin/env python3
"""Bundle the MIT-licensed Open Capes animated designs as Minecraft and HD frames.

Source GIFs and their license are in tools/open_capes_sources/. Requires Pillow.
"""
from __future__ import annotations

import io
import zipfile
from dataclasses import dataclass
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "TurtleLauncher/src/main/assets"
SOURCE_DIR = ROOT / "tools/open_capes_sources/capes"
CAPE_ARCHIVE = ASSETS / "bundled_capes.zip"
BADGE_ARCHIVE = ASSETS / "badges.zip"
MASTER = ASSETS / "ani1_cape_hd.png"
FRAME_FPS = (1, 2, 4, 6, 8, 12, 16, 20)


@dataclass(frozen=True)
class CapeSource:
    cape_id: str
    source_name: str


SOURCES = (
    CapeSource("ani1", "aurora"),
    CapeSource("open_crystal", "crystal"),
    CapeSource("open_ember_runes", "ember_runes"),
    CapeSource("open_emblem_pulse", "emblem_pulse"),
    CapeSource("open_fire", "fire"),
    CapeSource("open_galaxy", "galaxy"),
    CapeSource("open_gradient_flow", "gradient_flow"),
    CapeSource("open_matrix", "matrix"),
    CapeSource("open_neon_edge", "neon_edge"),
    CapeSource("open_ocean", "ocean"),
    CapeSource("open_portal", "portal"),
    CapeSource("open_rainbow", "rainbow"),
    CapeSource("open_sakura", "sakura"),
    CapeSource("open_storm", "storm"),
)


def png_bytes(image: Image.Image) -> bytes:
    stream = io.BytesIO()
    image.save(stream, format="PNG", optimize=True)
    return stream.getvalue()


def read_gif(path: Path) -> tuple[list[Image.Image], int]:
    gif = Image.open(path)
    if gif.size not in ((20, 32), (40, 64)):
        raise ValueError(f"{path.name}: expected an Open Capes 20x32 or 40x64 GIF, got {gif.size}")
    frames: list[Image.Image] = []
    durations: list[int] = []
    for index in range(gif.n_frames):
        gif.seek(index)
        frames.append(gif.convert("RGBA").copy())
        durations.append(max(1, int(gif.info.get("duration", 80))))
    if not frames or len(frames) > 64:
        raise ValueError(f"{path.name}: Open Capes supports 1–64 frames, got {len(frames)}")
    original_fps = 1000 / (sum(durations) / len(durations))
    fps = min(FRAME_FPS, key=lambda option: abs(option - original_fps))
    return frames, fps


def standard_atlas(frame: Image.Image) -> Image.Image:
    """Downsample the upstream cape art onto vanilla's 10x16 front UV island."""
    face = frame.resize((10, 16), Image.Resampling.LANCZOS)
    atlas = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    atlas.alpha_composite(face, (1, 1))
    face.close()
    return atlas


def hd_preview(frame: Image.Image) -> Image.Image:
    """Upscale original artwork without changing its portrait aspect or pixel character."""
    enlarged = frame.resize((600, 960), Image.Resampling.NEAREST)
    canvas = Image.new("RGBA", (1024, 1024), (0, 0, 0, 0))
    canvas.alpha_composite(enlarged, ((1024 - 600) // 2, (1024 - 960) // 2))
    enlarged.close()
    return canvas


def high_res_strip(frames: list[Image.Image]) -> Image.Image:
    width, height = frames[0].size
    strip = Image.new("RGBA", (width, height * len(frames)), (0, 0, 0, 0))
    for index, frame in enumerate(frames):
        strip.alpha_composite(frame, (0, index * height))
    return strip


def is_generated_cape_asset(name: str) -> bool:
    for spec in SOURCES:
        cape_id = spec.cape_id
        if (
            name == f"{cape_id}.png"
            or (name.startswith(f"{cape_id}_frame") and name.endswith(".png"))
            or name.startswith(f"hd_{cape_id}_")
            or name == f"open_hq_{cape_id}.png"
        ):
            return True
    return name in {"ani1_hd.png", "OPEN_CAPES_LICENSE.txt"}


def main() -> None:
    outputs: dict[str, bytes] = {
        "OPEN_CAPES_LICENSE.txt": (SOURCE_DIR.parent / "LICENSE").read_bytes(),
    }
    fps_by_id: dict[str, int] = {}
    badge_source: Image.Image | None = None
    for spec in SOURCES:
        gif_path = SOURCE_DIR / f"{spec.source_name}.gif"
        frames, fps = read_gif(gif_path)
        fps_by_id[spec.cape_id] = fps
        outputs[f"{spec.cape_id}.png"] = png_bytes(standard_atlas(frames[0]))
        for index, frame in enumerate(frames):
            suffix = "" if index == 0 else f"_frame{index}"
            outputs[f"{spec.cape_id}{suffix}.png"] = png_bytes(standard_atlas(frame))
            outputs[f"hd_{spec.cape_id}_{index:02d}.png"] = png_bytes(hd_preview(frame))
        outputs[f"open_hq_{spec.cape_id}.png"] = png_bytes(high_res_strip(frames))
        if spec.cape_id == "ani1":
            first_hd = hd_preview(frames[0])
            first_hd.save(MASTER, optimize=True)
            outputs["ani1_hd.png"] = png_bytes(first_hd)
            first_hd.close()
            badge = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
            icon = frames[0].resize((160, 256), Image.Resampling.NEAREST)
            badge.alpha_composite(icon, (48, 0))
            badge_source = badge
            icon.close()
        for frame in frames:
            frame.close()
        print(f"{spec.cape_id}: {len(frames)} frames at {fps} fps from {gif_path.name}")

    temp_archive = CAPE_ARCHIVE.with_suffix(".open-capes.tmp.zip")
    with zipfile.ZipFile(CAPE_ARCHIVE) as original, zipfile.ZipFile(
        temp_archive, "w", zipfile.ZIP_DEFLATED, compresslevel=9
    ) as out:
        for name in original.namelist():
            if is_generated_cape_asset(name):
                continue
            out.writestr(name, original.read(name))
        for name, payload in outputs.items():
            out.writestr(name, payload)
    temp_archive.replace(CAPE_ARCHIVE)

    if badge_source is not None:
        temp_badges = BADGE_ARCHIVE.with_suffix(".open-capes.tmp.zip")
        with zipfile.ZipFile(BADGE_ARCHIVE) as original, zipfile.ZipFile(
            temp_badges, "w", zipfile.ZIP_DEFLATED, compresslevel=9
        ) as out:
            for name in original.namelist():
                if name == "ani1.png":
                    continue
                out.writestr(name, original.read(name))
            out.writestr("ani1.png", png_bytes(badge_source))
        temp_badges.replace(BADGE_ARCHIVE)
        badge_source.close()

    print(f"Wrote {len(SOURCES)} licensed animated capes; game textures use 64x32 atlases.")
    print(f"Open Capes original-size frame strips use FPS values: {fps_by_id}")


if __name__ == "__main__":
    main()
