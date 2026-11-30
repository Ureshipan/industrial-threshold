"""Boot an isolated local dedicated server. --sq measures a two-fuel, two-limit matrix before and after restart."""
import argparse
import json
import os
import re
import shutil
import signal
import subprocess
import tempfile
from pathlib import Path

parser = argparse.ArgumentParser()
profiles = parser.add_mutually_exclusive_group()
profiles.add_argument("--sq", action="store_true")
profiles.add_argument("--sq-load", action="store_true")
profiles.add_argument("--sq-coal", action="store_true")
profiles.add_argument("--sq-field", action="store_true")
profiles.add_argument("--deep", action="store_true")
profiles.add_argument("--m1", action="store_true")
profiles.add_argument("--warehouse", action="store_true")
profiles.add_argument("--watcher", action="store_true")
args = parser.parse_args()
if os.environ.get("MINECRAFT_EULA") != "true":
    raise SystemExit("Owner acceptance required: https://aka.ms/MinecraftEULA")

root = Path(__file__).resolve().parents[1]
output = root / "build" / "m0"
output.mkdir(parents=True, exist_ok=True)


def boot(server, log_name, expected_saved=None, survey=None, gateway_restart=None, warehouse_restart=False, deep_restart=False):
    command = ["./gradlew", "--console=plain", "runServer", f"-PserverDir={server}"]
    if args.deep:
        command.append("-PdeepSurveyTest=true")
    if gateway_restart:
        command.append(f"-PgatewayRestart={gateway_restart}")
    if args.sq_load or args.sq_field or args.sq_coal:
        command.append("-PsqLoad=true")
    if args.sq:
        command.append("-PsqTests=true")
    if survey:
        command.append(f"-Psurvey={survey}")
    digest = None
    proc = subprocess.Popen(command, cwd=root, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, text=True, start_new_session=True)
    palette_verified = False
    research_pack_loaded = False
    field_crafted = False
    field_combat = False
    measurements = set()
    disconnected = set()
    readings = []
    ready = False
    stopping = False

    def send(commands):
        proc.stdin.write(commands + "\n")
        proc.stdin.flush()

    with (output / log_name).open("w", buffering=1) as log:
        signal.alarm(480)
        try:
            for line in proc.stdout:
                log.write(line)
                if "Done (" in line and "For help" in line and not ready:
                    ready = True
                    if gateway_restart == "resume":
                        send("execute positioned 128 160 0 run test run gatewayrestart")
                    elif warehouse_restart:
                        send("execute positioned 160 160 0 run test run warehousereportrestart")
                    elif args.warehouse:
                        send("datapack list enabled")
                        send("execute in industrial_threshold:palette_test run forceload add 0 0")
                        send("execute positioned 80 160 0 run test run officedriftpreservesconstruction")
                    elif args.deep:
                        scenario = "deepsurveyreload" if deep_restart else "deepfieldcircuit"
                        send(f"execute positioned 64 160 0 run test run {scenario}")
                    elif args.watcher:
                        send("execute positioned 128 160 0 run test run watcherbehaviour")
                    elif args.sq_coal:
                        send("execute positioned 32 160 0 run test run coalstarter")
                    elif args.sq_field:
                        send("execute positioned 32 160 0 run test run poweredfieldexpedition")
                    elif args.sq_load:
                        send("execute positioned 32 160 0 run test run rtgexpeditionload")
                    elif survey:
                        send("execute positioned 32 160 0 run test run surveylevelzero")
                    elif args.sq:
                        if expected_saved is None:
                            send("setworldspawn 0 200 0\nforceload add 0 0\nsetblock 0 200 0 industrial_threshold:debug_sink\nsetblock 1 200 0 industrial_threshold:debug_source")
                        send("execute positioned 32 160 0 run test runall")
                    else:
                        send("execute positioned 16 160 0 run test run homepowerduringexpedition")
                if args.warehouse and any(msg in line.lower() for msg in ("officedriftpreservesconstruction failed", "landscapechunkreloads failed")):
                    raise RuntimeError(line.strip())
                if args.warehouse and "OFFICE_DRIFT_PROTECTION_VERIFIED" in line:
                    send("execute positioned 112 160 0 run test run landscapechunkreloads")
                if args.warehouse and "LANDSCAPE_RELOADS_VERIFIED" in line:
                    send("execute positioned 96 160 0 run test run warehousedoor")
                if "homepowerduringexpedition failed" in line.lower():
                    raise RuntimeError(line.strip())
                if "HOME_POWER_VERIFIED" in line and not args.sq:
                    send("execute positioned 32 160 0 run test run negativesectorseam")
                if args.warehouse and "enabled" in line and "file/warehouse-research-test" in line:
                    research_pack_loaded = True
                if args.deep and "M5_SURVEY_STARTED" in line:
                    send("tick sprint 3200")
                if args.deep and ("deepfieldcircuit failed" in line or "deepsurveyreload failed" in line):
                    raise RuntimeError(line.strip())
                if args.deep and ("M5_RESTART_VERIFIED" if deep_restart else "M5_FIELD_CIRCUIT_VERIFIED") in line:
                    send("stop")
                    stopping = True
                if args.sq_coal and "coalstarter failed" in line:
                    raise RuntimeError(line.strip())
                if args.sq_coal and "SQ_COAL_RETURN " in line:
                    send("stop")
                    stopping = True
                if (args.sq_field or args.sq_coal) and "Starting batch:" in line:
                    send("tick sprint 20000")
                if args.sq_field and "poweredfieldexpedition failed" in line:
                    raise RuntimeError(line.strip())
                if args.sq_field and "M3_FIELD_SUPPRESSOR_CRAFTED crystals=3 output=1" in line:
                    field_crafted = True
                if args.sq_field and "M3_FIELD_COMBAT_OK " in line:
                    field_combat = True
                if args.sq_field and "SQ_FIELD_RESEARCH_OK " in line:
                    if not field_combat:
                        raise RuntimeError("Expedition ended without a powered combat victory")
                    if not field_crafted:
                        raise RuntimeError("Expedition ended without crafting the suppressor")
                    send("stop")
                    stopping = True
                if args.sq_load and "SQ_EXPEDITION_OK " in line:
                    send("stop")
                    stopping = True
                if args.sq_load and "rtgexpeditionload failed" in line:
                    raise RuntimeError(line.strip())
                if survey and f"M1_SURVEY mode={survey} digest=" in line:
                    digest = line.strip().split("digest=")[-1]
                    if survey == "forward":
                        send("execute positioned 32 160 0 run test run continuousroute")
                        continue
                    send("stop")
                    stopping = True
                if survey == "forward" and "M1_ROUTE sectors=32 " in line:
                    send("stop")
                    stopping = True
                if survey and ("surveylevelzero failed" in line or "continuousroute failed" in line):
                    raise RuntimeError(line.strip())
                if "M1_SEAM_VERIFIED" in line and not args.sq:
                    send("execute positioned 64 160 0 run test run poweredfielddecay")
                if "M2_FIELD_VERIFIED" in line and not args.sq:
                    send("execute positioned 96 160 0 run test run gatewayacrossdimensions")
                if "M2_GATEWAY_VERIFIED" in line and gateway_restart == "prepare":
                    send("execute positioned 160 160 0 run test run watcherbehaviour")
                if args.warehouse and "M4_PALETTE_VERIFIED" in line:
                    palette_verified = True
                    send("execute in industrial_threshold:palette_test run setblock 4 65 4 minecraft:emerald_block")
                if args.warehouse and "M4_DOOR_ROUNDTRIP_VERIFIED" in line:
                    send("execute in industrial_threshold:palette_test if block 4 64 4 minecraft:bricks "
                         "if block 8 67 8 minecraft:iron_block if block 5 74 4 minecraft:polished_andesite "
                         "if block 4 74 4 minecraft:glowstone if block 4 75 4 minecraft:bedrock run say M4_PALETTE_VERIFIED")
                    send("execute positioned 112 160 0 run test run warehousepower")
                if args.warehouse and "M4_WAREHOUSE_POWER_VERIFIED" in line:
                    send("execute positioned 128 160 0 run test run warehouseevacuation")
                if args.warehouse and ("warehousereportrestart failed" in line or "warehousesurvey failed" in line or "warehouseevacuation failed" in line or "warehousedoor failed" in line or "warehousepower failed" in line):
                    raise RuntimeError(line.strip())
                if args.warehouse and "M4_EVACUATION_VERIFIED" in line:
                    send("execute positioned 144 160 0 run test run warehousesurvey")
                if args.warehouse and (("M4_REPEAT_SURVEY_VERIFIED" in line and not warehouse_restart)
                                       or ("M4_REPORT_RESTART_VERIFIED" in line and warehouse_restart)):
                    send("stop")
                    stopping = True
                if "watcherbehaviour failed" in line:
                    raise RuntimeError(line.strip())
                if "M3_WATCHER_AI_VERIFIED" in line and args.watcher:
                    send("stop")
                    stopping = True
                if "M3_WATCHER_AI_VERIFIED" in line and gateway_restart == "prepare":
                    send("execute positioned 128 160 0 run test run gatewayrestart")
                if ((gateway_restart == "prepare" and "M2_RESTART_READY" in line)
                        or (gateway_restart == "resume" and "M2_RESTART_RECOVERED" in line)):
                    send("stop")
                    stopping = True
                if "gatewayrestart failed" in line:
                    raise RuntimeError(line.strip())
                if "negativesectorseam failed" in line or "poweredfielddecay failed" in line or "gatewayacrossdimensions failed" in line:
                    raise RuntimeError(line.strip())
                if "SQ_MEASURE " in line:
                    if not measurements:
                        if expected_saved is None:
                            send("setblock 1 200 0 minecraft:air")
                        send("data get block 0 200 0 Stored")
                    measurements.add(re.search(r"capsule=(\w+) limit=(\d+)", line).groups())
                if "SQ_DISCONNECTED " in line:
                    disconnected.add(re.search(r"capsule=(\w+) limit=(\d+)", line).groups())
                reading = re.search(r"block data: (\d+)L", line)
                if reading:
                    readings.append(int(reading.group(1)))
                if args.sq and not stopping and readings and len(disconnected) == 4:
                    send("stop")
                    stopping = True
            if proc.wait() or not ready or not stopping or not (server / "world" / "level.dat").is_file():
                raise RuntimeError(f"Dedicated smoke failed, see {log.name}")
        finally:
            if (server / "crash-reports").is_dir():
                shutil.copytree(server / "crash-reports", output / "crash-reports", dirs_exist_ok=True)
            signal.alarm(0)
            if proc.poll() is None:
                try:
                    # The game JVM is a Gradle daemon child, outside the wrapper's process group.
                    proc.communicate(input="stop\n", timeout=45)
                except (BrokenPipeError, subprocess.TimeoutExpired):
                    if proc.poll() is None:
                        os.killpg(proc.pid, signal.SIGTERM)
                        proc.wait(timeout=30)
    if args.warehouse and not warehouse_restart and not palette_verified:
        raise RuntimeError("Custom warehouse palette did not generate the expected blocks")
    if args.warehouse and not warehouse_restart and not research_pack_loaded:
        raise RuntimeError("Warehouse research fixture did not load")
    if args.sq and len(measurements) != 4:
        raise RuntimeError("Missing SQ load measurements")
    if args.sq and (not readings or readings[-1] <= 0):
        raise RuntimeError("Missing persistent FE reading")
    if expected_saved is not None and readings != [expected_saved]:
        raise RuntimeError(f"Saved sink counter changed: {expected_saved} -> {readings}")
    return digest if survey else (readings[-1] if readings else None)


