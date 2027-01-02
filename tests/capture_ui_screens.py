#!/usr/bin/env python3
"""Capture the launcher destinations that the emulator probe can navigate without credentials."""
from __future__ import annotations

import re
import struct
import subprocess
import sys
import time
import traceback
import xml.etree.ElementTree as ET
from pathlib import Path

OUTPUT = Path(sys.argv[1] if len(sys.argv) > 1 else "probe-screenshots")
APP_ID = sys.argv[2] if len(sys.argv) > 2 else "app.endiq.turtlelauncher.debug"
OUTPUT.mkdir(parents=True, exist_ok=True)

# Per-screen navigation failures collected during traversal. Missing screens are
# reported in navigation-result.txt but do not abort the remaining captures.
FAILURES: list[str] = []

# Destinations reachable from the portrait home top bar (dest home layout).
# The wide-layout sidebar entries are captured in capture_landscape_screens().
HOME_SCREENS = (
    ("downloads", "top_bar_download_button"),
    ("account", "top_bar_account_button"),
    ("settings-hub", "top_bar_settings_button"),
)

# Each card in SettingsFragment opens a dedicated settings screen.
SETTINGS_SCREENS = (
    ("settings-launcher", "launcher_settings_row"),
    ("settings-account", "account_settings_row"),
    ("settings-shizuku", "shizuku_settings_row"),
    ("settings-discord", "discord_settings_row"),
    ("settings-video", "video_settings_row"),
    ("settings-game", "game_settings_row"),
    ("settings-java", "java_settings_row"),
    ("settings-hud", "hud_settings_row"),
    ("settings-controls", "controls_settings_row"),
    ("settings-mouse-keyboard", "mouse_keyboard_settings_row"),
    ("settings-optimization", "optimization_settings_row"),
    ("settings-phone", "phone_settings_row"),
    ("settings-accessibility", "accessibility_settings_row"),
    ("settings-recording", "recording_settings_row"),
    ("settings-emotes", "emotes_settings_row"),
    ("settings-experimental", "experimental_settings_row"),
    ("settings-about", "about_settings_row"),
)


def adb(*args: str, check: bool = True) -> subprocess.CompletedProcess[str]:
    result = subprocess.run(["adb", *args], text=True, capture_output=True, timeout=20)
    if check and result.returncode:
        raise RuntimeError(f"adb {' '.join(args)} failed ({result.returncode}): {result.stderr.strip()}")
    return result


def screen_size() -> tuple[int, int]:
    # `wm size` reports the physical portrait dimensions even when the launcher has
    # requested landscape. Read the actual rotated framebuffer dimensions instead.
    result = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=20)
    if result.returncode == 0 and result.stdout[:8] == b"\x89PNG\r\n\x1a\n" and len(result.stdout) >= 24:
        return struct.unpack(">II", result.stdout[16:24])
    output = adb("shell", "wm", "size").stdout
    matches = re.findall(r"(\d+)x(\d+)", output)
    if not matches:
        raise RuntimeError(f"Could not determine emulator size: {output}")
    return tuple(map(int, matches[-1]))

def capture(name: str) -> None:
    path = OUTPUT / f"{name}.png"
    with path.open("wb") as image:
        result = subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=image, stderr=subprocess.PIPE, timeout=20)
    if result.returncode or not path.is_file() or path.stat().st_size < 1024:
        raise RuntimeError(f"Screenshot capture failed for {name}: {result.stderr.decode(errors='replace')}")
    manifest = OUTPUT / "navigation-result.txt"
    previous = manifest.read_text() if manifest.exists() else "Screenshot capture started.\n"
    manifest.write_text(previous + f"captured: {path.name} ({path.stat().st_size} bytes)\n")
    print(f"Captured {path}")


def hierarchy() -> ET.Element:
    last_output = ""
    for attempt in range(3):
        dump = adb("shell", "uiautomator", "dump", "--compressed", "/sdcard/probe-window.xml", check=False)
        result = adb("shell", "cat", "/sdcard/probe-window.xml", check=False)
        last_output = f"dump stdout={dump.stdout[:200]!r} stderr={dump.stderr[:200]!r}; xml={result.stdout[:500]!r}"
        try:
            return ET.fromstring(result.stdout)
        except ET.ParseError:
            if attempt < 2:
                time.sleep(.6)
    raise RuntimeError(f"Could not parse UI hierarchy after retries: {last_output}")


