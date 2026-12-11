#!/usr/bin/env bash
set -euo pipefail
a="$(printf '%064d' 1)"
b="$(printf '%064d' 2)"
verify() { bash scripts/verify-cert-output.sh "$a"; }
test "$(printf 'Signer #1 certificate SHA-256 digest: %s\n' "$a" | verify)" = "$a"
test "$(printf 'V2 Signer: certificate SHA-256 digest: %s\nV3.0 Signer: certificate SHA-256 digest: %s\n' "$a" "$a" | verify)" = "$a"
test "$(printf 'Signer (minSdkVersion=24, maxSdkVersion=32) certificate SHA-256 digest: %s\n' "$a" | verify)" = "$a"
if printf 'Signer #1 certificate SHA-256 digest: %s\nSigner #2 certificate SHA-256 digest: %s\n' "$a" "$b" | verify; then exit 1; fi
if printf 'Signer #1 certificate SHA-256 digest: invalid\n' | verify; then exit 1; fi
if printf 'No certificate\n' | verify; then exit 1; fi
echo 'PASS: 6 certificate output fixtures'
