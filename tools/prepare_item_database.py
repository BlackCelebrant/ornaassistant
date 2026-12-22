#!/usr/bin/env python3
"""Fetch pinned data at BUILD TIME only; verify every file before packaging."""
import argparse
import hashlib
import json
import os
import ssl
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
LOCK = json.loads((ROOT / "tools/item-database-lock.json").read_text())
OUTPUT = ROOT / "app/build/generated/itemDatabaseAssets/databases"

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-dir", type=Path, help="Use a local database checkout instead of downloading")
    args = parser.parse_args()
    for lang, expected in LOCK["sha256"].items():
        target = OUTPUT / lang / "items.json"
        if target.is_file() and hashlib.sha256(target.read_bytes()).hexdigest() == expected:
            continue
        if args.source_dir:
            payload = (args.source_dir / lang / "items.json").read_bytes()
        else:
            url = f"https://raw.githubusercontent.com/Orna-tools/OA_Database/{LOCK['revision']}/{lang}/items.json"
            context = ssl.create_default_context(cafile=os.environ.get("SSL_CERT_FILE") or None)
            with urllib.request.urlopen(url, timeout=60, context=context) as response:
                payload = response.read(2_000_000)
        if hashlib.sha256(payload).hexdigest() != expected:
            raise RuntimeError(f"Unverified database file: {lang}")
        items = json.loads(payload)
        if not isinstance(items, list) or not items:
            raise ValueError(f"Invalid item database: {lang}")
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(payload)
        print(f"{lang}: {len(items)} items, verified")

if __name__ == "__main__":
    main()