def find_node(resource_id: str) -> tuple[dict[str, str], tuple[int, int, int, int] | None] | None:
    first_match: tuple[dict[str, str], tuple[int, int, int, int] | None] | None = None
    for node in hierarchy().iter("node"):
        full_id = node.attrib.get("resource-id", "")
        if full_id.endswith(f":id/{resource_id}"):
            match = re.fullmatch(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", node.attrib.get("bounds", ""))
            bounds = tuple(map(int, match.groups())) if match else None
            candidate = (node.attrib, bounds)
            if first_match is None:
                first_match = candidate
            # Android can expose hidden duplicate IDs before the actual visible view.
            # Prefer a non-empty hit target so navigation doesn't get stuck on that copy.
            if bounds and bounds[2] > bounds[0] and bounds[3] > bounds[1]:
                return candidate
    return first_match


def find_bounds(resource_id: str) -> tuple[int, int, int, int] | None:
    node = find_node(resource_id)
    return node[1] if node else None


def recover_system_anr() -> bool:
    """Dismiss a disposable-AVD system ANR without abandoning the launcher under test."""
    title_node = find_node("alertTitle")
    title = title_node[0].get("text", "").lower() if title_node else ""
    wait_node = find_node("aerr_wait")
    wait_bounds = wait_node[1] if wait_node else None
    if not wait_bounds:
        return False

    def tap(bounds: tuple[int, int, int, int]) -> None:
        left, top, right, bottom = bounds
        adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))

    # Google Setup and Pixel Launcher can wedge during hosted AVD boot and keep re-presenting
    # their ANR sheets, so tapping Wait/Close is not enough. Stop only the identified system
    # helper on this disposable emulator, then put the launcher-under-test back in foreground.
    system_package = None
    if "com.google.android.googlesdksetup" in title:
        system_package = "com.google.android.googlesdksetup"
    elif "pixel launcher" in title:
        system_package = "com.google.android.apps.nexuslauncher"
    if system_package:
        adb("shell", "am", "force-stop", system_package, check=False)
        print(f"Force-stopped wedged {system_package} on the disposable emulator")
        time.sleep(1)
        adb("shell", "am", "start", "-W", "-n", f"{APP_ID}/app.endiq.turtlelauncher.LauncherActivity", check=False)
        time.sleep(1.5)
        return True

    tap(wait_bounds)
    print("Tapped Wait on the emulator system ANR dialog")
    time.sleep(2)
    if find_node("aerr_wait") is None:
        return True

    # The AVD home process can stay wedged even after Wait. Close only that system app,
    # then explicitly bring the launcher under test back to the foreground.
    close_node = find_node("aerr_close")
    close_bounds = close_node[1] if close_node else None
    if close_bounds:
        tap(close_bounds)
        print("Closed the wedged Pixel Launcher system app")
    adb("shell", "am", "start", "-W", "-n", f"{APP_ID}/app.endiq.turtlelauncher.LauncherActivity", check=False)
    time.sleep(1.5)
    return True


def tap_resource(resource_id: str, *, scroll_x: float) -> None:
    attempts: list[str] = []
    for attempt in range(8):
        # The app can rotate after startup. Hierarchy coordinates and input coordinates must
        # use the same live framebuffer dimensions, not dimensions captured before rotation.
        width, height = screen_size()
        node = find_node(resource_id)
        bounds = node[1] if node else None
        attempts.append(f"{width}x{height} bounds={node[0].get('bounds') if node else None}")
        if bounds:
            left, top, right, bottom = bounds
            raw_top = top
            # Tap the visible intersection when a card is partially clipped by a rotated pane.
            left, top = max(0, left), max(0, top)
            right, bottom = min(width, right), min(height, bottom)
            if right > left and bottom > top:
                x, y = (left + right) // 2, (top + bottom) // 2
                adb("shell", "input", "tap", str(x), str(y))
                time.sleep(1.4)
                return
            # A row below the viewport becomes visible after scrolling content upward.
                direction = "down" if raw_top < 0 else "up"
        else:
            if recover_system_anr():
                continue
            direction = "up"
        x = max(1, min(width - 2, int(width * scroll_x)))
        if direction == "up":
            adb("shell", "input", "swipe", str(x), str(int(height * .80)), str(x), str(int(height * .36)), "450")
        else:
            adb("shell", "input", "swipe", str(x), str(int(height * .30)), str(x), str(int(height * .78)), "450")
        time.sleep(.5)
    # A row can become present on the final scroll after the last loop lookup, especially
    # while the settings grid is completing its layout animation. Re-read and make one final
    # hit-test before reporting a missing view.
    width, height = screen_size()
    final_node = find_node(resource_id)
    final_bounds = final_node[1] if final_node else None
    if final_bounds:
        left, top, right, bottom = final_bounds
        left, top = max(0, left), max(0, top)
        right, bottom = min(width, right), min(height, bottom)
        if right > left and bottom > top:
            adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
            time.sleep(1.4)
            return

    visible = [
        f"{node.attrib.get('resource-id', '')}:{node.attrib.get('text', '')[:48]}:{node.attrib.get('bounds', '')}"
        for node in hierarchy().iter("node")
        if node.attrib.get("resource-id")
    ]
    raise RuntimeError(
        f"Could not find a visible, tappable view with id {resource_id}; "
        f"attempt dimensions/bounds={attempts}; visible resource nodes={visible[:100]}"
    )


