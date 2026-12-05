# FullSync

[![Coverage Status](https://coveralls.io/repos/github/fullsync/fullsync/badge.svg?branch=master)](https://coveralls.io/github/fullsync/fullsync?branch=master)

FullSync is a powerful tool that helps you keep multiple copies of various data in sync. I.e. it can update your Website using (S)FTP, backup your data or refresh a working copy from a remote server. It offers flexible rules, a scheduler and more.

## Web Resources

[FullSync Website](https://fullsync.sourceforge.io/)

There is also a [Trello Board](https://trello.com/b/lPhIU2kZ/fullsync) with tasks/ideas.

## FullSync is Looking for Contributors :)

## Building

FullSync is built with Gradle and needs a JDK 21.

- `./gradlew assemble` builds everything, `./gradlew test` runs the tests.
- `./gradlew installDist` puts the Linux and macOS distributions into `build/install`, `./gradlew assembleDist` packs them into `build/distributions`. They are started with the `fullsync` script and need an installed Java 21 or newer.
- `./gradlew jpackageZip` builds the Windows distribution with [jpackage](https://docs.oracle.com/en/java/javase/21/jpackage/): an application image in `build/jpackage/image` with `FullSync.exe`, `FullSync-cli.exe` (the same with a console) and its own Java runtime, packed into `build/distributions`. `./gradlew jpackageInstaller` wraps it into an MSI installer in `build/jpackage/installer` and needs the [WiX Toolset 3](https://wixtoolset.org/docs/wix3/).

jpackage can't cross-build: the Windows distribution has to be built on Windows, once on x86_64 and once on aarch64. The Java runtime in it only contains the modules listed in `build/jpackage/modules.txt`, which jdeps works out during the build.

## License

```text
Copyright (C) 2004-2006 Jan Kopcsek <codewright@users.sourceforge.net>
Copyright (C) 2011-2023 Christoph Obexer <cobexer@users.sourceforge.net>

This program is free software; you can redistribute it and/or
modify it under the terms of the GNU General Public License
as published by the Free Software Foundation; either version 2
of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program; if not, write to the Free Software
Foundation, Inc., 51 Franklin Street, Fifth Floor,
Boston, MA 02110-1301, USA.

For information about the authors of this project Have a look
at the AUTHORS file in the root of this project.
```
