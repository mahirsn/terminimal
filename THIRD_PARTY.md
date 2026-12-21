# Font and icon provenance

The Android terminal uses the platform monospace font or one of these unmodified font files, with Symbols Nerd Font Mono as the fallback for icon glyphs. The controls use Android's system sans serif. System fonts are accessed through the platform and are not redistributed.

| Face | Source and Git blob | License bundled in the APK |
|---|---|---|
| JetBrains Mono | [Google Fonts](https://github.com/google/fonts/tree/main/ofl/jetbrainsmono) · `aa310be8b717fe3774f9444dd89d5f4101cc6d10` | [SIL OFL 1.1](app/src/main/assets/licenses/JetBrainsMono.txt) |
| IBM Plex Mono Regular | [Google Fonts](https://github.com/google/fonts/tree/main/ofl/ibmplexmono) · `0c9770d5183ba60dc4350d3e011b782a320761ae` | [SIL OFL 1.1](app/src/main/assets/licenses/IBMPlexMono.txt) |
| Symbols Nerd Font Mono | [Nerd Fonts v3.5.1](https://github.com/ryanoasis/nerd-fonts/releases/tag/v3.5.1) `NerdFontsSymbolsOnly.zip` · `3b5a184756f6bc44fe77e7c884ec9fda24084505` | [MIT](app/src/main/assets/licenses/NerdFontsSymbols.txt); bundled glyph sets keep their [own licenses](https://github.com/ryanoasis/nerd-fonts/blob/v3.5.1/license-audit.md) |

The binaries and their accompanying licenses were checked with `git hash-object` against the upstream blob IDs. Preserve the licenses with distributions. The launcher mark, notification and control glyphs are project-drawn vectors. No reference artwork or branded asset is required.

## Linux environment

`tools/fetch-proot.sh` downloads these unmodified Termux builds, verifies their SHA-256 checksums and packages them as `lib*.so` files. Their sources are public at the links below.

| Component | Version | Source | License |
|---|---|---|---|
| PRoot (Termux fork) | 5.1.107.105 | [termux/proot](https://github.com/termux/proot) | GPL-2.0 |
| talloc | 2.5.0 | [samba.org/talloc](https://talloc.samba.org) | LGPL-3.0 |
| libandroid-shmem | 0.7 | [termux/libandroid-shmem](https://github.com/termux/libandroid-shmem) | BSD-3-Clause |
| Apache Commons Compress | 1.27.1 | [commons.apache.org](https://commons.apache.org/proper/commons-compress/) | Apache-2.0 |

Distribution images are downloaded by the user from their registries at install time and are not part of the APK.

## Packages

On first launch the app downloads a pinned [Termux bootstrap](https://github.com/termux/termux-packages/releases) and verifies its SHA-256. Packages come from the official Termux repositories. Each package keeps its own license.

`terminal/src/main/cpp/termux.c` is copied unmodified from [termux-app e61a5bec9c](https://github.com/termux/termux-app/tree/e61a5bec9cb0a4b69476c35d08381a3ab94c6c4d/terminal-emulator/src/main/jni) (Apache-2.0, like the rest of `terminal-emulator`). Terminimal rebuilds it with 16 KB page alignment.