def wait_for_launcher() -> None:
    """Reach the home UI without running the optional runtime install wizard."""
    main_activity_requested = False
    for _ in range(30):
        activities = adb("shell", "dumpsys", "activity", "activities").stdout
        foreground_lines = [
            line for line in activities.splitlines()
            if re.search(r"mResumedActivity|topResumedActivity", line)
        ]
        if any("app.endiq.turtlelauncher.LauncherActivity" in line for line in foreground_lines):
            time.sleep(2)
            print("LauncherActivity is foreground; starting screen traversal")
            return
        startup_is_blocking = any(
            "SplashActivity" in line or "app.endiq.turtlelauncher.MissingStorageActivity" in line
            for line in foreground_lines
        )
        if startup_is_blocking and not main_activity_requested:
            # Do not invoke the first-run installer: it may unpack/delete large runtime folders.
            # The emulator probe only needs the app's navigation UI, so enter LauncherActivity
            # directly after allowing SplashActivity to initialize the application process.
            result = adb("shell", "am", "start", "-W", "-n", f"{APP_ID}/app.endiq.turtlelauncher.LauncherActivity", check=False)
            print(result.stdout.strip())
            main_activity_requested = True
        time.sleep(2)
    capture("startup-blocked")
    raise RuntimeError("LauncherActivity did not reach the foreground after safe startup fallback")


def dismiss_immersive_cling() -> None:
    """Dismiss Android's first-use fullscreen education overlay if the AVD presents it."""
    node = None
    for _ in range(10):
        candidate = find_node("ok")
        if candidate and "got it" in candidate[0].get("text", "").strip().lower():
            node = candidate
            break
        time.sleep(.5)
    if not node:
        return

    # Prefer the dialog's Back action (reliable across portrait/landscape coordinate spaces),
    # then click the actual button bounds if Android keeps the education sheet open.
    adb("shell", "input", "keyevent", "4")
    time.sleep(.8)
    node = find_node("ok")
    if not node or "got it" not in node[0].get("text", "").strip().lower():
        print("Dismissed Android immersive-mode first-use overlay with Back")
        return

    bounds = node[1]
    if not bounds:
        raise RuntimeError("Android immersive-mode overlay has no Got it button bounds")
    left, top, right, bottom = bounds
    x, y = (left + right) // 2, (top + bottom) // 2
    current_width, current_height = screen_size()
    if not (0 <= x < current_width and 0 <= y < current_height):
        raise RuntimeError(
            f"Got it button bounds {bounds} exceed current framebuffer {current_width}x{current_height}"
        )
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.2)
    node = find_node("ok")
    if node and "got it" in node[0].get("text", "").strip().lower():
        adb("shell", "input", "keyevent", "66")
        time.sleep(.8)
        node = find_node("ok")
    if node and "got it" in node[0].get("text", "").strip().lower():
        raise RuntimeError(f"Android immersive-mode overlay did not dismiss; button bounds were {bounds}")
    print(f"Dismissed Android immersive-mode first-use overlay (button bounds {bounds})")


def capture_home_version_dropdown() -> None:
    # Dest home selects the version via mc_version_spinner; the source layout
    # used a "version" card id. Try both, tap the selector itself (child labels
    # can report zero-sized bounds after rotation).
    last_exc: Exception | None = None
    for resource_id in ("mc_version_spinner", "version"):
        try:
            tap_resource(resource_id, scroll_x=.70)
        except RuntimeError as exc:
            last_exc = exc
            continue
        capture("home-version-dropdown")
        adb("shell", "input", "keyevent", "4")
        time.sleep(1.2)
        return
    capture("home-version-picker-missing")
    raise RuntimeError(f"version selector not found (mc_version_spinner/version): {last_exc}")


