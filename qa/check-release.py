"""Check the shipped languages and the actual client/server pack, including its embedded core."""
import argparse
import io
import json
from pathlib import Path
import re
import struct
from zipfile import ZipFile

parser = argparse.ArgumentParser()
parser.add_argument("jar", type=Path)
parser.add_argument("pack", type=Path)
args = parser.parse_args()
with ZipFile(args.pack) as pack:
    manifest = json.loads(pack.read("manifest.json"))
    assert manifest["minecraft"]["version"] == "1.21.1"
    assert manifest["minecraft"]["modLoaders"] == [{"id": "neoforge-21.1.268", "primary": True}]
    assert all(f["required"] for f in manifest["files"])
    expected = {(1803929, 9845443), (388172, 8893490), (238222, 9863867), (1689768, 9527937)}
    assert {(f["projectID"], f["fileID"]) for f in manifest["files"]} == expected
    bundled = [n for n in pack.namelist() if n.endswith(".jar")]
    assert bundled == [f'overrides/mods/industrial_threshold-{manifest["version"]}.jar']
    payload = pack.read(bundled[0])
    assert payload == args.jar.read_bytes()
with ZipFile(io.BytesIO(payload)) as jar:
    meta = jar.read("META-INF/neoforge.mods.toml").decode()
    logo = re.search(r'^logoFile="([^"]+)"', meta, re.MULTILINE).group(1)
    assert jar.read(logo).startswith(b"\x89PNG\r\n\x1a\n")
    assert 'versionRange="[21.1.267,21.2)"' in meta
    prefix = "assets/industrial_threshold/"
    english, russian = [json.loads(jar.read(f"{prefix}lang/{locale}.json")) for locale in ("en_us", "ru_ru")]
    assert english.keys() == russian.keys()
    for key in english:
        assert english[key].strip() and russian[key].strip(), key
        pattern = r"%(?:\d+\$)?[sd%]"
        assert sorted(re.findall(pattern, english[key])) == sorted(re.findall(pattern, russian[key])), key
    textures = [n for n in jar.namelist() if n.startswith(prefix + "textures/") and n.endswith(".png")]
    for name in textures:
        assert struct.unpack(">II", jar.read(name)[16:24]) == (16, 16), name
    assert "data/industrial_threshold/dimension/origin.json" in jar.namelist()
print(f"{len(english)} paired translation keys, {len(textures)} pixel textures, four pinned companions, identical core JAR")
