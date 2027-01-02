"""Build discovery metadata from one immutable winget-pkgs ZIP. No installer is fetched."""
import gzip
import json
import re
import sys
import time
import zipfile
from pathlib import Path
from urllib.parse import urlsplit

import yaml

ID = re.compile(r"[A-Za-z0-9_-]+(?:\.[A-Za-z0-9_-]+)+")
VERSION = re.compile(r"[0-9]{1,10}(?:\.[0-9]{1,10}){0,7}")
ROOT = Path(__file__).resolve().parents[1]


def text(value, limit=120):
    if not isinstance(value, str) or len(value) > limit or not value.isprintable() or "<" in value:
        return ""
    return value.strip()


def website(value):
    value = text(value, 400)
    if not re.fullmatch(r"https://[A-Za-z0-9.-]+(?:/[^\s\\?#]*)?", value):
        return ""
    host = urlsplit(value).hostname
    if not re.fullmatch(r"(?:[\w-]+\.)+[a-z]{2,24}", host) or host.endswith((".local", ".internal", ".localhost", ".invalid")):
        return ""
    return value


def read(z, path, package, version):
    if path not in z.NameToInfo or z.getinfo(path).file_size > 512_000:
        return {}
    try:
        doc = yaml.load(z.read(path), Loader=yaml.CBaseLoader)
    except (ValueError, yaml.YAMLError):
        return {}
    if not isinstance(doc, dict) or doc.get("PackageIdentifier") != package or doc.get("PackageVersion") != version:
        return {}
    return doc


def installers(doc, trusted):
    result = {}
    for row in doc.get("Installers", []):
        if not isinstance(row, dict):
            continue
        info = {**doc, **row}
        arch = info.get("Architecture")
        kind = info.get("InstallerType")
        scope = info.get("Scope", "unspecified")
        url = text(info.get("InstallerUrl"), 1200)
        sha = text(info.get("InstallerSha256")).lower()
        if info.get("InstallerLocale", "en-US") not in ("en-US", "zh-CN"):
            continue
        if not any(url.startswith(p) for p in trusted["downloadPrefixes"]) or not re.fullmatch("[0-9a-f]{64}", sha):
            continue
        # Only previously approved architecture, scope and installer-type combinations.
        if not any((arch, scope, kind) == (i["architecture"], i["scope"], i["type"]) for i in trusted["installers"]):
            continue
        result.setdefault((arch, scope, kind), dict(architecture=arch, scope=scope, type=kind, url=url, sha256=sha))
    return list(result.values())


def release_options(doc, home):
    # Same GitHub project in the community homepage and the release asset.
    project = re.fullmatch(r"https://github\.com/([\w.-]+)/([\w.-]+)/?", home, re.ASCII)
    if not project:
        return []
    prefix = home.rstrip("/") + "/releases/download/"
    options = {}
    for row in doc["Installers"]:
        if not isinstance(row, dict):
            continue
        info = {**doc, **row}
        url = text(info.get("InstallerUrl"), 600)
        sha = text(info.get("InstallerSha256")).lower()
        arch = text(info.get("Architecture"))
        kind = text(info.get("InstallerType"))
        scope = text(info.get("Scope", "unspecified"))
        if arch not in ("x64", "x86", "arm64", "neutral") or scope not in ("machine", "user", "unspecified"):
            continue
        if kind not in ("exe", "inno", "nullsoft", "burn", "msi", "wix") or not re.fullmatch("[0-9a-f]{64}", sha):
            continue
        if info.get("InstallerLocale", "en-US") not in ("en-US", "zh-CN"):
            continue
        ext = "msi" if kind in ("msi", "wix") else "exe"
        if not url.startswith(prefix) or not re.fullmatch(r"[A-Za-z0-9_+.-]+/[A-Za-z0-9_+.-]+\."+ext, url[len(prefix):], re.I):
            continue
        if ".." in url or "/./" in url:
            continue
        options.setdefault((arch, scope, ext), dict(architecture=arch, scope=scope, type=kind, url=url, sha256=sha))
    return list(options.values())


def generate(z, commit):
    if not re.fullmatch("[a-f0-9]{40}", commit) or z.comment.decode() != commit:
        raise ValueError("Unexpected Git archive revision")
    base = json.loads((ROOT / "src/main/resources/catalog.json").read_text(encoding="utf8"))
    curated = {s["id"]: s for s in base["software"]}
    versions = {}
    ids = set()
    count = 0
    for path in z.NameToInfo:
        if not path.endswith(".installer.yaml") or "/manifests/" not in path:
            continue
        count += 1
        directory, version, filename = path.rsplit("/", 2)
        package = filename.removesuffix(".installer.yaml")
        if len(package) > 128 or not ID.fullmatch(package):
            continue
        ids.add(package.lower())
        if not VERSION.fullmatch(version) or not directory.endswith("/" + package.replace(".", "/")):
            continue
        key = tuple(map(int, version.split(".")))
        group = versions.setdefault(package.lower(), [])
        group.append((key, package, version, path))
    entries = []
    for group in versions.values():
        key, package, version, path = max(group)
        prefix = path.removesuffix(".installer.yaml")
        meta = read(z, prefix + ".yaml", package, version)
        lang = text(meta.get("DefaultLocale"))
        if not re.fullmatch("[a-zA-Z-]+", lang):
            continue
        local = read(z, prefix + ".locale." + lang + ".yaml", package, version)
        name, publisher = text(local.get("PackageName")), text(local.get("Publisher"))
        if not name or not publisher:
            continue
        zh = read(z, prefix + ".locale.zh-CN.yaml", package, version)
        aliases = sorted({text(zh.get("PackageName")), text(local.get("Moniker"))} - {"", name})
        home = website(local.get("PackageUrl")) or website(local.get("PublisherUrl"))
        doc = read(z, path, package, version)
        if not isinstance(doc.get("Installers"), list) or not doc["Installers"]:
            continue
        codes = set()
        for item in [doc] + doc["Installers"]:
            if not isinstance(item, dict):
                continue
            code = text(item.get("ProductCode"))
            if re.fullmatch(r"\{[\da-fA-F-]{36}\}", code):
                codes.add(code.upper())
        row = dict(id=package, name=name, publisher=publisher, version=version, aliases=aliases,
                   home=home, path=path.split("/manifests/",1)[1], codes=sorted(codes)[:24])
        if package in curated and package not in ("Inkscape.Inkscape", "Audacity.Audacity"):
            row["installers"] = installers(doc, curated[package])
        elif package not in curated:
            options = release_options(doc, home)
            if options:
                row["assets"] = options
        entries.append(row)
    print(f"manifest versions {count}, unique IDs {len(ids)}, indexed {len(entries)}", flush=True)
    if len(entries) < 5000 or len(entries) < .5 * len(ids):
        raise ValueError("Incomplete snapshot")
    return dict(schema=1, issued=int(time.time()), commit=commit, raw=count, unique=len(ids), entries=entries)


if __name__ == "__main__":
    with zipfile.ZipFile(sys.argv[1]) as source:
        feed = generate(source, sys.argv[2])
    data = json.dumps(feed, ensure_ascii=False, separators=(",", ":")).encode()
    packed = gzip.compress(data, compresslevel=6, mtime=0)
    if len(packed) > 8_000_000 or len(data) > 32_000_000:
        raise ValueError("Snapshot exceeds client limits")
    Path(sys.argv[3]).write_bytes(packed)
    print(f"{len(data)} bytes, {len(packed)} compressed")
