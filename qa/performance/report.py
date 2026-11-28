"""Summarize completed NeoForge QA probe logs in milliseconds."""
import argparse
import json
import math
from pathlib import Path


def percentiles(samples):
    ordered = sorted(samples)
    return {f"p{p}": round(ordered[math.ceil(len(ordered) * p / 100) - 1], 3) for p in (50, 95, 99)}


def summarize(folder):
    steady, travel, loads, chunks = [], [], [], []
    clocks, rigs = {}, []
    elapsed = heap = drain = None
    for line in (folder / "soak.log").read_text().splitlines():
        cols = line.split()
        if not cols:
            continue
        if cols[0] == "SOAK_SAMPLE":
            tick, loaded = map(int, cols[1:3])
            chunks.append(loaded)
            sample = [int(word.strip("[],")) / 1e6 for word in cols[3:]]
            if 400 < tick <= 1100:
                steady.extend(sample)
            elif tick >= 1300:
                travel.extend(sample)
        elif cols[0] == "SOAK_GEN":
            loads.append(int(cols[1]) / 1e6)
        elif cols[0] == "SOAK_RIG":
            rigs.append([int(i) for i in cols[1:]])
        elif cols[0] == "SOAK_CLOCK":
            clocks[int(cols[1])] = int(cols[2])
        elif cols[0] == "SOAK_FINISH":
            elapsed, heap = map(int, cols[1:])
        elif cols[0] == "SOAK_DRAIN":
            drain = cols[1:]
    if not elapsed or drain is None or len(rigs) != 2:
        raise ValueError(f"Missing final probe results in {folder}")
    return {
        "steady_mspt": percentiles(steady), "movement_mspt": percentiles(travel),
        "steady_tps": round(700e9 / (clocks[1100] - clocks[400]), 3),
        "overall_tps": round(37199e9 / elapsed, 3),
        "new_chunk_request_ms": percentiles(loads[1::2]),
        "return_chunk_request_ms": percentiles(loads[::2]),
        "peak_loaded_chunks_in_test_dimension": max(chunks),
        "seconds": round(elapsed / 1e9, 2), "heap_after_gc_mib": round(heap / 2**20, 1),
        "save_mib": round(sum(p.stat().st_size for p in (folder / "world").rglob("*") if p.is_file()) / 2**20, 2),
        "players_and_charged_anchors_at_1100_and_37200": rigs,
        "after_logout": {"players": int(drain[0]), "loaded_chunks": int(drain[1]), "mod_forced": drain[2] == "true"},
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("folders", nargs="+", type=Path)
    print(json.dumps({p.name: summarize(p) for p in parser.parse_args().folders}, indent=2))
