"""Combine a native fixture's new core with its old complete restore point for startup QA."""
import json
import sys
import zipfile
from pathlib import Path

archive = Path(sys.argv[1])
incoming_core = Path(sys.argv[2])
output = Path(sys.argv[3])
output.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(archive) as bundle:
    core = json.loads(incoming_core.read_text(encoding="utf-8"))
    extension = json.loads(bundle.read("presentation.json"))
    for name, value in {
        "half-workspace.json": core,
        "half-presentation.json": extension,
        "restore-marker.json": {"state": "pending", "restorePoint": "restore-point.zip"},
    }.items():
        (output / name).write_text(json.dumps(value, ensure_ascii=False), encoding="utf-8")
    assets = output / "assets"
    assets.mkdir(exist_ok=True)
    for asset_id in json.loads(bundle.read("backup.json"))["assets"]:
        (assets / asset_id).write_bytes(bundle.read(f"assets/{asset_id}"))
(output / "unreadable-point.zip").write_bytes(b"synthetic unreadable restore point")
print("Prepared synthetic pending core/extension, pending marker and unreadable point.")
