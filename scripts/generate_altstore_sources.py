#!/usr/bin/env python3
"""Generate AltStore / SideStore source feeds (apps.json & apps-pre.json) from GitHub Releases."""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import urllib.request
from pathlib import Path
from typing import Any

DEFAULT_REPO = "Costben/COBO"
DEFAULT_BRANCH = "main"
MIN_OS_VERSION = "17.0"
APP_BUNDLE_ID = "com.cobo.app"
APP_NAME = "Cobo"
DEVELOPER_NAME = "Costben"
TINT_COLOR = "1F6FEB"

SUBTITLE = "第三方微博多端客户端"
APP_DESCRIPTION = (
    "第三方微博多端客户端（Android & iOS），基于 Kotlin Multiplatform + "
    "Compose Multiplatform 与 COUI 17 设计语言打造。"
)

SCREENSHOT_PATHS = [
    "docs/images/feed.jpg",
    "docs/images/detail.jpg",
    "docs/images/menu.jpg",
    "docs/images/viewer.jpg",
    "docs/images/video.jpg",
    "docs/images/profile.jpg",
]
ICON_PATH = "iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png"


def run_cmd(args: list[str], cwd: Path) -> str | None:
    proc = subprocess.run(
        args,
        cwd=str(cwd),
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        check=False,
    )
    if proc.returncode != 0:
        return None
    return proc.stdout


def fetch_releases_via_api(repo: str) -> list[dict[str, Any]]:
    gh_out = run_cmd(
        ["gh", "api", "--paginate", "--slurp", f"repos/{repo}/releases?per_page=100"],
        Path.cwd(),
    )
    if gh_out:
        pages = json.loads(gh_out)
        releases: list[dict[str, Any]] = []
        for page in pages:
            if isinstance(page, list):
                releases.extend(page)
            elif isinstance(page, dict):
                releases.append(page)
        return releases

    token = os.environ.get("GH_TOKEN") or os.environ.get("GITHUB_TOKEN") or ""
    releases = []
    page_num = 1
    while True:
        url = f"https://api.github.com/repos/{repo}/releases?per_page=100&page={page_num}"
        req = urllib.request.Request(
            url,
            headers={
                "Accept": "application/vnd.github+json",
                "User-Agent": "cobo-altstore-source-generator",
                **({"Authorization": f"Bearer {token}"} if token else {}),
            },
        )
        with urllib.request.urlopen(req, timeout=30) as resp:
            batch = json.loads(resp.read().decode("utf-8"))
        if not batch:
            break
        releases.extend(batch)
        if len(batch) < 100:
            break
        page_num += 1
    return releases


def parse_xcconfig_at_tag(tag: str, repo_root: Path) -> tuple[str | None, str | None]:
    content = run_cmd(
        ["git", "show", f"{tag}:iosApp/Configuration/Config.xcconfig"],
        repo_root,
    )
    if not content:
        return None, None
    marketing = None
    build = None
    for line in content.splitlines():
        line = line.strip()
        if line.startswith("MARKETING_VERSION="):
            marketing = line.split("=", 1)[1].strip()
        elif line.startswith("CURRENT_PROJECT_VERSION="):
            build = line.split("=", 1)[1].strip()
    return marketing, build


def parse_version_from_body(body: str) -> tuple[str | None, str | None]:
    match = re.search(r"versionCode\s+(\d+)\s*/\s*versionName\s+([^\s\r\n]+)", body)
    if not match:
        return None, None
    return match.group(2).strip(), match.group(1).strip()


def clean_release_notes(body: str, fallback_title: str) -> str:
    lines: list[str] = []
    for raw_line in (body or "").splitlines():
        stripped = raw_line.strip()
        if not lines and not stripped:
            continue
        if re.match(r"^#{1,3}\s+Cobo\b", stripped):
            continue
        if re.match(r"^versionCode\s+\d+\s*/\s*versionName\s+\S+", stripped):
            continue
        if stripped == "---":
            continue
        lines.append(raw_line.rstrip())
    text = "\n".join(lines).strip()
    return text or fallback_title