def ensure_home() -> None:
    """Return to the home screen (play_button visible) via back / launcher restart."""
    if find_node("play_button") is not None:
        return
    adb("shell", "input", "keyevent", "4", check=False)
    time.sleep(1.2)
    if find_node("play_button") is not None:
        return
    adb("shell", "am", "start", "-W", "-n", f"{APP_ID}/app.endiq.turtlelauncher.LauncherActivity", check=False)
    time.sleep(2)


def capture_home_screens() -> None:
    # Portrait home destinations from the top bar. settings-hub intentionally
    # stays open afterwards so capture_settings_pages continues from the hub;
    # the other screens navigate back home for the next tap.
    for name, resource_id in HOME_SCREENS:
        try:
            ensure_home()
            tap_resource(resource_id, scroll_x=.08)
            capture(name)
            if name != "settings-hub":
                adb("shell", "input", "keyevent", "4", check=False)
                time.sleep(1.2)
        except Exception as exc:  # keep traversing: one missing screen must not hide the rest
            FAILURES.append(f"{name}: {exc}")
            print(f"FAILED {name}: {exc}")


def search_settings_card(title: str) -> None:
    """Filter the settings hub before opening a card near the bottom of its scroll area.

    The emulator's ultra-wide landscape layout makes the last two cards easy to miss with
    coordinate swipes (the cards themselves can consume the gesture). The pinned search field
    exposes the exact card as a visible, tappable node instead.
    """
    tap_resource("search_input", scroll_x=.5)
    adb("shell", "input", "text", title.replace(" ", "%s"))
    time.sleep(.5)
    # Dismiss the soft keyboard without leaving Settings; the query remains active.
    adb("shell", "input", "keyevent", "4")
    time.sleep(.5)


def clear_settings_search() -> None:
    if find_node("search_clear_button") is not None:
        tap_resource("search_clear_button", scroll_x=.5)
        time.sleep(.3)


def capture_settings_pages() -> None:
    # The hub is normally already open (capture_home_screens leaves it there).
    # If a previous screen closed it, re-enter via top bar / sidebar.
    if find_bounds("launcher_settings_row") is None:
        ensure_home()
        entered = False
        for entry_id in ("top_bar_settings_button", "sidebar_settings_button"):
            try:
                tap_resource(entry_id, scroll_x=.08)
                entered = True
                break
            except Exception as exc:
                print(f"Settings entry via {entry_id} failed: {exc}")
        if not entered:
            FAILURES.append("settings-hub-entry: could not open settings hub")
            print("FAILED settings-hub-entry: could not open settings hub")
            return
    search_titles = {
        # These rows can be clipped below the viewport on the hosted ultra-wide AVD.
        "settings-emotes": "Emotes",
        "settings-experimental": "Advanced Settings",
        "settings-about": "About",
    }
    for name, resource_id in SETTINGS_SCREENS:
        search_title = search_titles.get(name)
        try:
            if search_title:
                search_settings_card(search_title)
            # Swipe in the outer right margin of the NestedScrollView; card surfaces consume
            # vertical gestures and the narrow inter-column gutter is too easy to miss on AVD.
            tap_resource(resource_id, scroll_x=.99)
            capture(name)
        except Exception as exc:  # record and recover to the hub, then continue with the next card
            FAILURES.append(f"{name}: {exc}")
            print(f"FAILED {name}: {exc}")
            adb("shell", "input", "keyevent", "4", check=False)
            time.sleep(1.2)
            if find_bounds("launcher_settings_row") is None:
                adb("shell", "input", "keyevent", "4", check=False)
                time.sleep(1.2)
            if search_title:
                try:
                    clear_settings_search()
                except Exception:
                    pass
            continue
        adb("shell", "input", "keyevent", "4")
        time.sleep(1.2)
        # A child screen should return to the settings hub. If a screen opened a dialog,
        # the first back closes it; try once more only when the row itself is still absent.
        if find_bounds("launcher_settings_row") is None:
            adb("shell", "input", "keyevent", "4")
            time.sleep(1.2)
        if search_title:
            clear_settings_search()


