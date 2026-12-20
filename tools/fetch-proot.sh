#!/usr/bin/env bash
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
out="$root/app/src/main/jniLibs"
base=https://packages.termux.dev/apt/termux-main
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

packages=(
  "proot 5.1.107.105 aarch64 da329490a50b9708d3be17357013cb3cd1c20b84c1849b51d437cb19ea2b1439"
  "libtalloc 2.6.0 aarch64 9e1a28ccd53d96cf3f45ee51275f006f642cada4ee551dc38a1a96d4978d753d"
  "libandroid-shmem 0.7 aarch64 0da3a24d558b93c92bcf8d611e0826a99ff96e396b148e6cdf33b47c47c57ff6"
  "proot 5.1.107.105 x86_64 34ffe5451db21351365202c4932b0713d668628c34aad4a04046fe2dacc9e388"
  "libtalloc 2.6.0 x86_64 55769ac31bb6ff4ac4ef3df9e12d4d78a48ac788047d3b45581bdcf577c93fff"
  "libandroid-shmem 0.7 x86_64 ffa9e4c87467b158b148d0ff92dda796aa038276c2075af3269cdcdb06f25797"
  "proot 5.1.107.105 arm 6f09d7c90c516b1d83a4260fa7cb6735d3b80bb672b2a7a94cecb2f72382d72e"
  "libtalloc 2.6.0 arm 4d158f3035a909f68ee3fe52533101b9437d3ee780382c54f5e4128ee66e96dc"
  "libandroid-shmem 0.7 arm 5832fd11dca9be2a288dd8fbc2b2799b289c812c7a8764f1f8234c425aa64ce5"
  "proot 5.1.107.105 i686 b19e0613dfbe122e7fe793df985d54f6465cb21bd23eb403522567ffcad66aa9"
  "libtalloc 2.6.0 i686 2846e31f70e646c58bb9f089522c2675e1f4117afe3114c07f21b27d945285f1"
  "libandroid-shmem 0.7 i686 e9ccecee1aeed7dd70ac93bf44a6ba1bf6d4cb9559aabeb086acdc89accb4ba4"
)

pool() {
  case $1 in
    proot) echo p/proot ;;
    libtalloc) echo libt/libtalloc ;;
    libandroid-shmem) echo liba/libandroid-shmem ;;
  esac
}

for entry in "${packages[@]}"; do
  read -r name version arch sum <<<"$entry"
  deb="$work/${name}_${arch}.deb"
  curl -fsSL --retry 3 -o "$deb" "$base/pool/main/$(pool "$name")/${name}_${version}_${arch}.deb"
  echo "$sum  $deb" | sha256sum -c --quiet -
  mkdir -p "$work/$arch/$name"
  (cd "$work/$arch/$name" && ar x "$deb" && tar xf data.tar.*)
done

for arch in aarch64 x86_64 arm i686; do
  case $arch in
    aarch64) abi=arm64-v8a ;;
    arm) abi=armeabi-v7a ;;
    i686) abi=x86 ;;
    *) abi=$arch ;;
  esac
  usr=data/data/com.termux/files/usr
  mkdir -p "$out/$abi"
  install -m 755 "$work/$arch/proot/$usr/bin/proot" "$out/$abi/libproot.so"
  install -m 755 "$work/$arch/proot/$usr/libexec/proot/loader" "$out/$abi/libproot-loader.so"
  install -m 755 "$work/$arch/libtalloc/$usr/lib/libtalloc.so.2.6.0" "$out/$abi/libtalloc.so"
  install -m 755 "$work/$arch/libandroid-shmem/$usr/lib/libandroid-shmem.so" "$out/$abi/libandroid-shmem.so"
done

echo "PRoot libraries written to $out"
