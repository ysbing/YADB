#!/usr/bin/env bash
# 交叉编译 libjpeg-turbo + yadb_jpeg.c，产物放到 app/src/main/jniLibs/<abi>/libyadb_jpeg.so
# 依赖：ANDROID_NDK_HOME（默认 ~/Android/Sdk/ndk/25.2.9519653）、cmake、ninja
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/.." && pwd)
NDK=${ANDROID_NDK_HOME:-$HOME/Android/Sdk/ndk/25.2.9519653}
SRC=$ROOT/app/src/main/cpp
OUT=$ROOT/build/jpeg
ABIS=${ABIS:-"armeabi-v7a arm64-v8a x86 x86_64"}

BIN=$(echo "$NDK"/toolchains/llvm/prebuilt/*/bin)

for abi in $ABIS; do
  case $abi in
    arm64-v8a) triple=aarch64-linux-android21 ;;
    armeabi-v7a) triple=armv7a-linux-androideabi21 ;;
    x86) triple=i686-linux-android21 ;;
    x86_64) triple=x86_64-linux-android21 ;;
    *) echo "unsupported abi: $abi" >&2; exit 1 ;;
  esac
  b=$OUT/$abi
  cmake -S "$SRC/libjpeg-turbo" -B "$b" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-21 \
    -DCMAKE_BUILD_TYPE=Release \
    -DENABLE_SHARED=OFF -DENABLE_STATIC=ON -DWITH_TURBOJPEG=ON \
    -DWITH_SIMD=OFF -DWITH_JAVA=OFF -DWITH_FUZZ=OFF >/dev/null
  cmake --build "$b" --target turbojpeg-static >/dev/null

  mkdir -p "$ROOT/app/src/main/jniLibs/$abi"
  "$BIN/$triple-clang" -shared -fPIC -O2 \
    -I"$SRC/libjpeg-turbo" -I"$b" \
    "$SRC/yadb_jpeg.c" "$b/libturbojpeg.a" \
    -Wl,--exclude-libs,ALL -Wl,--gc-sections -s \
    -o "$ROOT/app/src/main/jniLibs/$abi/libyadb_jpeg.so"
  echo "$abi -> app/src/main/jniLibs/$abi/libyadb_jpeg.so"
done