ONBOARDING_TEXTS = {"get started", "continue", "skip", "finish", "done", "start"}


def dismiss_onboarding_if_present() -> None:
    """Best-effort tap past a first-run onboarding sheet so traversal can start.

    Non-fatal by design: if no onboarding is shown (or its copy differs), traversal
    simply continues and the startup/home screenshots show whatever is on screen.
    """
    try:
        for node in hierarchy().iter("node"):
            text = node.attrib.get("text", "").strip().lower()
            if text not in ONBOARDING_TEXTS:
                continue
            match = re.fullmatch(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", node.attrib.get("bounds", ""))
            if not match:
                continue
            left, top, right, bottom = map(int, match.groups())
            adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
            time.sleep(1.5)
            print(f"Dismissed onboarding sheet via '{node.attrib.get('text', '')}'")
            return
    except Exception as exc:
        print(f"Onboarding dismissal skipped ({exc})")


def capture_landscape_screens() -> None:
    """Best-effort wide-layout pass: rotate the emulator and capture the sidebar
    destinations (dest activity_launcher carries a sidebar pane in wide layouts).
    Fully non-fatal: portrait captures above are the required coverage."""
    try:
        adb("shell", "settings", "put", "system", "accelerometer_rotation", "0", check=False)
        adb("shell", "settings", "put", "system", "user_rotation", "1", check=False)
        time.sleep(3)
        adb("shell", "am", "start", "-W", "-n", f"{APP_ID}/app.endiq.turtlelauncher.LauncherActivity", check=False)
        time.sleep(2)
        capture("landscape-home")
        for name, resource_id in (
            ("landscape-downloads", "sidebar_downloads_button"),
            ("landscape-library", "sidebar_library_button"),
            ("landscape-friends", "sidebar_friends_button"),
            ("landscape-tools", "sidebar_tools_button"),
            ("landscape-about", "sidebar_about_button"),
        ):
            try:
                tap_resource(resource_id, scroll_x=.08)
                capture(name)
                adb("shell", "input", "keyevent", "4", check=False)
                time.sleep(1.2)
            except Exception as exc:
                FAILURES.append(f"{name}: {exc}")
                print(f"FAILED {name}: {exc}")
    except Exception as exc:
        FAILURES.append(f"landscape-pass: {exc}")
        print(f"FAILED landscape-pass: {exc}")
    finally:
        adb("shell", "settings", "put", "system", "user_rotation", "0", check=False)
        adb("shell", "settings", "put", "system", "accelerometer_rotation", "1", check=False)


def write_summary() -> None:
    shots = sorted(OUTPUT.glob("*.png"))
    manifest = OUTPUT / "navigation-result.txt"
    previous = manifest.read_text() if manifest.exists() else "Screenshot capture started.\n"
    lines = [f"summary: captured {len(shots)} screenshots"]
    for failure in FAILURES:
        lines.append(f"FAILED-SCREEN: {failure}")
    manifest.write_text(previous + "\n".join(lines) + "\n")
    print("\n".join(lines))


def main() -> None:
    capture("startup")
    wait_for_launcher()
    dismiss_immersive_cling()
    dismiss_onboarding_if_present()
    capture("home")
    # Android may show immersive-mode education only after the first home frame is drawn.
    dismiss_immersive_cling()
    dismiss_onboarding_if_present()
    try:
        capture_home_version_dropdown()
    except Exception as exc:
        FAILURES.append(f"home-version-dropdown: {exc}")
        print(f"FAILED home-version-dropdown: {exc}")
        adb("shell", "input", "keyevent", "4", check=False)
        time.sleep(1.2)
    capture_home_screens()
    capture_settings_pages()
    capture_landscape_screens()
    write_summary()
    shots = list(OUTPUT.glob("*.png"))
    critical_missing = [name for name in ("home.png", "settings-hub.png") if not (OUTPUT / name).is_file()]
    if critical_missing or len(shots) < 5:
        raise RuntimeError(
            f"Critical probe screenshots missing (missing={critical_missing}, total={len(shots)}); "
            f"per-screen failures={FAILURES}"
        )
    print(f"Captured {len(shots)} launcher screenshots in {OUTPUT}")


if __name__ == "__main__":
    try:
        main()
    except BaseException:
        with (OUTPUT / "navigation-result.txt").open("a") as manifest:
            manifest.write("FAILED\n")
            manifest.write(traceback.format_exc())
        raise
