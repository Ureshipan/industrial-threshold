"""Exercise the Origin outage, interrupted operation, four contracts and persistent refuge."""
import argparse
import os
from pathlib import Path
import signal
import shutil
import subprocess
import tempfile
import zipfile

parser = argparse.ArgumentParser()
parser.add_argument("--restarts", type=int, default=2, choices=range(2, 32), metavar="2..31")
parser.add_argument("--demo", action="store_true", help="Archive the stopped blackout checkpoint as a playable demo")
parser.add_argument("--mods", type=Path, help="Directory with optional companion jars for the compatibility run")
args = parser.parse_args()
if os.environ.get("MINECRAFT_EULA") != "true":
    raise SystemExit("Local Minecraft EULA acceptance required")
root = Path(__file__).resolve().parents[1]
base = root / "build/m6"
base.mkdir(parents=True, exist_ok=True)
world = Path(tempfile.mkdtemp(prefix="origin-", dir=base))
print(world, flush=True)
if args.mods:
    (world / "mods").mkdir()
    for companion in args.mods.resolve(strict=True).glob("*.jar"):
        shutil.copy2(companion, world / "mods")
(world / "eula.txt").write_text("eula=true\n")
level_name = "Industrial Threshold - Origin" if args.demo else "world"
(world / "server.properties").write_text(f"level-name={level_name}\nserver-ip=127.0.0.1\nserver-port=0\nlevel-seed=175001\n"
                                        "view-distance=4\nsimulation-distance=4\ngenerate-structures=false\n")
phases = [("originblackout", "M6_BLACKOUT_VERIFIED"), ("originvictory", "M6_BEYOND_VERIFIED")]
phases += [("originreload", "M6_RELOAD_VERIFIED")] * (args.restarts - 1)


def timed_out(*unused):
    raise TimeoutError("Origin dedicated test timed out")


signal.signal(signal.SIGALRM, timed_out)
for index, (test, marker) in enumerate(phases):
    proc = subprocess.Popen(["./gradlew", "--console=plain", "runServer", f"-PserverDir={world}", "-PoriginTest=true"],
                            cwd=root, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                            text=True, start_new_session=True)
    confirmed = False
    with (world / f"test-{index}.log").open("w", buffering=1) as log:
        signal.alarm(360)
        try:
            for line in proc.stdout:
                log.write(line)
                cmd = None
                if "For help, type" in line:
                    cmd = f"execute positioned 144 160 0 run test run {test}"
                elif "Starting batch:" in line:
                    cmd = "tick sprint 6000"
                elif marker in line:
                    confirmed = True
                    cmd = "stop"
                elif f"{test} failed" in line.lower() or "[minecraft/TestCommand]: No" in line:
                    raise RuntimeError(line.strip())
                if cmd:
                    proc.stdin.write(cmd + "\n")
                    proc.stdin.flush()
            if proc.wait() or not confirmed:
                raise RuntimeError(f"{test} failed; see {log.name}")
            print(index, marker, flush=True)
            if index == 0 and args.demo:
                output = base / "Industrial-Threshold-Origin-Demo.zip"
                with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=3) as archive:
                    save = world / level_name
                    for path in sorted(save.rglob("*")):
                        relative = path.relative_to(save)
                        if path.is_file() and relative.parts[0] not in {"playerdata", "stats", "advancements"} and path.name != "session.lock":
                            archive.write(path, Path("Origin Demo") / relative)
                    pack = root / "qa/m6-demo"
                    for path in sorted(pack.rglob("*")):
                        if path.is_file():
                            archive.write(path, Path("Origin Demo/datapacks/it_demo") / path.relative_to(pack))
                print(output, flush=True)
        finally:
            signal.alarm(0)
            if proc.poll() is None:
                os.killpg(proc.pid, signal.SIGTERM)
                proc.wait(timeout=30)
