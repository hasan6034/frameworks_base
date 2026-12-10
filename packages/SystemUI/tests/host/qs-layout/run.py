#!/usr/bin/env python3
"""Compile and exercise production QS layout policy copies outside the ROM tree."""
from pathlib import Path
import os
import shutil
import subprocess
import sys
import tempfile

root = Path(sys.argv[1]).resolve()
base = root / "frameworks/base"
source = base / "packages/SystemUI/src/com/android/systemui/qs/layout"
tests = Path(__file__).resolve().parent
jdk = root / "prebuilts/jdk/jdk21/linux-x86"
json = root / "prebuilts/misc/common/json/json-prebuilt.jar"
env = dict(os.environ, JAVA_HOME=str(jdk), PATH=str(jdk / "bin") + ":" + os.environ["PATH"])
with tempfile.TemporaryDirectory(prefix="alpha-qs-layout-", dir="/tmp") as scratch:
    out = Path(scratch)
    copies = []
    android_only = {"QsLayoutRepository.kt", "DefaultQsEditor.kt"}
    for path in sorted(source.glob("*.kt")) + [tests / "QsLayoutHostTest.kt"]:
        # Android and Compose code: the policy it runs is in the files kept.
        if path.name in android_only or path.name.startswith("ControlCentre"):
            continue
        target = out / path.name
        shutil.copy2(path, target)
        copies.append(str(target))
    jar = out / "tests.jar"
    subprocess.run([str(root / "external/kotlinc/bin/kotlinc"), *copies,
                    "-classpath", str(json), "-jvm-target", "21", "-include-runtime",
                    "-d", str(jar)], cwd=out, env=env, check=True)
    subprocess.run([str(jdk / "bin/java"), "-cp", str(jar) + ":" + str(json),
                    "com.android.systemui.qs.layout.QsLayoutHostTestKt"],
                   cwd=out, env=env, check=True)
