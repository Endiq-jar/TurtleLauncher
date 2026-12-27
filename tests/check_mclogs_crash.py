#!/usr/bin/env python3
"""Keep crash-log uploads opt-in, reviewed, and connected to the shared mclo.gs client."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
main = root / "TurtleLauncher/src/main"
activity = (main / "java/com/endiq/turtlelauncher/ui/activity/ErrorActivity.kt").read_text()
uploader = (main / "java/com/endiq/turtlelauncher/feature/log/MclogsUploader.kt").read_text()
privacy = (main / "java/com/endiq/turtlelauncher/feature/log/CrashLogPrivacy.kt").read_text()
layout = ET.parse(main / "res/layout/activity_error.xml").getroot()

assert "binding.uploadMclogs.setOnClickListener" in activity
assert "LauncherThemeManager.applyToView(binding.root)" in activity
assert "CrashLogPrivacy.redact(advancedLogContent)" in activity
assert ".setPositiveButton(R.string.crash_upload_confirm)" in activity
assert "MclogsUploader.upload(reviewed)" in activity
assert "ProgressDialog(this)" in activity
assert "crash_upload_copy_link" in activity and "crash_upload_open_link" in activity
assert "FormBody.Builder().add(\"content\", trimmed)" in uploader
assert "parsed.host == \"mclo.gs\"" in uploader
assert "[redacted]" in privacy and "512 * 1024" in privacy
assert any(node.attrib.get("{http://schemas.android.com/apk/res/android}id") == "@+id/upload_mclogs" for node in layout.iter())
print("Crash UI requires review/consent, redacts common tokens, uploads via shared mclo.gs client, and exposes copy/open link actions")
