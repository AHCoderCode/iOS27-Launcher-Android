#!/usr/bin/env python3
"""Fail the build if the app manifest gains high-risk permissions or HOME handling."""
import sys
import xml.etree.ElementTree as ET

MANIFEST = "app/src/main/AndroidManifest.xml"
ANDROID = "{http://schemas.android.com/apk/res/android}"

FORBIDDEN_PERMISSIONS = {
    "android.permission.INTERNET",
    "android.permission.QUERY_ALL_PACKAGES",
    "android.permission.SYSTEM_ALERT_WINDOW",
    "android.permission.REQUEST_INSTALL_PACKAGES",
    "android.permission.RECEIVE_BOOT_COMPLETED",
    "android.permission.READ_SMS",
    "android.permission.SEND_SMS",
    "android.permission.READ_CONTACTS",
    "android.permission.WRITE_CONTACTS",
    "android.permission.READ_EXTERNAL_STORAGE",
    "android.permission.WRITE_EXTERNAL_STORAGE",
    "android.permission.MANAGE_EXTERNAL_STORAGE",
    "android.permission.BIND_ACCESSIBILITY_SERVICE",
    "android.permission.PACKAGE_USAGE_STATS",
}

def main() -> int:
    root = ET.parse(MANIFEST).getroot()
    found = {
        node.attrib.get(ANDROID + "name")
        for node in root.findall("uses-permission")
    }
    violations = sorted(found & FORBIDDEN_PERMISSIONS)
    if violations:
        print("Forbidden permissions found:", ", ".join(violations))
        return 1

    categories = {
        item.attrib.get(ANDROID + "name")
        for item in root.findall(".//category")
    }
    if "android.intent.category.HOME" in categories:
        print("The app must never register itself as the Android HOME launcher.")
        return 1

    if "android.intent.category.LAUNCHER" not in categories:
        print("The app must remain launchable from the normal app list.")
        return 1

    print("Manifest safety checks passed: no listed high-risk permissions and no HOME intent.")
    return 0

if __name__ == "__main__":
    sys.exit(main())
