# FullSync

[![Coverage Status](https://coveralls.io/repos/github/fullsync/fullsync/badge.svg?branch=master)](https://coveralls.io/github/fullsync/fullsync?branch=master)

FullSync is a powerful tool that helps you keep multiple copies of various data in sync. I.e. it can update your Website using (S)FTP, backup your data or refresh a working copy from a remote server. It offers flexible rules, a scheduler and more.

## Web Resources

[FullSync Website](https://fullsync.sourceforge.io/)

There is also a [Trello Board](https://trello.com/b/lPhIU2kZ/fullsync) with tasks/ideas.

## FullSync is Looking for Contributors :)

## Building

FullSync is built with Gradle and needs a Java 21 JDK:

```sh
./gradlew build assembleDist
```

The distributions for Linux, macOS and Windows end up in `build/distributions`.

### Building without network access

```sh
./gradlew --init-script gradle/offline-repository.init.gradle.kts build assembleDist
./gradlew --init-script gradle/offline-repository.init.gradle.kts --offline build assembleDist
```

The first build needs network access: the init script sends every download through a proxy inside the Gradle daemon, which stores the files,
including the plugins of the build itself, in the Maven repository named by `offlineRepositoryRoot` in `gradle.properties`.
With `--offline` the same init script makes the build resolve from that repository only.

Files are only added to the repository, delete it to get rid of versions that are no longer used.

The repository does not contain Gradle or the JDK, and of the SWT libraries only those of the distributions and of the machine that created it.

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
