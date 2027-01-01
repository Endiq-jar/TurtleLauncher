<H1 align="center">TurtleLauncher</H1>

<a href="./README_RU.md">Readme на русском</a>

<img src="./app_turtle/src/main/assets/turtle.png" align="left" width="150" height="150" alt="TurtleLauncher logo">

[![Android CI](https://github.com/Endiq-jar/TurtleLauncher/workflows/Android%20CI/badge.svg)](https://github.com/Endiq-jar/TurtleLauncher/actions)
[![GitHub commit activity](https://img.shields.io/github/commit-activity/m/Endiq-jar/TurtleLauncher)](https://github.com/Endiq-jar/TurtleLauncher/actions)
[![Discord](https://img.shields.io/discord/1522601783048798378?label=&logo=discord&logoColor=ffffff&color=7389D8&labelColor=6A7EC2)](https://discord.gg/zhddq4w998)

* TurtleLauncher is a launcher, based on [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher), that allows you to play Minecraft: Java Edition on your Android device!
* TurtleLauncher is developed by [Endiq](https://github.com/Endiq-jar) and is based on the [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher) (MJLauncher) `v3_openjdk` source code (base commit `803b104c75103e6c837ca63061f202977743d103`), rebranded to TurtleLauncher.
* Android package: `app.endiq.turtlelauncher`

* It can run almost every version of Minecraft, allowing you to use .jar only installers to install modloaders such as [Forge](https://files.minecraftforge.net/) and [Fabric](http://fabricmc.net/) and mods like [OptiFine](https://optifine.net).

## Navigation
- [Introduction](#introduction)
- [Getting TurtleLauncher](#getting-turtlelauncher)
- [Building](#building)
- [Current roadmap](#current-roadmap)
- [License](#license)
- [Contributing](#contributing)
- [Credits & Third party components and their licenses](#credits--third-party-components-and-their-licenses-if-available)

## Introduction
* TurtleLauncher is a Minecraft: Java Edition launcher for Android based on [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)
* This launcher can launch almost all available Minecraft versions ranging from rd-132211 to 26.x snapshots (including Combat Test versions).
* Modding via Forge and Fabric are also supported.

## Getting TurtleLauncher

You can get TurtleLauncher via two methods:

1. You can get the prebuilt app from the [releases section](https://github.com/Endiq-jar/TurtleLauncher/releases).

2. You can get early builds from [Github Actions](https://github.com/Endiq-jar/TurtleLauncher/actions).

3. You can [build](#building) from source.

## Building
* Clone the repository with submodules (SDL is fetched as the `turtlesdl` submodule):
```
git clone --recursive https://github.com/Endiq-jar/TurtleLauncher.git
```
* Build the launcher (it will automatically download all required components)
```
./gradlew :app_turtle:assembleDebug
```
If you are building on Windows:
* Replace `./gradlew` with `.\gradlew.bat`
* Make sure `turtleexec`, `turtlesdl`, `glfw` are symlinked into `app_turtle/src/main/jni/`

Signing (release builds):
* Public release APKs are signed with `app_turtle/turtle_release.jks`; set the `TURTLEPUB_KEYSTORE_PASSWORD` environment variable to its password.
* Google Play uploads are signed with `app_turtle/turtle_upload.jks`; set the `UPLOAD_KEYSTORE_PASSWORD` environment variable to its password.
* In GitHub Actions these are provided from the `RELEASE_KEYSTORE_PASSWORD` and `UPLOAD_KEYSTORE_PASSWORD` repository secrets.

## Current roadmap
- [x] Instance system in favor of profiles
- [x] Out-of-the box 1.21.5 support
- [x] mrpack/CurseForge zip import
- [x] LTW: enable compute shader/image extensions
- [x] LTW: resolve issues with Create
- [ ] LTW: switch to a color-renderable format for framebuffers
- [ ] Modpack/mod management tool
- [ ] MMC-compatible instance import
- [ ] Vintage Story support
- [ ] Implement common native library standard

## Known Issues
- Some physical mice may have very slow mouse speed
- On Holy GL4ES, large texture atlases may be distorted (resulting in stretched/blocky textures in modpacks)
- Probably more, that's why we have a bug tracker ;)

## License
- TurtleLauncher is licensed under [GNU LGPLv3](./LICENSE).

## Contributing
Contributions are welcome! We appreciate any type of contribution, not only code.

Any code change to this repository should be submitted as a pull request. The description should explain what the code does and give steps to execute it. Bugs and feature requests can be filed through [GitHub Issues](https://github.com/Endiq-jar/TurtleLauncher/issues).

## Third party components, licenses and sources (when applicable)
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher): [GNU LGPLv3 License](https://github.com/PojavLauncherTeam/PojavLauncher/blob/v3_openjdk/LICENSE)
- [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher) (MJLauncher): [GNU LGPLv3 License](./LICENSE) — TurtleLauncher is a rebranded fork of this project.
- Android Support Libraries: [Apache License 2.0](https://android.googlesource.com/platform/prebuilts/maven_repo/android/+/master/NOTICE.txt).
- [Holy GL4ES](https://github.com/artdeell/gl4es_extra_extra/): [MIT License](https://github.com/ptitSeb/gl4es/blob/master/LICENSE).
- [OpenJDK](https://github.com/PojavLauncherTeam/openjdk-multiarch-jdk8u): [GNU GPLv2 License](https://openjdk.java.net/legal/gplv2+ce.html).
- [GLFW](./glfw) (vendored in this repository, based on the MojoLauncher GLFW fork): [zlib license](./glfw/LICENSE.md)
- [SDL](https://github.com/MojoLauncher/MojoSDL) (fetched as the `turtlesdl` submodule): [zlib license](https://github.com/MojoLauncher/MojoSDL/blob/main/LICENSE.txt)
- [LWJGL2-GLFW](https://github.com/MojoLauncher/lwjgl2-glfw): 3-Clause BSD license
- [LWJGL3](https://github.com/LWJGL/lwjgl3): [BSD-3 License](https://github.com/LWJGL/lwjgl3/blob/master/LICENSE.md).
- [turtleexec](./turtleexec) (vendored in this repository, based on MojoLauncher's mojoexec): [MIT License](./turtleexec/LICENSE)
- [NoBlocklist](./NoBlocklist) (vendored in this repository): prevents the Mojang server blocklist from loading.
- [Mesa 3D Graphics Library](https://gitlab.freedesktop.org/mesa/mesa): [MIT License](https://docs.mesa3d.org/license.html).
- [pro-grade](https://github.com/pro-grade/pro-grade) (Java sandboxing security manager): [Apache License 2.0](https://github.com/pro-grade/pro-grade/blob/master/LICENSE.txt).
- [Authlib-Injector](https://github.com/yushijinhun/authlib-injector) (Used for authorisation via ely.by): [AGPL-3.0](https://github.com/yushijinhun/authlib-injector/blob/develop/LICENSE).
- [alsoft](https://github.com/kcat/openal-soft/) (Audio output library): [GNU Library General Public License](https://github.com/kcat/openal-soft/blob/master/COPYING) and [Modified PFFFT](https://github.com/kcat/openal-soft/blob/master/LICENSE-pffft).
- [oboe](https://github.com/google/oboe): [Apache License 2.0](https://github.com/google/oboe/blob/main/LICENSE).
- Thanks to [Mineskin](https://mineskin.eu/) for providing Minecraft avatars.
