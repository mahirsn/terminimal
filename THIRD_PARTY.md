# Font and icon provenance

The Android terminal uses the platform monospace font or one of these unmodified font files, with Symbols Nerd Font Mono as the fallback for icon glyphs. The controls use Figtree. System fonts are accessed through the platform and are not redistributed.

| Face | Source and Git blob | License bundled in the APK |
|---|---|---|
| JetBrains Mono | [Google Fonts](https://github.com/google/fonts/tree/main/ofl/jetbrainsmono) · `aa310be8b717fe3774f9444dd89d5f4101cc6d10` | [SIL OFL 1.1](app/src/main/assets/licenses/JetBrainsMono.txt) |
| IBM Plex Mono Regular | [Google Fonts](https://github.com/google/fonts/tree/main/ofl/ibmplexmono) · `0c9770d5183ba60dc4350d3e011b782a320761ae` | [SIL OFL 1.1](app/src/main/assets/licenses/IBMPlexMono.txt) |
| Figtree (interface) | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ofl/figtree) · `579e2ab5f30beb21cd0b618dd0796b0fce0eff8e` | [SIL OFL 1.1](app/src/main/assets/licenses/Figtree.txt) |
| Cascadia Code | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ofl/cascadiacode) · `b222dbdcbbd81baaeef2b40d6ddb4181ddbc535f` | [SIL OFL 1.1](app/src/main/assets/licenses/CascadiaCode.txt) |
| DejaVu Sans Mono | [DejaVu 2.37](https://github.com/dejavu-fonts/dejavu-fonts/releases/tag/version_2_37) · `f5786022f18216b4c59c6fb0c634b52c8b6e7990` | [Bitstream Vera and public domain](app/src/main/assets/licenses/DejaVu.txt) |
| Fira Code | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ofl/firacode) · `83f2b3875f734f135154f18bb4f13d4075186927` | [SIL OFL 1.1](app/src/main/assets/licenses/FiraCode.txt) |
| Geist Mono | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ofl/geistmono) · `173867dce0580ea751e4b9c558740d34f20ce549` | [SIL OFL 1.1](app/src/main/assets/licenses/GeistMono.txt) |
| Hack Regular | [Hack v3.003](https://github.com/source-foundry/Hack/releases/tag/v3.003) · `92a90cb06e0535afa79f6cba26ceece15a7f7959` | [MIT and Bitstream Vera](app/src/main/assets/licenses/Hack.txt) |
| Inconsolata | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ofl/inconsolata) · `94747bd08d6314fa643f0bfbdf2ab70fd02f7aec` | [SIL OFL 1.1](app/src/main/assets/licenses/Inconsolata.txt) |
| Monaspace Neon Regular | [Monaspace v1.400](https://github.com/githubnext/monaspace/tree/v1.400/fonts/Static%20Fonts) · `45561983c0994779ff4b8be9b1fcd8e41d6248a0` | [SIL OFL 1.1](app/src/main/assets/licenses/Monaspace.txt) |
| PT Mono | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ofl/ptmono) · `f580123617dbf5c57488185920a8184fa64bf780` | [SIL OFL 1.1](app/src/main/assets/licenses/PTMono.txt) |
| Roboto Mono | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ofl/robotomono) · `f21d1d716bce3cc756bc618d32be71ce6f733f81` | [SIL OFL 1.1](app/src/main/assets/licenses/RobotoMono.txt) |
| Source Code Pro | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ofl/sourcecodepro) · `4d668281b3b2c6d699b5569e49bd60121152125f` | [SIL OFL 1.1](app/src/main/assets/licenses/SourceCodePro.txt) |
| Ubuntu Mono | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ufl/ubuntumono) · `fdd309d716629f4e5339d5e5508225ed857a3ede` | [Ubuntu Font Licence 1.0](app/src/main/assets/licenses/UbuntuMono.txt) |
| Victor Mono | [Google Fonts](https://github.com/google/fonts/tree/ba5b6e57f9/ofl/victormono) · `ff17e37eb3064a93873a624d4efe7fd64108077f` | [SIL OFL 1.1](app/src/main/assets/licenses/VictorMono.txt) |
| Meslo LG M Regular | [Meslo-Font v1.2.1](https://github.com/andreberg/Meslo-Font/tree/master/dist/v1.2.1) · `33fcddaad170571ebfe4bc499e74b543faebd466` | [Apache-2.0](app/src/main/assets/licenses/Meslo.txt) |
| Symbols Nerd Font Mono | [Nerd Fonts v3.5.1](https://github.com/ryanoasis/nerd-fonts/releases/tag/v3.5.1) `NerdFontsSymbolsOnly.zip` · `3b5a184756f6bc44fe77e7c884ec9fda24084505` | [MIT](app/src/main/assets/licenses/NerdFontsSymbols.txt); bundled glyph sets keep their [own licenses](https://github.com/ryanoasis/nerd-fonts/blob/v3.5.1/license-audit.md) |

Variable terminal fonts are used at their default instance; Figtree is used at weights 400 to 700. The binaries and their accompanying licenses were checked with `git hash-object` against the upstream blob IDs. Preserve the licenses with distributions. The launcher mark, notification and control glyphs are project-drawn vectors. No reference artwork or branded asset is required.

## Terminal themes

`app/src/main/resources/themes.txt` holds the colours of a selection of the Ghostty themes in [iTerm2-Color-Schemes](https://github.com/mbadolato/iTerm2-Color-Schemes/tree/81b76079296bc4dfb8584075f59ff3a34a4f2b4a/ghostty), converted to one line per theme: name, background, foreground, cursor and the 16 ANSI colours. The collection is [MIT](app/src/main/assets/licenses/iTerm2ColorSchemes.txt); each theme keeps its author's copyright.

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
