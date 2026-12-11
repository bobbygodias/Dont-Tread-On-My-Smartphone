#!/usr/bin/env bash
set -euo pipefail
expected="${1:?Expected SHA-256 required}"
[[ "$expected" =~ ^[0-9a-f]{64}$ ]] || exit 2
count=0
while IFS= read -r line; do
  [[ "$line" == *"certificate SHA-256 digest:"* ]] || continue
  # Every reported certificate must match, including any unexpected additional signer.
  digest="${line##*certificate SHA-256 digest:}"
  digest="$(printf '%s' "$digest" | tr -d '[:space:]:' | tr '[:upper:]' '[:lower:]')"
  if [[ ! "$digest" =~ ^[0-9a-f]{64}$ || "$digest" != "$expected" ]]; then
    echo "Certificate mismatch or malformed digest: output rejected" >&2
    exit 1
  fi
  count=$((count+1))
done
[[ "$count" -gt 0 ]] || { echo "No certificate digest reported: output rejected" >&2; exit 1; }
printf '%s\n' "$expected"
