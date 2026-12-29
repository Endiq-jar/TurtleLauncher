#!/usr/bin/env python3
"""Keep the lightweight, skippable launcher opening experience wired and bounded."""
from pathlib import Path
import wave

root = Path(__file__).resolve().parents[1]
main = root / "TurtleLauncher/src/main"
launcher = (main / "java/net/endiq/launcher/LauncherActivity.java").read_text()
intro = (main / "java/com/endiq/turtlelauncher/ui/activity/StartupIntroOverlay.kt").read_text()
sound = main / "res/raw/startup_chime.wav"
strings = (main / "res/values/strings.xml").read_text()

assert "new StartupIntroOverlay(this, binding.getRoot()).show()" in launcher
assert "savedInstanceState == null" in launcher
assert "overlay.postDelayed(timeout, INTRO_DURATION_MS)" in intro
assert "const val INTRO_DURATION_MS = 1_450L" in intro
assert "setOnClickListener { dismiss() }" in intro
assert "KEY_SOUND" in intro and "SoundPool" in intro and "R.raw.startup_chime" in intro
assert "activity.lifecycle.addObserver(this)" in intro and "override fun onStop" in intro
assert "R.string.startup_intro_sound_on" in intro and "R.string.startup_intro_sound_off" in intro
for key in (
    "startup_intro_title", "startup_intro_tagline", "startup_intro_skip",
    "startup_intro_sound_on", "startup_intro_sound_off", "startup_intro_accessibility",
):
    assert f'name="{key}"' in strings, f"missing string: {key}"

with wave.open(str(sound), "rb") as audio:
    assert audio.getnchannels() == 1 and audio.getsampwidth() == 2
    assert audio.getframerate() == 22050
    assert 0.3 <= audio.getnframes() / audio.getframerate() <= 0.8
assert sound.stat().st_size < 40_000, "intro sound should stay tiny"
print("Startup intro checks passed: skippable 1.45s native animation, remembered sound toggle, tiny WAV")
