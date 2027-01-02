#!/usr/bin/env bash
# For the full-app Preview only. Use an isolated, disposable upstream checkout.
set -euo pipefail
root=$(git rev-parse --show-toplevel)
work=${RUNNER_TEMP:?}/cherry-litert
dest="$root/native-repo/preview"
revision=a38b9962f8f24a65b23d2d870770e43d7da2c8f6
test ! -e "$work"
test ! -e "$dest"
if [[ "${NATIVE_V2:?}" = true ]]; then
  # XNNPACK's ARM64 SME kernels require the compiler's arm_sme.h.
  ndk=29.0.14206865
  export ANDROID_NDK_HOME="${ANDROID_HOME:?}/ndk/$ndk"
  export ANDROID_NDK_ROOT="$ANDROID_NDK_HOME"
  if [[ ! -f "$ANDROID_NDK_HOME/source.properties" ]]; then
    "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install "ndk;$ndk"
  fi
  grep -F "$ndk" "$ANDROID_NDK_HOME/source.properties"
  compiler="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/clang"
  test -s "$("$compiler" -print-resource-dir)/include/arm_sme.h"
fi
git init -q "$work"
git -C "$work" fetch --depth=1 https://github.com/google-ai-edge/LiteRT-LM.git "$revision"
git -C "$work" checkout --detach FETCH_HEAD
test "$(git -C "$work" rev-parse HEAD)" = "$revision"
bash "$root/gradlew" --no-daemon -PcherryCollectAars=true :app:collectCherryRuntimePackages
packages="$root/app/build/cherry-runtime-packages.txt"
kt=kotlin/java/com/google/ai/edge/litertlm
if [[ "${NATIVE_V2:?}" = false ]]; then
  # Stock reference only. The AAR classes target Java 25, so compile the matching
  # upstream Kotlin source with the app and take only native libraries from it.
  mkdir -p "$dest/java/com/google/ai/edge/litertlm"
  python3 "$root/experiments/cherry-hybrid-collaboration/native-finish/runtime_libs.py" "$dest/jniLibs/arm64-v8a" stock "$packages"
  cp "$work/$kt"/*.kt "$dest/java/com/google/ai/edge/litertlm/"
  cp "$work/LICENSE" "$dest/LICENSE"
  sha256sum "$dest/jniLibs/arm64-v8a/"*.so
  echo stock > "$dest/mode"
  echo "$revision" > "$dest/revision"
  exit 0
fi
test "$NATIVE_V2" = true
python3 -B "$root/experiments/cherry-hybrid-collaboration/native-finish/bridge.py" "$work" > "$work/cherry.patch"
cd "$work"
git apply --check cherry.patch
git apply cherry.patch
test "$(git diff --name-only | wc -l)" -eq 5
target=//$kt/jni:litertlm_jni
test "$(cat .bazelversion)" = 7.6.1
cache="$root/.gradle/cherry-native"
mkdir -p "$cache"
binary="$cache/liblitertlm_jni.so"
if [[ ! -s "$binary" ]]; then
  bazel --batch build -c opt --config=android_arm64 --jobs=3 --strip=always "$target"
  built="bazel-bin/$kt/jni/liblitertlm_jni.so"
  if [[ ! -s "$built" ]]; then
    echo "Missing ARM64 output at $built" >&2
    ls -la "bazel-bin/$kt/jni" >&2
    exit 1
  fi
  cp "$built" "$binary"
  (cd "$cache"; sha256sum liblitertlm_jni.so > SHA256SUMS)
fi
(cd "$cache"; sha256sum -c SHA256SUMS)
readelf -h "$binary" | grep 'AArch64'
readelf -d "$binary" | grep 'NEEDED'
grep -aq 'onCherryStopV2' "$binary"
grep -q 'interface CherryStopCallback' "$kt/Session.kt"
mkdir -p "$dest/java/com/google/ai/edge/litertlm" "$dest/jniLibs/arm64-v8a"
cp "$kt"/*.kt "$dest/java/com/google/ai/edge/litertlm/"
cp "$binary" "$dest/jniLibs/arm64-v8a/liblitertlm_jni.so"
python3 "$root/experiments/cherry-hybrid-collaboration/native-finish/runtime_libs.py" "$dest/jniLibs/arm64-v8a" v2 "$packages"
cp LICENSE "$dest/LICENSE"
sha256sum cherry.patch "$binary" "$kt/Session.kt"
printf '%s\n' "$revision" > "$dest/revision"
echo v2 > "$dest/mode"
