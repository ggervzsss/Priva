#!/usr/bin/python3
"""Local Linux signing for the named Priva release. Never creates or replaces a key."""
import argparse
import hashlib
import json
import os
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "app/build/outputs"
SDK = Path(os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME") or Path.home() / "Android/Sdk")
TOOLS = SDK / "build-tools/36.0.0"
APP = "app.priva.vault"
ALIAS = "priva-release"
KEY = Path.home() / ".local/share/priva/signing/priva-release.p12"
PIN = "e682c1a417a06fe934b92e436e51330dd60ec827d38f0c75c3495de8a9f93fa5"
BUNDLETOOL_SHA = "a099cfa1543f55593bc2ed16a70a7c67fe54b1747bb7301f37fdfd6d91028e29"
NAME = "Priva"
DEST = OUT / "signed/release"
BUNDLETOOL = "bundletool-all-1.18.3.jar"
BUNDLETOOL_URL = "https://github.com/google/bundletool/releases/download/1.18.3/" + BUNDLETOOL


def require(ok, reason):
    if not ok:
        raise SystemExit(reason)


def run(*args, capture=False, fd=None):
    return subprocess.run(args, cwd=ROOT, pass_fds=() if fd is None else (fd,),
                          stdin=subprocess.DEVNULL, check=True,
                          stdout=subprocess.PIPE if capture else None).stdout


def check_payload(before, after):
    with zipfile.ZipFile(before) as raw, zipfile.ZipFile(after) as signed:
        entries = set(raw.namelist())
        added = set(signed.namelist()) - entries
        require(len(entries) == len(raw.namelist()) and
                len(set(signed.namelist())) == len(signed.namelist()), "Duplicate ZIP entries")
        require(all(re.fullmatch(r"META-INF/(MANIFEST\.MF|[A-Z0-9_-]+\.(SF|RSA))", n)
                    for n in added), "Unexpected extra signed content")
        require(all(raw.read(n) == signed.read(n) for n in entries), "Signed payload changed")
        print(f"{after.name} matches all {len(entries)} original entries")


def verify_apk(path):
    report = run(TOOLS / "apksigner", "verify", "--verbose", "--print-certs", path,
                 capture=True).decode()
    require(re.findall(r"Signer #\d+ certificate SHA-256 digest: (\w+)", report) == [PIN],
            "Unexpected APK signing certificate")
    print(report.split("Signer #1 certificate DN:")[0], "SHA-256", PIN)


def bundletool(offline):
    override = os.getenv("BUNDLETOOL")
    jar = Path(override).resolve() if override else Path.home() / ".cache/priva" / BUNDLETOOL

    def verify(path):
        require(path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == BUNDLETOOL_SHA,
                f"Missing or unexpected bundletool binary at {path}")

    if not override and not jar.exists():
        require(not offline, f"Run bundleRelease online once or set BUNDLETOOL to {BUNDLETOOL}")
        jar.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=jar.parent) as tmp:
            download = Path(tmp) / BUNDLETOOL
            run("/usr/bin/curl", "-q", "-fsSL", "--proto", "=https", "--retry", "2",
                "--max-time", "180", "--output", download, BUNDLETOOL_URL)
            verify(download)
            download.replace(jar)
    verify(jar)
    return jar


def check_identity(fd):
    password_file = f"/proc/self/fd/{fd}"
    ks = ["-keystore", KEY, "-storetype", "PKCS12", "-storepass:file", password_file]
    cert = run("/usr/bin/keytool", "-exportcert", *ks, "-alias", ALIAS, capture=True, fd=fd)
    require(hashlib.sha256(cert).hexdigest() == PIN and
            cert == Path(__file__).with_name("release.der").read_bytes(), "Wrong signing key")
    print("Confirmed OS keyring access and pinned release identity", PIN, flush=True)
    return ks


def sign_apk(fd, directory, target, code, name):
    apks = list(directory.glob("*.apk"))
    require(len(apks) == 1, f"Expected a single APK in {directory}")
    source = apks[0]
    check = ROOT / "verification/check-apk.sh"
    run(check, source, code, name)
    run(TOOLS / "apksigner", "sign", "--ks", KEY, "--ks-key-alias", ALIAS,
        "--ks-pass", f"file:/proc/self/fd/{fd}", "--v4-signing-enabled", "false",
        "--out", target, source, fd=fd)
    verify_apk(target)
    run(check, target, code, name)
    check_payload(source, target)


def sign_bundle(fd, ks, jar, source, target, code, name):
    bt = ["/usr/bin/java", "-jar", jar]
    run(*bt, "validate", f"--bundle={source}", capture=True)
    config = run(*bt, "dump", "config", f"--bundle={source}", capture=True)
    require(b"PAGE_ALIGNMENT_16K" in config, "No 16 KB alignment request")
    for attr, expected in (("package", APP), ("android:versionCode", code),
                           ("android:versionName", name)):
        value = run(*bt, "dump", "manifest", f"--bundle={source}",
                    f"--xpath=/manifest/@{attr}", capture=True).decode().strip()
        require(value == expected, f"Unexpected bundle {attr} {value}")
    run("/usr/bin/jarsigner", *ks, "-sigalg", "SHA256withRSA", "-digestalg", "SHA-256",
        "-signedjar", target, source, ALIAS, fd=fd)
    run("/usr/bin/jarsigner", "-verify", "-strict", *ks, target, ALIAS, fd=fd)
    run(*bt, "validate", f"--bundle={target}", capture=True)
    check_payload(source, target)


