# NoBlocklist
A simple Java agent that prevents the Mojang blocked servers list from loading.
## Supported versions
Currently tested on 1.9.3 and 1.21.11. Should be compatible with versions from 1.9.3-pre2 until 26.3 and further.
## Building
This module is vendored into TurtleLauncher and is built as part of the root build:
```shell
./gradlew :NoBlocklist:shadowJar
```
Final agent jar will be available in `NoBlocklist/build/libs/`
## Usage
Add `-javaagent:/path/to/NoBlocklist-1.0-SNAPSHOT-all.jar` into the JRE arguments of your MC launcher
