#!/usr/bin/env bash
# Sign an unsigned, aligned APK with an owner-controlled key.
# No keys/passwords on command line or in repository. Never sign another package.
set -euo pipefail
umask 077
if [[ $# != 3 ]]; then
  echo "Usage: sign-apk.sh unsigned.apk output.apk preview|release" >&2
  exit 2
fi
input="$1"; output="$2"; channel="$3"
case "$channel" in
  preview) expected=org.donttreadonmysmartphone.app.preview ;;
  release) expected=org.donttreadonmysmartphone.app ;;
  *) echo "Unknown channel" >&2; exit 2 ;;
esac
: "${DTOMS_KEYSTORE:?Owner keystore file required}"
: "${DTOMS_KEY_ALIAS:?Owner key alias required}"
: "${DTOMS_KEYSTORE_PASSWORD:?Keystore password required}"
: "${DTOMS_KEY_PASSWORD:?Key password required}"
: "${DTOMS_CERT_SHA256:?Expected SHA-256 certificate digest required}"
export DTOMS_KEYSTORE_PASSWORD DTOMS_KEY_PASSWORD
expected_cert="$(printf '%s' "$DTOMS_CERT_SHA256" | tr -d ':' | tr '[:upper:]' '[:lower:]')"
[[ "$expected_cert" =~ ^[0-9a-f]{64}$ ]] || { echo "Invalid pinned certificate digest" >&2; exit 2; }
[[ -f "$input" && -f "$DTOMS_KEYSTORE" && ! -e "$output" ]] || { echo "Input/key absent or output already exists" >&2; exit 2; }
[[ "$input" != "$output" ]] || exit 2
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
[[ -n "$sdk" ]] || { echo "Android SDK location required" >&2; exit 2; }
tools="$(find "$sdk/build-tools" -name apksigner -type f | sort -V | tail -n 1 | xargs -r dirname)"
[[ -x "$tools/apksigner" && -x "$tools/aapt" && -x "$tools/zipalign" ]] || exit 2
manifest="$("$tools/aapt" dump xmltree "$input" AndroidManifest.xml)"
if grep -Ei 'moe\.shizuku|rikka\.shizuku|android:debuggable.*0xffffffff' <<< "$manifest"; then
  echo "Unexpected manifest in distribution channel" >&2; exit 1
fi
badging="$("$tools/aapt" dump badging "$input")"
grep -F "package: name='$expected'" <<< "$badging" >/dev/null || { echo "Wrong application ID" >&2; exit 1; }
if "$tools/apksigner" verify "$input" >/dev/null 2>&1; then
  echo "Refusing to re-sign an already signed APK" >&2; exit 1
fi
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
"$tools/zipalign" -P 16 -f 4 "$input" "$tmp/aligned.apk"
"$tools/apksigner" sign --ks "$DTOMS_KEYSTORE" --ks-key-alias "$DTOMS_KEY_ALIAS" \
  --ks-pass env:DTOMS_KEYSTORE_PASSWORD --key-pass env:DTOMS_KEY_PASSWORD \
  --v2-signing-enabled true --v3-signing-enabled true \
  --out "$tmp/signed.apk" "$tmp/aligned.apk"
verified="$("$tools/apksigner" verify --verbose --print-certs "$tmp/signed.apk")"
grep -F 'Verified using v2 scheme (APK Signature Scheme v2): true' <<< "$verified" >/dev/null
actual="$(sed -n 's/^Signer #1 certificate SHA-256 digest:[[:space:]]*//p' <<< "$verified" | tr -d '[:space:]:' | tr '[:upper:]' '[:lower:]')"
[[ "$actual" == "$expected_cert" ]] || { printf "Certificate mismatch: output rejected. Expected SHA-256: %s; observed SHA-256: %s\n" "$expected_cert" "${actual:-unparsed}" >&2; exit 1; }
[[ "$(grep -c '^Signer #[0-9]* certificate SHA-256 digest:' <<< "$verified")" == 1 ]] || exit 1
"$tools/zipalign" -c -P 16 4 "$tmp/signed.apk" >/dev/null
cp --no-clobber "$tmp/signed.apk" "$output"
sha256sum "$output"
echo "Verified certificate SHA-256: $actual"