def build_splits(fd, jar):
    """Generate local delivery samples with the same certificate as the direct APK."""
    aab = DEST / (NAME + ".aab")
    password_file = f"/proc/self/fd/{fd}"
    run("/usr/bin/jarsigner", "-verify", "-strict", "-keystore", KEY,
        "-storepass:file", password_file, aab, ALIAS, fd=fd)
    bt = ["/usr/bin/java", "-jar", jar]
    output = OUT / "validation" / NAME
    require(not output.exists(), "Archive the previous split validation directory first")
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent) as tmp:
        package = Path(tmp) / "local.apks"
        run(*bt, "build-apks", f"--bundle={aab}", f"--output={package}",
            f"--ks={KEY}", f"--ks-key-alias={ALIAS}", f"--ks-pass=file:{password_file}",
            "--max-threads=2", fd=fd)
        for api, abi in ((33, "arm64-v8a"), (36, "arm64-v8a"), (36, "x86_64")):
            spec = Path(tmp) / "spec.json"
            spec.write_text(json.dumps(dict(supportedAbis=[abi], supportedLocales=["en-US"],
                                            screenDensity=280, sdkVersion=api)))
            dest = Path(tmp) / "verified" / f"api{api}-{abi}"
            dest.mkdir(parents=True)
            run(*bt, "extract-apks", f"--apks={package}", f"--device-spec={spec}",
                f"--output-dir={dest}")
            libs = set()
            for part in sorted(dest.glob("*.apk")):
                print("Checking", dest.name, part.name, flush=True)
                run(TOOLS / "zipalign", "-c", "-P", "16", "4", part)
                verify_apk(part)
                with zipfile.ZipFile(part) as split, zipfile.ZipFile(DEST / (NAME + ".apk")) as apk:
                    for entry in split.namelist():
                        if entry.startswith("lib/") and entry.endswith(".so"):
                            require(entry.startswith(f"lib/{abi}/"), "Unexpected ABI")
                            require(split.read(entry) == apk.read(entry), "Changed native bytes")
                            libs.add(entry)
            with zipfile.ZipFile(DEST / (NAME + ".apk")) as apk:
                expected = {n for n in apk.namelist() if n.startswith(f"lib/{abi}/") and n.endswith(".so")}
                require(libs and libs == expected, "Incomplete native library delivery")
            print("Verified", api, abi, sorted(libs), flush=True)
        (Path(tmp) / "verified").rename(output)


def signing_password():
    try:
        import gi
        gi.require_version("Secret", "1")
        from gi.repository import GLib, Secret
    except (ImportError, ValueError):
        raise SystemExit("Install python3-gi and gir1.2-secret-1. See verification/stable/SIGNING.md")
    schema = Secret.Schema.new(APP + ".Signing", Secret.SchemaFlags.NONE, {
        "application": Secret.SchemaAttributeType.STRING, "alias": Secret.SchemaAttributeType.STRING})
    try:
        password = Secret.password_lookup_sync(schema, {"application": APP, "alias": ALIAS}, None)
    except GLib.Error:
        raise SystemExit("Unlock the desktop keyring for Priva signing. See verification/stable/SIGNING.md")
    require(password, "Priva signing password missing from Secret Service. See verification/stable/SIGNING.md")
    return password


def main():
    os.umask(0o077)
    parser = argparse.ArgumentParser(description=__doc__)
    modes = parser.add_mutually_exclusive_group(required=True)
    modes.add_argument("--check-key", action="store_true")
    modes.add_argument("--splits", action="store_true")
    modes.add_argument("artifact", nargs="?", choices=["apk", "aab"])
    parser.add_argument("source", nargs="?", type=Path)
    parser.add_argument("code", nargs="?")
    parser.add_argument("name", nargs="?")
    parser.add_argument("--offline", action="store_true")
    args = parser.parse_args()
    if args.artifact:
        require(args.source and args.code and args.name, "Missing Gradle artifact or version")
    require(KEY.is_file(), f"Missing Priva release key at {KEY}. See verification/stable/SIGNING.md")
    for path in (KEY.parent, KEY):
        require(not path.is_symlink() and path.stat().st_uid == os.getuid() and
                path.stat().st_mode & 0o077 == 0, "Check keystore ownership and permissions")
    jar = bundletool(args.offline) if args.splits or args.artifact == "aab" else None
    # Each child reads a fresh descriptor via procfs. No password in argv, environment or project.
    fd = os.memfd_create("priva")
    try:
        os.write(fd, (signing_password() + "\n").encode())
        os.lseek(fd, 0, 0)
        ks = check_identity(fd)
        if args.check_key:
            return
        if args.splits:
            build_splits(fd, jar)
            return
        DEST.mkdir(parents=True, exist_ok=True)
        output = DEST / f"{NAME}.{args.artifact}"
        with tempfile.TemporaryDirectory(dir=DEST) as tmp:
            target = Path(tmp) / output.name
            if args.artifact == "apk":
                sign_apk(fd, args.source, target, args.code, args.name)
            else:
                sign_bundle(fd, ks, jar, args.source, target, args.code, args.name)
            target.replace(output)
        print(f"Signed and verified Priva {args.name} ({args.code}) at {output}")
    finally:
        os.ftruncate(fd, 0)
        os.close(fd)


if __name__ == "__main__":
    try:
        main()
    except subprocess.CalledProcessError as error:
        raise SystemExit(f"Priva signing failed during {Path(error.cmd[0]).name} (exit {error.returncode})")
    except OSError as error:
        raise SystemExit(f"Priva signing failed: {error}")
