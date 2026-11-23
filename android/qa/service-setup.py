"""Provision the local debug install before opening Travel Journal."""

import argparse
import json
import os
from pathlib import Path
import re
import subprocess
from uuid import uuid4


ANDROID = Path(__file__).resolve().parents[1]
PACKAGE = "me.travel.journal"
TEST_APK = ANDROID / "build/outputs/apk/androidTest/debug/TravelJournal-debug-androidTest.apk"
MAIN_APK = ANDROID / "build/outputs/apk/debug/TravelJournal-debug.apk"
SDK_KEY_NAME = "AMAP_ANDROID_SDK_KEY"


def saved_sdk_key():
    if os.name != "nt":
        return ""
    import winreg

    try:
        with winreg.OpenKey(winreg.HKEY_CURRENT_USER, "Environment") as user_env:
            return winreg.QueryValueEx(user_env, SDK_KEY_NAME)[0]
    except FileNotFoundError:
        return ""


def settings():
    env_file = ANDROID.parent / ".env"
    dotenv = {}
    if env_file.exists():
        for line in env_file.read_text(encoding="utf-8-sig").splitlines():
            field = re.fullmatch(r"\s*(?:export\s+)?([A-Za-z_]\w*)\s*=\s*(.*)", line)
            if field:
                name, value = field.groups()
                dotenv[name] = value.split(" #", 1)[0].strip().strip("\"'")
    credentials = {
        "DeepSeek": os.environ.get("DEEPSEEK_API_KEY", "").strip(),
        "AMapWeb": (os.environ.get("AMAP_WEB_SERVICE_KEY") or dotenv.get("AMAP_WEB_SERVICE_KEY", "")).strip(),
        "AMapSdk": (os.environ.get(SDK_KEY_NAME) or saved_sdk_key() or dotenv.get(SDK_KEY_NAME, "")).strip(),
    }
    model = os.environ.get("DEEPSEEK_MODEL") or dotenv.get("DEEPSEEK_MODEL") or "deepseek-flash"
    return credentials, model.strip()


def provision(args, credentials, model):
    adb = [args.adb, "-s", args.serial]

    def invoke(*parts, timeout=12):
        return subprocess.run(adb + list(parts), capture_output=True, text=True, encoding="utf-8", timeout=timeout)

    user = str(args.user)
    if invoke("get-state").stdout.strip() != "device":
        raise SystemExit("Target is offline or awaiting ADB authorization.")
    if not TEST_APK.is_file():
        raise SystemExit("Build the local QA APK before deploying service configuration.")
    if args.install:
        result = invoke("install", "--user", user, "-r", str(MAIN_APK), timeout=90)
        if result.returncode or "Success" not in result.stdout.splitlines():
            raise SystemExit("Main APK install did not succeed. Check the device installer.")
    if invoke("shell", "run-as", PACKAGE, "--user", user, "id").returncode:
        raise SystemExit("The target user needs the debuggable Travel Journal APK installed and unlocked.")
    result = invoke("install", "--user", user, "-r", "-t", str(TEST_APK), timeout=90)
    if result.returncode or "Success" not in result.stdout.splitlines():
        raise SystemExit("QA APK install did not succeed. Check the device installer.")

    setup_id = uuid4().hex
    fifo = f"cache/service-setup-{setup_id}"
    app_shell = adb + ["shell", "-T", "run-as", PACKAGE, "--user", user]
    subprocess.run(app_shell + ["mkdir", "-p", "cache"], check=True, timeout=12)
    subprocess.run(app_shell + ["mkfifo", "-m", "600", fifo], check=True, timeout=12)
    command = adb + ["shell", "am", "instrument", "--user", user, "-w", "-e", "phase", "service-setup",
                     "-e", "setupId", setup_id, f"{PACKAGE}.test/{PACKAGE}.repairs.ProbeInstrumentation"]
    payload = json.dumps({**credentials, "model": model}) + "\n"
    try:
        with subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True, encoding="utf-8") as runner:
            try:
                subprocess.run(app_shell + ["sh", "-c", f"'cat > {fifo}'"], input=payload.encode(),
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=True, timeout=20)
                output, _ = runner.communicate(timeout=25)
            finally:
                if runner.poll() is None:
                    runner.kill()
    finally:
        subprocess.run(app_shell + ["unlink", fifo], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=12)

    expected = set(credentials)
    if "DeepSeek" in credentials:
        expected.add("DeepSeekModel")
    receipt = re.search(r"^INSTRUMENTATION_RESULT: results=(.*)$", output, re.MULTILINE)
    if not receipt or not re.search(r"^INSTRUMENTATION_CODE: 0\s*$", output, re.MULTILINE):
        raise SystemExit("The app did not confirm the configuration update.")
    rows = json.loads(receipt[1])
    if {row["id"] for row in rows if row["passed"]} != expected:
        raise SystemExit("The app could not read back all requested settings.")
    print("Saved and read back: " + ", ".join(sorted(expected)))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", help="ADB serial of the debuggable test device")
    parser.add_argument("--user", type=int, default=0, help="Android user ID")
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--install", action="store_true", help="Install the main debug APK before configuring it")
    parser.add_argument("--available-only", action="store_true", help="Configure the supplied credentials and retain any others")
    args = parser.parse_args()
    credentials, model = settings()
    missing = [provider for provider, secret in credentials.items() if not secret]
    for provider in credentials:
        print(f"{provider}: {'missing' if provider in missing else 'ready'}")
    if not args.serial:
        return int(bool(missing))
    if len(missing) == len(credentials) or (missing and not args.available_only):
        raise SystemExit("Provide the missing credentials or explicitly choose --available-only.")
    provision(args, {provider: secret for provider, secret in credentials.items() if secret}, model)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