def build_version_entry(release: dict[str, Any], repo_root: Path) -> dict[str, Any] | None:
    if release.get("draft"):
        return None

    ipa_assets = [
        asset
        for asset in release.get("assets", [])
        if str(asset.get("name", "")).lower().endswith(".ipa")
    ]
    if not ipa_assets:
        return None

    asset = ipa_assets[0]
    tag = str(release.get("tag_name", "")).strip()
    if not tag:
        return None

    body = str(release.get("body") or "")
    marketing, build = parse_xcconfig_at_tag(tag, repo_root)
    body_ver, body_build = parse_version_from_body(body)

    version = marketing or body_ver or tag.lstrip("v")
    build_version = build or body_build or "1"

    published_at = str(
        release.get("published_at") or release.get("created_at") or ""
    ).strip()
    title = str(release.get("name") or tag).strip()

    entry: dict[str, Any] = {
        "version": version,
        "buildVersion": build_version,
        "date": published_at,
        "localizedDescription": clean_release_notes(body, title),
        "downloadURL": str(asset["browser_download_url"]),
        "size": int(asset["size"]),
        "minOSVersion": MIN_OS_VERSION,
    }
    return entry


def sort_key(entry: dict[str, Any]) -> tuple[str, int]:
    build_raw = str(entry.get("buildVersion", "0"))
    build_num = int(build_raw) if build_raw.isdigit() else 0
    return (str(entry.get("date", "")), build_num)


def build_source_payload(
    *,
    repo: str,
    branch: str,
    filename: str,
    source_name: str,
    identifier: str,
    versions: list[dict[str, Any]],
) -> dict[str, Any]:
    raw_base = f"https://raw.githubusercontent.com/{repo}/{branch}"
    latest = versions[0] if versions else None

    app_obj: dict[str, Any] = {
        "name": APP_NAME,
        "bundleIdentifier": APP_BUNDLE_ID,
        "developerName": DEVELOPER_NAME,
        "subtitle": SUBTITLE,
        "localizedDescription": APP_DESCRIPTION,
        "iconURL": f"{raw_base}/{ICON_PATH}",
        "tintColor": TINT_COLOR,
        "screenshotURLs": [f"{raw_base}/{path}" for path in SCREENSHOT_PATHS],
        "versions": versions,
    }
    if latest is not None:
        # Top-level fields ensure compatibility with SideStore and AltStore v1 parsers.
        app_obj["version"] = latest["version"]
        app_obj["buildVersion"] = latest["buildVersion"]
        app_obj["versionDate"] = latest["date"]
        app_obj["versionDescription"] = latest["localizedDescription"]
        app_obj["downloadURL"] = latest["downloadURL"]
        app_obj["size"] = latest["size"]

    return {
        "name": source_name,
        "identifier": identifier,
        "sourceURL": f"{raw_base}/{filename}",
        "apps": [app_obj] if versions else [],
        "news": [],
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", default=os.environ.get("GITHUB_REPOSITORY", DEFAULT_REPO))
    parser.add_argument("--branch", default=DEFAULT_BRANCH)
    parser.add_argument("--out-dir", default=".")
    parser.add_argument("--releases-json", default="")
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent
    out_dir = Path(args.out_dir).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)

    if args.releases_json:
        releases = json.loads(Path(args.releases_json).read_text(encoding="utf-8"))
    else:
        releases = fetch_releases_via_api(args.repo)

    stable_versions: list[dict[str, Any]] = []
    all_versions: list[dict[str, Any]] = []

    for rel in releases:
        entry = build_version_entry(rel, repo_root)
        if entry is None:
            continue
        all_versions.append(entry)
        if not rel.get("prerelease"):
            stable_versions.append(entry)

    stable_versions.sort(key=sort_key, reverse=True)
    all_versions.sort(key=sort_key, reverse=True)

    stable_payload = build_source_payload(
        repo=args.repo,
        branch=args.branch,
        filename="apps.json",
        source_name="Cobo",
        identifier="com.cobo.source",
        versions=stable_versions,
    )
    pre_payload = build_source_payload(
        repo=args.repo,
        branch=args.branch,
        filename="apps-pre.json",
        source_name="Cobo (Pre-release)",
        identifier="com.cobo.source.pre",
        versions=all_versions,
    )

    (out_dir / "apps.json").write_text(
        json.dumps(stable_payload, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    (out_dir / "apps-pre.json").write_text(
        json.dumps(pre_payload, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    print(
        f"Generated apps.json ({len(stable_versions)} versions) and "
        f"apps-pre.json ({len(all_versions)} versions)."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
