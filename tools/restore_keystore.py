#!/usr/bin/env python3
"""Restore a release keystore from the SIGNING_KEY GitHub Actions secret.

Accepts standard or URL-safe Base64, wrapped lines, surrounding whitespace,
optional outer quotes, and an optional data:...;base64, prefix. The decoded
keystore is written with owner-only permissions. It never prints secret data.
"""
from __future__ import annotations

import base64
import binascii
import os
import sys
from pathlib import Path


def decode_secret(value: str) -> bytes:
    value = value.lstrip("\ufeff").strip()
    if len(value) >= 2 and value[0] == value[-1] and value[0] in {"'", '"'}:
        value = value[1:-1].strip()

    if value.lower().startswith("data:") and "," in value:
        header, payload = value.split(",", 1)
        if ";base64" not in header.lower():
            raise ValueError("SIGNING_KEY data URL is not marked as Base64.")
        value = payload

    compact = "".join(value.split()).replace("-", "+").replace("_", "/")
    if not compact:
        raise ValueError("SIGNING_KEY is empty after removing whitespace.")
    if len(compact) % 4 == 1:
        raise ValueError("SIGNING_KEY has an invalid Base64 length.")
    compact += "=" * (-len(compact) % 4)

    try:
        data = base64.b64decode(compact, validate=True)
    except (binascii.Error, ValueError) as exc:
        raise ValueError(
            "SIGNING_KEY is not valid Base64. Re-encode the original .jks file "
            "and replace the repository secret; do not paste raw keystore bytes, "
            "a PEM certificate, a filename, or terminal command text."
        ) from exc

    if not data:
        raise ValueError("SIGNING_KEY decoded to an empty keystore.")
    return data


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: restore_keystore.py <output-keystore-path>", file=sys.stderr)
        return 2
    secret = os.environ.get("SIGNING_KEY", "")
    try:
        payload = decode_secret(secret)
    except ValueError as exc:
        print(f"Keystore restore failed: {exc}", file=sys.stderr)
        return 1

    destination = Path(sys.argv[1])
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(payload)
    destination.chmod(0o600)
    print(f"Decoded release keystore to {destination} ({len(payload)} bytes).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
