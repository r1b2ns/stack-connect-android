#!/usr/bin/env python3
"""Copies the few texts that Android itself shows (launcher, widget picker) from the shared texts to Android resources.

The shared texts are Compose resources, which the system cannot read. Run it again after `convert.py`:
    python3 tools/localization/system_strings.py
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SHARED = ROOT / "shared/core/resources/src/commonMain/composeResources"
HEADER = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Written by tools/localization/system_strings.py. Do not edit. -->\n<resources>\n'

WIDGETS = {
    "widget_in_review": "in_review_2677",
    "widget_in_review_about": "widget_apps_waiting_on_app_store_or_google_play",
    "widget_awaiting_release": "awaiting_release",
    "widget_awaiting_release_about": "widget_approved_releases_and_staged_rollouts",
    "widget_recent_reviews": "recent_reviews",
    "widget_recent_reviews_about": "widget_latest_customer_reviews_across_your_apps",
    "widget_realtime": "realtime_users",
    "widget_realtime_about": "widget_users_in_the_last_30_minutes_of_a",
    "widget_active_users": "active_users",
    "widget_active_users_about": "widget_daily_weekly_and_monthly_active_users_of",
    "widget_stability": "now_widget_title_stability",
    "widget_stability_about": "widget_crash_free_users_of_a_firebase_project",
}
SHORTCUTS = {
    "shortcut_reviews": "reviews",
    "shortcut_new_project": "new_project",
}
TARGETS = {
    ROOT / "shared/feature/now/src/androidMain/res": WIDGETS,
    ROOT / "androidApp/src/main/res": SHORTCUTS,
}


def read(folder: Path) -> dict[str, str]:
    text = "".join(path.read_text(encoding="utf-8") for path in sorted(folder.glob("strings*.xml")))
    return dict(re.findall(r'<string name="(\w+)">(.*?)</string>', text, re.S))


def files() -> dict[Path, str]:
    """Every file with the text it must have."""
    result = {}
    for target, texts in TARGETS.items():
        for folder in sorted(SHARED.glob("values*")):
            shared = read(folder)
            lines = [
                f'    <string name="{name}">{escaped(shared[key])}</string>\n' for name, key in texts.items() if key in shared
            ]
            if lines:
                result[target / folder.name / "system_strings.xml"] = HEADER + "".join(lines) + "</resources>\n"
    return result


def escaped(text: str) -> str:
    return re.sub(r"(?<!\\)(['\"])", r"\\\1", text)


if __name__ == "__main__":
    for path, text in files().items():
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
