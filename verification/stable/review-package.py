#!/usr/bin/env python3
"""Package only the named build inputs, public fixtures and release evidence."""
import hashlib
from pathlib import Path
import zipfile

root = Path(__file__).resolve().parents[2]
folder = root / "verification/stable"
out = root / "app/build/outputs"
signed = out / "signed/Priva-1.0.0"
release = out / "review/Priva-1.0.0-human-review.zip"

files = {}
def add(name, source=None):
    path = source if source is not None else root / name
    if not path.is_file() or path.is_symlink() or path.resolve() != path or name in files:
        raise ValueError(f"Check review input {name}")
    if any(s in name.lower() for s in ("keystore", ".jks", ".p12", ".key", "local.properties", ".env")):
        raise ValueError("Unexpected file type")
    files[name] = path

for name in (
    "settings.gradle.kts", "gradle.properties", "gradlew", "gradlew.bat",
    "gradle/libs.versions.toml", "gradle/wrapper/gradle-wrapper.properties",
    "gradle/wrapper/gradle-wrapper.jar", "app/build.gradle.kts",
    "verification/SECURITY.md", "verification/check-apk.sh", "verification/interop.py",
    "verification/rc1/recovery.sh", "verification/rc1/instrumentation.csv", "verification/rc1/recovery.csv",
    "verification/stable/REVIEW.md", "verification/stable/RESULTS.md",
    "verification/stable/release.der", "verification/stable/artifacts.sha256",
    "verification/stable/sign.py", "verification/stable/review-package.py", "verification/stable/runtime.csv",
):
    add(name)
for path in sorted((root / "app/src").rglob("*")):
    if path.is_dir():
        continue
    if path.suffix not in (".kt", ".xml", ".json", ".txt", ".ttf"):
        raise ValueError(f"Inspect source addition {path.name}")
    add(str(path.relative_to(root)))
for directory in ("transfer", "beta/transfer", "rc1/transfer", "stable/vectors"):
    for fixture in sorted((root / "verification" / directory).glob("*.priva.json")):
        add(str(fixture.relative_to(root)))
for extension in ("apk", "aab"):
    name = f"Priva-1.0.0.{extension}"
    add("artifacts/" + name, signed / name)
digest = lambda data: hashlib.sha256(data).hexdigest()
for line in (folder / "artifacts.sha256").read_text().splitlines():
    expected, name = line.split("  ", 1)
    if name not in files or digest(files[name].read_bytes()) != expected:
        raise ValueError("Check the release manifest")
release.parent.mkdir(parents=True, exist_ok=True)
manifest = []
with zipfile.ZipFile(release, "x", zipfile.ZIP_DEFLATED) as z:
    for name, path in sorted(files.items()):
        data = path.read_bytes()
        if b"PRIVATE " + b"KEY-----" in data or bytes(str(Path.home()) + "/", "utf-8") in data:
            raise ValueError(f"Inspect private material in {name}")
        z.write(path, name)
        manifest.append(f"{digest(data)}  {name}\n")
    z.writestr("SHA256SUMS", "".join(manifest))
with zipfile.ZipFile(release) as z:
    if z.testzip() or any(digest(z.read(n)) != digest(p.read_bytes()) for n,p in files.items()):
        raise ValueError("Archive integrity check failed")
print(len(files), "inputs verified")
print("Source and artifact manifest SHA-256", digest("".join(manifest).encode()))
print("Review archive SHA-256", digest(release.read_bytes()))
