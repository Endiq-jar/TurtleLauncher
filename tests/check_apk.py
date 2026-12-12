#!/usr/bin/env python3
"""Check the universal release APK's native ABIs and Java-8 guest bootstrap."""
import hashlib
import io
import struct
import sys
import zipfile
from pathlib import Path

abis = {"armeabi-v7a": (1, 40), "arm64-v8a": (2, 183), "x86": (1, 3), "x86_64": (2, 62)}
libraries = (
    "libdiscord_partner_sdk.so", "libturtlediscordrpc.so", "libc++_shared.so",
    "libturtlefiledialogs.so", "liblwjgl_tinyfd.so", "liblwjgl_nfd.so",
    "liblwjgl_nfd_portal.so", "libSimpleFPEWrapper.so", "libmobileglues.so",
    "libSDL3.so", "libsdlhook.so",
)
paths = [Path(p) for p in sys.argv[1:]] or list(
    Path("TurtleLauncher/build/outputs/apk/release").glob("*.apk")
)
if not paths:
    sys.exit("No release APKs found")
for path in paths:
    with zipfile.ZipFile(path) as apk:
        names = apk.namelist()
        for abi, (elf_class, machine) in abis.items():
            for library in libraries:
                name = f"lib/{abi}/{library}"
                assert names.count(name) == 1, f"{path}: missing/duplicate {name}"
                with apk.open(name) as stream:
                    header = stream.read(20)
                assert header[:4] == b"\x7fELF", f"{name}: not ELF"
                assert header[4] == elf_class and header[5] == 1, f"{name}: wrong ELF class/endianness"
                assert struct.unpack_from("<H", header, 18)[0] == machine, f"{name}: wrong CPU ABI"
            sfpew_blob = apk.read(f"lib/{abi}/libSimpleFPEWrapper.so")
            for egl_sym in (b"eglGetDisplay", b"eglInitialize", b"eglChooseConfig",
                            b"eglCreateContext", b"eglMakeCurrent", b"eglSwapBuffers",
                            b"eglGetProcAddress"):
                assert egl_sym in sfpew_blob, f"lib/{abi}/libSimpleFPEWrapper.so missing {egl_sym.decode()}"
        # The bundled Horizon engine (launch/horizon/HorizonUtils.kt) is only built for
        # arm64-v8a; the other ABIs get the "not available for this device" refusal instead of a
        # session that would die on UnsatisfiedLinkError. The data bundle is ABI-independent and
        # must ship for every ABI, or the arm64 host has nothing to unpack.
        if "lib/arm64-v8a/libhorizon_android.so" not in names:
            sys.exit(f"{path}: missing the bundled Horizon engine (lib/arm64-v8a/libhorizon_android.so)")
        with apk.open("lib/arm64-v8a/libhorizon_android.so") as stream:
            assert stream.read(4) == b"\x7fELF", "Bundled Horizon engine is not an ELF library"
        assert "assets/engine-data.zip" in names, f"{path}: missing assets/engine-data.zip"
        notices = apk.read("assets/notices/discord/License-Notices.txt")
        assert hashlib.sha256(notices).hexdigest() == "e8afa66340c225431e69768543cc34a7240f3494a9d759189fe118620ea8eebf", "Missing/changed SDK notices"
        guest = "assets/components/lwjgl3/turtle-filedialogs.jar"
        with zipfile.ZipFile(io.BytesIO(apk.read(guest))) as jar:
            bootstrap = jar.read("com/endiq/turtlelauncher/bridge/GameFileDialogs.class")
            transformer = jar.read("com/endiq/turtlelauncher/bridge/LwjglDlopenTransformer.class")
            manifest = jar.read("META-INF/MANIFEST.MF").decode("utf-8", errors="replace")
            assert bootstrap[:4] == b"\xca\xfe\xba\xbe", "Invalid guest class"
            assert transformer[:4] == b"\xca\xfe\xba\xbe", "Invalid guest transformer class"
            assert struct.unpack_from(">H", bootstrap, 6)[0] <= 52, "Guest bootstrap requires Java newer than 8"
            assert struct.unpack_from(">H", transformer, 6)[0] <= 52, "Guest transformer requires Java newer than 8"
            assert "Premain-Class: com.endiq.turtlelauncher.bridge.GameFileDialogs" in manifest, "Missing Premain-Class in turtle-filedialogs.jar"
        overlay = "assets/components/lwjgl-performance/turtle-performance.jar"
        with zipfile.ZipFile(io.BytesIO(apk.read(overlay))) as jar:
            glfw = jar.read("org/lwjgl/glfw/GLFW.class")
            assert struct.unpack_from(">H", glfw, 6)[0] <= 52, "Idle overlay needs Java newer than 8"
            assert apk.read("assets/components/lwjgl-performance/version").decode().strip() == hashlib.sha256(glfw).hexdigest()
    print(f"APK packaging passed: {path.name}; all four ABIs, SDK/shared STL, renderers, dialogs, Java-8 bootstrap, bundled Horizon engine")
