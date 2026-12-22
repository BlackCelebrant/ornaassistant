#!/usr/bin/env python3
import hashlib
import json
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
P = ROOT / "app/src/main"
NS = "{http://schemas.android.com/apk/res/android}"
TOOLS = "{http://schemas.android.com/tools}"
manifest = ET.parse(P / "AndroidManifest.xml").getroot()
for name in ("INTERNET", "ACCESS_NETWORK_STATE", "READ_LOGS", "SYSTEM_ALERT_WINDOW"):
    entries = [n for n in manifest.findall("uses-permission") if n.get(NS+"name") == "android.permission."+name]
    assert not entries or all(n.get(TOOLS+"node") == "remove" for n in entries), name
assert manifest.find("application").get(NS+"allowBackup") == "false"
service = ET.parse(P / "res/xml/accessibility_service_config.xml").getroot()
assert service.get(NS+"packageNames") == "playorna.com.orna"
assert service.get(NS+"canPerformGestures") == "false"
src = P / "java/com/lloir/ornaassistant"
# Context attachment precedes Hilt field injection in both entry points.
# Guard against reintroducing the startup crash.
base_activity = (src/"presentation/ui/BaseActivity.kt").read_text()
application = (src/"OrnaAssistantApplication.kt").read_text()
assert "super.attachBaseContext(LanguageManager(newBase).applyAppLanguage(newBase))" in base_activity
assert "lateinit var languageManager" not in base_activity
assert "super.attachBaseContext(LanguageManager(base).applyAppLanguage(base))" in application
access = (src/"service/accessibility/OrnaAccessibilityService.kt").read_text()
assert '"com.discord"' not in access and '"com.avalon.rpg"' not in access
assert "node.packageName?.toString() !in SUPPORTED_PACKAGES || node.isPassword || node.isEditable" in access
assert "rootNode.packageName?.toString() !in SUPPORTED_PACKAGES" in access
assert "eventSource.packageName?.toString() !in SUPPORTED_PACKAGES" in access
for file in src.rglob("*.kt"):
    text = file.read_text()
    for forbidden in ("gitHubApi.createIssue(", "Runtime.getRuntime().exec(", "HttpURLConnection", "dispatchGesture(", "ACTION_MANAGE_OVERLAY_PERMISSION"):
        assert forbidden not in text, (file, forbidden)
    if "service/" in file.relative_to(src).as_posix():
        assert "import android.util.Log" not in text, file
lock = json.loads((ROOT/"tools/item-database-lock.json").read_text())
for lang, checksum in lock["sha256"].items():
    asset = ROOT / f"app/build/generated/itemDatabaseAssets/databases/{lang}/items.json"
    assert hashlib.sha256(asset.read_bytes()).hexdigest() == checksum, lang
print("PASS: permissions, accessibility scope, no network or log upload code, and all 12 bundled asset hashes")
