#!/usr/bin/env python3
"""Capture les deux états du chip « serveur » de SpamGuard sur un téléphone réel.

Prérequis :
  - téléphone branché en USB, débogage USB autorisé, écran déverrouillé ;
  - APK construit : android/app/build/outputs/apk/debug/app-debug.apk ;
  - API hébergée joignable depuis le téléphone (HTTPS).

Sorties :
  captures/api-hebergee/serveur_en_ligne.png
  captures/api-hebergee/serveur_hors_ligne.png

Le script vérifie que SpamGuard a bien le focus avant chaque capture et restaure
le réseau (mode avion désactivé) à la fin.
"""
from __future__ import annotations

import os
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
APK = REPO / "android" / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"
OUT = REPO / "captures" / "api-hebergee"
PKG = "com.supptic.spamguard"
MAIN = f"{PKG}/.ui.MainActivity"


def find_adb() -> str:
    for candidate in (
        os.environ.get("ADB"),
        str(Path(os.environ.get("ANDROID_SDK_ROOT", "")) / "platform-tools" / "adb.exe"),
        str(Path(os.environ.get("LOCALAPPDATA", "")) / "Android" / "Sdk" / "platform-tools" / "adb.exe"),
    ):
        if candidate and Path(candidate).is_file():
            return candidate
    found = shutil.which("adb")
    if found:
        return found
    sys.exit("adb introuvable : définir la variable ADB ou ANDROID_SDK_ROOT.")


ADB = find_adb()
TMP = Path(tempfile.gettempdir())


def run(*args: str, timeout: int = 60) -> subprocess.CompletedProcess:
    return subprocess.run([ADB, *args], capture_output=True, timeout=timeout)


def sh(*args: str, timeout: int = 60) -> subprocess.CompletedProcess:
    return run("shell", *args, timeout=timeout)


def adb_out(*args: str, timeout: int = 60) -> str:
    return run(*args, timeout=timeout).stdout.decode("utf-8", "replace")


def dump() -> ET.Element:
    local = TMP / "ui_capture_finale.xml"
    for _ in range(5):
        sh("uiautomator", "dump", "/sdcard/ui_capture_finale.xml")
        if run("pull", "/sdcard/ui_capture_finale.xml", str(local)).returncode == 0:
            try:
                root = ET.parse(local).getroot()
                if len(list(root.iter("node"))) > 3:
                    return root
            except ET.ParseError:
                pass
        time.sleep(0.7)
    raise SystemExit("dump UI impossible")


def nodes(root: ET.Element, rid: str) -> list[ET.Element]:
    return [n for n in root.iter("node")
            if (n.get("resource-id") or "").endswith(":id/" + rid)]


def center(node: ET.Element) -> tuple[int, int]:
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds") or "")
    if not m:
        raise SystemExit("bounds illisibles")
    x1, y1, x2, y2 = map(int, m.groups())
    return (x1 + x2) // 2, (y1 + y2) // 2


def chip_text() -> str | None:
    found = nodes(dump(), "chipServeur")
    return (found[0].get("text") or "") if found else None


def wait_chip(expected: str, timeout: int = 30) -> str | None:
    end = time.time() + timeout
    last = None
    while time.time() < end:
        last = chip_text()
        if last and expected.lower() in last.lower():
            return last
        time.sleep(1)
    return last


def spamguard_has_focus() -> bool:
    out = adb_out("shell", "dumpsys", "window")
    tail = out.split("mCurrentFocus", 1)[-1][:200] if "mCurrentFocus" in out else ""
    return "spamguard" in tail


def ensure_awake() -> None:
    sh("input", "keyevent", "KEYCODE_WAKEUP")
    sh("wm", "dismiss-keyguard")
    sh("svc", "power", "stayon", "true")
    time.sleep(1)


def launch() -> None:
    sh("am", "force-stop", PKG)
    sh("am", "start", "-n", MAIN)
    time.sleep(5)
    if "mInputShown=true" in adb_out("shell", "dumpsys", "input_method"):
        sh("input", "keyevent", "4")
        time.sleep(1)


def screenshot(name: str) -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    path = OUT / name
    with open(path, "wb") as f:
        result = subprocess.run([ADB, "exec-out", "screencap", "-p"], stdout=f)
    if result.returncode != 0:
        raise SystemExit("screencap a échoué")
    data = path.read_bytes()
    if data[:8] != b"\x89PNG\r\n\x1a\n" or b"IEND" not in data[-16:]:
        raise SystemExit(f"PNG invalide : {path}")
    w, h = struct.unpack(">II", data[16:24])
    print(f"  {name}: {w}x{h}, {len(data)} octets")


def main() -> None:
    if "\tdevice" not in adb_out("devices"):
        sys.exit("Aucun téléphone en état 'device'. Vérifier le câble et le débogage USB.")
    if not APK.is_file():
        sys.exit(f"APK introuvable : {APK}\nLancer ./gradlew assembleDebug.")

    print("== installation ==")
    print(run("install", "-r", str(APK), timeout=180).stdout.decode("utf-8", "replace").strip())

    ensure_awake()
    sh("svc", "wifi", "enable")
    sh("svc", "data", "enable")
    sh("cmd", "connectivity", "airplane-mode", "disable")
    time.sleep(3)

    print("== état en ligne ==")
    launch()
    if not spamguard_has_focus():
        sys.exit("SpamGuard n'a pas le focus : capture annulée.")
    text = wait_chip("Serveur en ligne")
    print("  chip:", text)
    if "en ligne" not in (text or "").lower():
        sys.exit(f"chip pas vert : {text!r}")
    screenshot("serveur_en_ligne.png")

    print("== mode avion ==")
    if sh("cmd", "connectivity", "airplane-mode", "enable").returncode != 0:
        sh("settings", "put", "global", "airplane_mode_on", "1")
        sh("am", "broadcast", "-a", "android.intent.action.AIRPLANE_MODE", "--ez", "state", "true")
    time.sleep(6)
    launch()
    if not spamguard_has_focus():
        sys.exit("SpamGuard n'a pas le focus après le mode avion.")
    found = nodes(dump(), "chipServeur")
    if found:
        x, y = center(found[0])
        sh("input", "tap", str(x), str(y))
    text = wait_chip("Serveur hors ligne", timeout=35)
    print("  chip:", text)
    if "hors ligne" not in (text or "").lower():
        sys.exit(f"chip pas rouge : {text!r}")
    screenshot("serveur_hors_ligne.png")

    print("== restauration réseau ==")
    sh("cmd", "connectivity", "airplane-mode", "disable")
    time.sleep(6)
    sh("svc", "wifi", "enable")
    sh("svc", "data", "enable")
    launch()
    print("  chip final:", wait_chip("Serveur en ligne"))
    print("OK")


if __name__ == "__main__":
    main()
