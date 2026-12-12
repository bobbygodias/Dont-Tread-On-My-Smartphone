#!/usr/bin/env python3
"""Offline owner-controlled APK signing identity. Never execute in CI."""
import argparse
import getpass
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("channel", choices=("preview", "release"))
    parser.add_argument("directory", type=Path, help="new PRIVATE directory outside the repository")
    args = parser.parse_args()
    if os.environ.get("CI") or os.environ.get("GITHUB_ACTIONS"):
        parser.error("Run only on an owner-controlled machine, never in CI")
    keytool = shutil.which("keytool")
    if not keytool:
        parser.error("JDK keytool is required")
    dest = args.directory.expanduser().resolve()
    if dest.exists():
        parser.error("Destination already exists; refusing to overwrite")
    if any((p / ".git").exists() for p in (dest, *dest.parents)):
        parser.error("Choose a directory outside any Git repository")
    if not sys.stdin.isatty():
        parser.error("An interactive terminal is required")
    password = getpass.getpass("New keystore password (minimum 16 characters): ")
    if len(password) < 16 or password != getpass.getpass("Repeat password: "):
        parser.error("Passwords do not match or are too short")
    os.umask(0o077)
    dest.mkdir(mode=0o700, parents=False, exist_ok=False)
    key = dest / "owner.p12"
    cert = dest / "certificate.der"
    alias = "dtoms-" + args.channel
    env = os.environ.copy()
    env["DTOMS_NEW_KEY_PASSWORD"] = password
    try:
        subprocess.run([keytool, "-genkeypair", "-storetype", "PKCS12",
            "-keystore", str(key), "-storepass:env", "DTOMS_NEW_KEY_PASSWORD",
            "-keypass:env", "DTOMS_NEW_KEY_PASSWORD", "-alias", alias,
            "-keyalg", "RSA", "-keysize", "3072", "-validity", "10950",
            "-dname", "CN=Dont-Tread-On-My-Smartphone " + args.channel.upper(),
            "-noprompt"], env=env, check=True)
        subprocess.run([keytool, "-exportcert", "-storetype", "PKCS12",
            "-keystore", str(key), "-storepass:env", "DTOMS_NEW_KEY_PASSWORD",
            "-alias", alias, "-file", str(cert)], env=env, check=True)
        digest = hashlib.sha256(cert.read_bytes()).hexdigest()
        (dest / "CERT-SHA256.txt").write_text(digest + "\n", encoding="ascii")
        (dest / "KEY-ALIAS.txt").write_text(alias + "\n", encoding="ascii")
    finally:
        env.pop("DTOMS_NEW_KEY_PASSWORD", None)
        password = None
    print("Public certificate SHA-256:", digest)
    print("Alias:", alias)
    print("Encrypted keystore created. Back it up securely before signing.")
    print("Never upload owner.p12 or its password to the public repository or chat.")

if __name__ == "__main__":
    main()