def timeout(*_):
    raise TimeoutError("Dedicated startup/test/shutdown timed out")


signal.signal(signal.SIGALRM, timeout)
with tempfile.TemporaryDirectory(prefix="dedicated-", dir=output) as directory:
    server = Path(directory)
    (server / "eula.txt").write_text("eula=true\n")
    (server / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=0\nlevel-seed=175001\n"
        "view-distance=3\nsimulation-distance=3\nenable-query=false\nenable-rcon=false\n"
    )
    if args.sq or args.sq_load or args.sq_field or args.sq_coal:
        subprocess.run(["scripts/prepare-sq.sh"], cwd=root, check=True)
        (server / "mods").mkdir()
        for name in ("nuclearsq-0.99.6.2-all.jar", "geckolib-neoforge-1.21.1-4.9.3.jar"):
            shutil.copy(root / "run/sq/mods" / name, server / "mods" / name)
        if args.sq_load or args.sq_field or args.sq_coal:
            (server / "config").mkdir(exist_ok=True)
            (server / "config" / "industrial_threshold-server.toml").write_text('profile = "RTG"\nenergyScale = 1.0\n')
            name = "coal" if args.sq_coal else "field" if args.sq_field else "load"
            boot(server, f"dedicated-sq-{name}.log")
        else:
            stored = boot(server, "dedicated-sq.log")
            boot(server, "dedicated-sq-restart.log", expected_saved=stored)
    elif args.warehouse:
        (server / "config").mkdir(exist_ok=True)
        (server / "config" / "industrial_threshold-server.toml").write_text("officeReloadChance = 1.0\n")
        # Both projects match an empty hand. The alphabetically first needs a third anchor.
        pack = server / "world" / "datapacks" / "warehouse-research-test"
        definitions = pack / "data" / "industrial_threshold" / "industrial_threshold" / "research"
        definitions.mkdir(parents=True)
        (pack / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 48, "description": "Warehouse research test"}}))
        original = root / "src/main/resources/data/industrial_threshold/industrial_threshold/research/communications_node.json"
        demanding = json.loads(original.read_text())
        demanding.update(id="industrial_threshold:additional_anchor_test", warehouse_anchors=3,
                         unlock="industrial_threshold:test_only")
        (definitions / "additional_anchor_test.json").write_text(json.dumps(demanding))
        dimensions = pack / "data" / "industrial_threshold" / "dimension"
        dimensions.mkdir()
        warehouse = json.loads((root / "src/main/resources/data/industrial_threshold/dimension/level_1.json").read_text())
        warehouse["generator"]["palette"] = {"floor": "minecraft:bricks", "wall": "minecraft:iron_block",
                                              "ceiling": "minecraft:polished_andesite", "lamp": "minecraft:glowstone"}
        (dimensions / "palette_test.json").write_text(json.dumps(warehouse))
        boot(server, "dedicated-warehouse.log")
        # X=4100, Z=4 addresses chunk (256, 0), the first location entry in region (8, 0).
        region = server / "world/dimensions/industrial_threshold/palette_test/region/r.8.0.mca"
        if region.exists():
            with region.open("rb") as data:
                if data.read(4) != bytes(4):
                    raise RuntimeError("Palette restart probe chunk already existed on disk")
        boot(server, "dedicated-warehouse-restart.log", warehouse_restart=True)
    elif args.watcher:
        boot(server, "dedicated-watcher.log")
    elif args.deep:
        boot(server, "dedicated-deep.log")
        boot(server, "dedicated-deep-restart.log", deep_restart=True)
    elif args.m1:
        second = server / "reverse-run"
        second.mkdir()
        for name in ("eula.txt", "server.properties"):
            shutil.copy(server / name, second / name)
        first = boot(server, "survey-forward.log", survey="forward")
        for mode, location in [("restart", server), ("reverse", second)]:
            if boot(location, f"survey-{mode}.log", survey=mode) != first:
                raise RuntimeError(f"Level 0 changed during {mode}")
    else:
        boot(server, "dedicated.log", gateway_restart="prepare")
        config = server / "config" / "industrial_threshold-server.toml"
        if not config.is_file():
            raise RuntimeError("Server did not generate its energy configuration")
        config.write_text('profile = "RTG"\nenergyScale = 1.5\n[machines]\ngate = 0.5\n')
        boot(server, "dedicated-restart.log", gateway_restart="resume")
