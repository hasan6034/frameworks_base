#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 AlphaDroid
# SPDX-License-Identifier: Apache-2.0
"""Compile pure-logic AlphaDroid framework helpers with their host tests, outside the ROM tree.

Usage: python3 core/tests/alpha-host/run.py /path/to/android /path/to/outside-tree-scratch
"""
from pathlib import Path
import shutil, subprocess, sys, tempfile

root = Path(sys.argv[1]).resolve()
scratch = Path(sys.argv[2]).resolve()
if scratch == root or root in scratch.parents:
    raise SystemExit("Host output must be outside the ROM tree")
scratch.mkdir(parents=True, exist_ok=True)
base = Path(__file__).resolve().parents[3]
jdk = root / "prebuilts/jdk/jdk21/linux-x86/bin"
SOURCES = {"PhotosSpoof": base / "core/java/com/android/internal/util/alpha/PhotosSpoof.java"}
with tempfile.TemporaryDirectory(prefix="alpha-host-", dir=scratch) as directory:
    out = Path(directory)
    files = [Path(__file__).parent / "PhotosSpoofTest.java"]
    for name, source in SOURCES.items():
        target = out / "src" / f"{name}.java"
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(source, target)
        files.append(target)
    subprocess.run([str(jdk / "javac"), "-d", str(out / "classes"), *map(str, files)], check=True)
    for test in ["PhotosSpoofTest"]:
        subprocess.run([str(jdk / "java"), "-cp", str(out / "classes"), test], check=True)
