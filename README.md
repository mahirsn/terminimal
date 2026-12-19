# Terminimal

A free, open source terminal for Android phones and tablets.

- Local shell with `pkg` and `apt`, using Termux packages without root or PRoot
- Linux distributions (Ubuntu, Debian, Alpine, Fedora, Kali, openSUSE or any OCI image) under PRoot
- Tabs that keep running in the background, shortcut keys, one appearance for every session

If Terminimal is useful to you, you can [sponsor it on GitHub](https://github.com/sponsors/mahirsn).

## Build

JDK 17 and Android SDK 35.

```sh
bash tools/fetch-proot.sh
./gradlew :terminal:testDebugUnitTest :app:testFullDebugUnitTest :app:assembleFullRelease
```

Third-party components and their licenses are listed in [THIRD_PARTY.md](THIRD_PARTY.md).
