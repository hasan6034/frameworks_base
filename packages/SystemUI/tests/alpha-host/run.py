#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 AlphaDroid
# SPDX-License-Identifier: Apache-2.0
"""Compile pure-logic AlphaDroid SystemUI helpers with their host tests, outside the ROM tree.

Usage: python3 packages/SystemUI/tests/alpha-host/run.py /path/to/android /path/to/scratch
Only the pure top-level functions are compiled: each source is cut at the line
"// ---- Android-only below ----" so that it needs no Android classes.
"""
from pathlib import Path
import os, subprocess, sys, tempfile

root = Path(sys.argv[1]).resolve()
scratch = Path(sys.argv[2]).resolve()
if scratch == root or root in scratch.parents:
    raise SystemExit("Host output must be outside the ROM tree")
scratch.mkdir(parents=True, exist_ok=True)
sysui = Path(__file__).resolve().parents[2]
here = Path(__file__).resolve().parent
jdk = root / "prebuilts/jdk/jdk21/linux-x86"
CUT = "// ---- Android-only below ----"
SOURCES = [
    sysui / "src/com/android/systemui/alpha/AlphaSettingFlows.kt",
    sysui / "src/com/android/systemui/alpha/AlphaScreenshotSound.kt",
    sysui / "src/com/android/systemui/alpha/AlphaShadeTuning.kt",
    sysui / "src/com/android/systemui/alpha/AlphaBatteryInfo.kt",
    sysui / "src/com/android/systemui/alpha/AlphaUdfps.kt",
    sysui / "src/com/android/systemui/axdynamicbar/shared/IslandGeometry.kt",
    sysui / "src/com/android/systemui/axdynamicbar/shared/IslandSelection.kt",
    sysui / "src/com/android/systemui/axdynamicbar/shared/MetricClock.kt",
    sysui / "src/com/android/systemui/axdynamicbar/shared/IslandLanding.kt",
    sysui / "src/com/android/systemui/axdynamicbar/shared/ForegroundApp.kt",
    sysui / "src/com/android/systemui/axdynamicbar/shared/ClockTimer.kt",
    sysui / "src/com/android/systemui/axdynamicbar/shared/NowBar.kt",
    sysui / "src/com/android/systemui/axdynamicbar/shared/IslandFace.kt",
    sysui / "src/com/android/systemui/axdynamicbar/shared/IslandPull.kt",
]
TESTS = sorted(here.glob("*Test.kt"))
with tempfile.TemporaryDirectory(prefix="alpha-sysui-host-", dir=scratch) as directory:
    out = Path(directory)
    files = []
    for source in SOURCES:
        text = source.read_text()
        pure = text.split(CUT)[0]
        pure = "\n".join(l for l in pure.splitlines()
                         if not (l.startswith("import android.") or l.startswith("import kotlinx.")))
        target = out / source.name
        target.write_text(pure)
        files.append(target)
    for test in TESTS:
        target = out / test.name
        # each test's main() becomes a uniquely named function, run from one entry point
        name = test.stem
        target.write_text(test.read_text().replace("fun main()", f"fun run{name}()"))
        files.append(target)
    (out / "Main.kt").write_text("fun main() {\n" + "".join(f"    run{t.stem}()\n" for t in TESTS) + "}\n")
    files.append(out / "Main.kt")
    subprocess.run([str(root / "external/kotlinc/bin/kotlinc"), *map(str, files),
                    "-jvm-target", "17", "-include-runtime", "-d", str(out / "test.jar")],
                   cwd=out, env={**os.environ, "JAVA_HOME": str(jdk)}, check=True,
                   stderr=subprocess.PIPE if False else None)
    subprocess.run([str(jdk / "bin/java"), "-jar", str(out / "test.jar")], cwd=out, check=True)
