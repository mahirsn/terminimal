#!/usr/bin/env bash
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
out="$root/app/src/main/jniLibs"
base=https://packages.termux.dev/apt/termux-main
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

packages=(
  "proot 5.1.107.105 aarch64 da329490a50b9708d3be17357013cb3cd1c20b84c1849b51d437cb19ea2b1439"
  "libtalloc 2.5.0 aarch64 556591f43bb773ad8777e1a29522640866a55f95dab71914418b94a8c58ad5a7"
  "libandroid-shmem 0.7 aarch64 0da3a24d558b93c92bcf8d611e0826a99ff96e396b148e6cdf33b47c47c57ff6"
  "proot 5.1.107.105 x86_64 34ffe5451db21351365202c4932b0713d668628c34aad4a04046fe2dacc9e388"
  "libtalloc 2.5.0 x86_64 b8c6d95f20075dc1f9ec6573575b2444e8d526e48e0d8d6d5cf4e071e6e06530"
  "libandroid-shmem 0.7 x86_64 ffa9e4c87467b158b148d0ff92dda796aa038276c2075af3269cdcdb06f25797"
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

for arch in aarch64 x86_64; do
  abi=$([ "$arch" = aarch64 ] && echo arm64-v8a || echo x86_64)
  usr=data/data/com.termux/files/usr
  mkdir -p "$out/$abi"
  install -m 755 "$work/$arch/proot/$usr/bin/proot" "$out/$abi/libproot.so"
  install -m 755 "$work/$arch/proot/$usr/libexec/proot/loader" "$out/$abi/libproot-loader.so"
  install -m 755 "$work/$arch/libtalloc/$usr/lib/libtalloc.so.2.5.0" "$out/$abi/libtalloc.so"
  install -m 755 "$work/$arch/libandroid-shmem/$usr/lib/libandroid-shmem.so" "$out/$abi/libandroid-shmem.so"
done

echo "PRoot libraries written to $out"
