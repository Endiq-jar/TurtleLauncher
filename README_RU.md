<H1 align="center">TurtleLauncher</H1>

<a href="./README.md">Readme in English</a>

<img src="./app_turtle/src/main/assets/turtle.png" align="left" width="150" height="150" alt="TurtleLauncher logo">

[![Android CI](https://github.com/Endiq-jar/TurtleLauncher/workflows/Android%20CI/badge.svg)](https://github.com/Endiq-jar/TurtleLauncher/actions)
[![GitHub commit activity](https://img.shields.io/github/commit-activity/m/Endiq-jar/TurtleLauncher)](https://github.com/Endiq-jar/TurtleLauncher/actions)
[![Discord](https://img.shields.io/discord/1522601783048798378?label=&logo=discord&logoColor=ffffff&color=7389D8&labelColor=6A7EC2)](https://discord.gg/zhddq4w998)

* TurtleLauncher это лаунчер, основанный на [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher), позволяющий играть в Minecraft: Java Edition на устройствах Android!
* TurtleLauncher разрабатывается [Endiq](https://github.com/Endiq-jar) на базе исходников [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher) (MJLauncher) `v3_openjdk`, переименованных в TurtleLauncher.

* Пакет Android: `app.endiq.turtlelauncher`.

* Он может запускать почти любую версию Minecraft, позволяя устанваливать через .jar загрузчики модов такие как [Forge](https://files.minecraftforge.net/) и [Fabric](http://fabricmc.net/), и моды по типу [OptiFine](https://optifine.net).

## Навигация
- [Введение](#introduction)
- [Как получить TurtleLauncher](#getting-turtlelauncher)
- [Сборка](#building) 
- [Текущие планы](#current-roadmap) 
- [Лицензия](#license) 
- [Внести свой вклад в проект](#contributing) 
- [Благодарности & Сторонние компоненты и их лицензии](#credits--third-party-components-and-their-licenses-if-available)

## Введение 
* TurtleLauncher это лаунчер Minecraft: Java Edition для Android основанный на [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)
* Лаунчер может запускать почти все доступные версии Minecraft в диапазоне от rd-132211 до снапшотов 26.x (включая версии Combat Test). 
* Моддинг через Forge и Fabric так же поддерживается. 

## Как получить TurtleLauncher

Получить копию TurtleLauncher можно тремя способами:

1. Можно скачать готовый билд с раздела [релизов](https://github.com/Endiq-jar/TurtleLauncher/releases).

2. Можно скачать ранние билды с [Github Actions](https://github.com/Endiq-jar/TurtleLauncher/actions).

3. Можно [собрать](#building) с исходного кода.
## Сборка  
* Скомпилируйте лаунчер (все необходимые компоненты скачаются автоматически)
```
git clone --recursive https://github.com/Endiq-jar/TurtleLauncher.git
./gradlew :app_turtle:assembleDebug
```
При сборке на Windows:
* Замените `./gradlew` на `.\gradlew.bat`
* Убедитесь, что у вас стоит symlink `turtleexec`, `turtlesdl`, `glfw` в `app_turtle/src/main/jni/`

## Текущие планы
- [x] Система инстансов на замену профилям версий
- [x] Поддержка 1.21.5 "из коробки"
- [x] Импорт mrpack/CurseForge zip
- [x] LTW: добавить поддержку Compute расширений
- [ ] LTW: исправить проблемы с Create
- [ ] LTW: использовать форматы с поддержкой Color Attachment для объектов фреймбуфера (FBO)
- [ ] Менеджер модов/модпаков
- [ ] Импорт инстансов формата MultiMC
- [ ] Поддержка Vintage Story
- [ ] Реализовать общий стандарт библиотек

## Известные проблемы
- Некоторые физические мышки могут иметь низкую скорость курсора
- На Holy GL4ES большие алиасы текстур могут быть искажены (из-за чего в некоторых модпаках могут быть растянутые или излишне квадратные текстуры)
- Скорее всего есть ещё, поэтому у нас есть баг-трекер ;) 

## Лицензия
- TurtleLauncher лицензирован под [GNU LGPLv3](./LICENSE).

## Внести свой вклад в проект
Мы привествуем желающих внести свой вклад в проект! Нам не помешает любая помощь, не только код. Например, вы можете помочь в разработке и формировании вики.


Любые изменения в коде этого репозитория должны быть отправлены в виде pull request-а. Описание должно объяснять что делает код и предоставлять шаги для его запуска.

## Благодарности & Сторонние компоненты и их лицензии (если таковые имеются)
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher): [GNU LGPLv3 License](https://github.com/PojavLauncherTeam/PojavLauncher/blob/v3_openjdk/LICENSE)
- Android Support Libraries: [Apache License 2.0](https://android.googlesource.com/platform/prebuilts/maven_repo/android/+/master/NOTICE.txt).
- [GL4ES](https://github.com/PojavLauncherTeam/gl4es): [MIT License](https://github.com/ptitSeb/gl4es/blob/master/LICENSE).<br>
- [OpenJDK](https://github.com/PojavLauncherTeam/openjdk-multiarch-jdk8u): [GNU GPLv2 License](https://openjdk.java.net/legal/gplv2+ce.html).<br>
- [GLFW](./glfw): [zlib license](./glfw/LICENSE.md)
- [SDL](https://github.com/MojoLauncher/MojoSDL) (подмодуль `turtlesdl`): [zlib license](https://github.com/MojoLauncher/MojoSDL/blob/main/LICENSE.txt)
- [LWJGL2-GLFW](https://github.com/MojoLauncher/lwjgl2-glfw): 3-Clause BSD license
- [LWJGL3](https://github.com/LWJGL/lwjgl3): [BSD-3 License](https://github.com/LWJGL/lwjgl3/blob/master/LICENSE.md).
- [turtleexec](./turtleexec): [MIT License](./turtleexec/LICENSE)
- [NoBlocklist](./NoBlocklist): предотвращает загрузку серверного блоклиста Mojang.
- [Mesa 3D Graphics Library](https://gitlab.freedesktop.org/mesa/mesa): [MIT License](https://docs.mesa3d.org/license.html).
- [pro-grade](https://github.com/pro-grade/pro-grade) (Менеджер контейнеризации Java): [Apache License 2.0](https://github.com/pro-grade/pro-grade/blob/master/LICENSE.txt).
- [bhook](https://github.com/bytedance/bhook) (Используется для получения кода ошибки): [MIT license](https://github.com/bytedance/bhook/blob/main/LICENSE).
- [Authlib-Injector](https://github.com/yushijinhun/authlib-injector) (Используется для авторизации через ely.by): [AGPL-3.0](https://github.com/yushijinhun/authlib-injector/blob/develop/LICENSE).
- [alsoft](https://github.com/kcat/openal-soft/) (Библиотека вывода звука): [GNU LIBRARY GENERAL PUBLIC LICENSE](https://github.com/kcat/openal-soft/blob/master/COPYING) и [modified PFFFT](https://github.com/kcat/openal-soft/blob/master/LICENSE-pffft).
- [oboe](https://github.com/google/oboe): [Apache License 2.0](https://github.com/google/oboe/blob/main/LICENSE).
- Отдельная благодарность к [Mineskin](https://mineskin.eu/) за предоставление аватаров Minecraft.
