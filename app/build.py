# Copyright (c) 2026 VantoPlus
# SPDX-License-Identifier: MIT
"""Offline development build. Requires JDK 17, SDK 34 and Python 3.10+."""
from pathlib import Path
from subprocess import run, check_output
from zipfile import ZipFile, ZIP_DEFLATED
from xml.etree import ElementTree
import hashlib
import argparse
import os
import re
import shutil
import tempfile

ROOT = Path(__file__).resolve().parent
os.chdir(ROOT)
SDK = Path(os.environ["ANDROID_HOME"])
TOOLS = SDK / "build-tools/34.0.0"
ANDROID = SDK / "platforms/android-34/android.jar"
APP = "io.github.vantoplus.chargexplorer"
MANIFEST = ElementTree.parse(ROOT / "AndroidManifest.xml").getroot()
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
VERSION = MANIFEST.attrib[ANDROID_NS + "versionName"]
VERSION_CODE = MANIFEST.attrib[ANDROID_NS + "versionCode"]
if not re.fullmatch(r"[0-9A-Za-z][0-9A-Za-z._+-]*", VERSION) or not re.fullmatch(r"[1-9][0-9]*", VERSION_CODE):
    raise ValueError("Invalid manifest version")
OUT = ROOT / "out"


def tool(name):
    ext = ".bat" if name == "d8" else ".exe"
    return str(TOOLS / (name + (ext if os.name == "nt" else "")))


def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def execute(*command):
    run([str(item) for item in command], check=True)


def verify(apk, package_id, label):
    execute(tool("zipalign"), "-c", "4", apk)
    info = check_output([tool("aapt"), "dump", "badging", apk]).decode()
    require(f"name='{package_id}' versionCode='{VERSION_CODE}' versionName='{VERSION}'" in info, "Package mismatch")
    require("sdkVersion:'26'" in info and "targetSdkVersion:'34'" in info, "Unexpected SDK")
    require(re.findall("uses-permission: name='([^']+)'", info) ==
            ["android.permission.POST_NOTIFICATIONS", "android.permission.INTERNET", "android.permission.REQUEST_INSTALL_PACKAGES"], "Unexpected permissions")
    require(f"application-label:'{label}'" in info, "Wrong product name")
    required = {"AndroidManifest.xml", "classes.dex", "resources.arsc",
                "res/raw/license.txt", "res/raw/branding.txt"}
    required.update("res/mipmap-" + d + "-v4/cx_launcher.png"
                    for d in ("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"))
    required.update(f"res/mipmap-anydpi-v{n}/cx_launcher.xml" for n in (26, 33))
    required.update(f"res/drawable/{n}.xml" for n in ("cx_foreground", "cx_monochrome", "cx_notification"))
    required.update(f"res/drawable-nodpi-v4/{n}.png" for n in ("cx_logo", "vp_logo", "studio_credit"))
    with ZipFile(apk) as package:
        items = package.namelist()
        require(len(items) == len(required) and set(items) == required,
                f"APK file mismatch: {set(items) ^ required}")
        require(package.testzip() is None, "Bad APK member")
        for name, document in [("license", "../LICENSE"), ("branding", "BRANDING.md")]:
            require(package.read("res/raw/" + name + ".txt") == Path(document).read_bytes(),
                    "Missing or altered notice")
        dex = package.read("classes.dex")
        for pattern in [b"Ljava/lang/ProcessBuilder;", b"Landroid/hardware/",
                        b"Landroid/bluetooth/", b"Ljava/lang/Runtime;"]:
            require(pattern not in dex, "Unexpected device or transport dependency: " + str(pattern))
    resources = check_output([tool("aapt"), "dump", "resources", apk])
    for name in ("cx_notification", "cx_launcher", "cx_monochrome", "vp_logo", "cx_logo", "studio_credit"):
        require(name.encode() in resources, "Missing resource " + name)
    themed = check_output([tool("aapt"), "dump", "xmltree", apk,
                           "res/mipmap-anydpi-v33/cx_launcher.xml"])
    require(b"monochrome" in themed, "Missing themed icon")
    print("PASS package, permissions, APK contents, licenses, both brands and alignment")


def main():
    require(ANDROID.is_file(), "Android SDK platform 34 is required")
    parser = argparse.ArgumentParser()
    parser.add_argument("--test", action="store_true", help="Install next to the regular app, using separate data")
    test_build = parser.parse_args().test
    package_id = APP + ".test" if test_build else APP
    label = "ChargeXplorer Preview Test" if test_build else "ChargeXplorer"
    locales = ["", "-ru", "-de", "-fr", "-es", "-pt", "-zh", "-ko", "-ja"]
    baseline = None
    for suffix in locales:
        strings = ElementTree.parse(Path("res") / ("values" + suffix) / "strings.xml").getroot()
        keys = {s.attrib["name"] for s in strings if (s.text or "").strip().strip('"')}
        if baseline is None:
            baseline = keys
        require(keys == baseline and len(keys) == len(strings), f"Invalid translations {suffix}")
    print(f"PASS {len(baseline)} strings in {len(locales)} languages")
    OUT.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        work = Path(tmp)
        classes, tests, generated = [work / n for n in ("classes", "tests", "generated")]
        for folder in (classes, tests, generated):
            folder.mkdir()
        source = Path("src") / APP.replace(".", "/")
        manifest = work / "AndroidManifest.xml"
        MANIFEST.set("package", package_id)
        application = MANIFEST.find("application")
        application.set(ANDROID_NS + "label", label)
        for component in application:
            name = component.get(ANDROID_NS + "name", "")
            if name.startswith("."):
                component.set(ANDROID_NS + "name", APP + name)
        application.find("provider").set(ANDROID_NS + "authorities", package_id + ".reports")
        ElementTree.register_namespace("android", ANDROID_NS[1:-1])
        ElementTree.ElementTree(MANIFEST).write(manifest, encoding="utf-8", xml_declaration=True)
        info = generated / "AppInfo.java"
        info.write_text(f'package {APP}; final class AppInfo {{ static final String ID="{package_id}", '
                        f'VERSION="{VERSION}"; static final int CODE={VERSION_CODE}; }}', encoding="ascii")
        javac = ["javac", "-encoding", "UTF-8", "--release", "8"]
        execute(*javac, "-d", tests, info, source / "Language.java", source / "Tariff.java",
                source / "RecordTime.java", source / "ReportName.java", source / "Planner.java", source / "Journal.java", source / "Exchange.java", source / "Telemetry.java", source / "LocalAdb.java", source / "Diagnostics.java",
                *sorted(Path("test").glob("*.java")))
        for test in sorted(Path("test").glob("*Test.java")):
            execute("java", "-ea", "-cp", tests, APP + "." + test.stem)

        res = work / "res"
        shutil.copytree("res", res)
        (res / "raw").mkdir()
        shutil.copyfile("../LICENSE", res / "raw/license.txt")
        shutil.copyfile("BRANDING.md", res / "raw/branding.txt")
        unsigned = work / "resources.apk"
        execute(tool("aapt"), "package", "-f", "-M", manifest, "--custom-package", APP,
                "-I", ANDROID, "-S", res, "-J", generated, "-F", unsigned)
        execute(*javac, "-cp", ANDROID, "-d", classes, info, *sorted(source.glob("*.java")),
                *generated.rglob("R.java"))
        d8 = (["java", "-cp", TOOLS / "lib/d8.jar", "com.android.tools.r8.D8"]
              if os.name == "nt" else [tool("d8")])
        execute(*d8, "--release", "--min-api", "26", "--lib", ANDROID,
                "--output", work, *sorted(classes.rglob("*.class")))
        with ZipFile(unsigned, "a", ZIP_DEFLATED) as z:
            z.write(work / "classes.dex", "classes.dex")
        candidate = work / "aligned.apk"
        execute(tool("zipalign"), "-f", "4", unsigned, candidate)
        verify(candidate, package_id, label)
        output = OUT / (f"ChargeXplorer-{VERSION}" + ("-Test" if test_build else "") + "-unsigned.apk")
        candidate.replace(output)
        digest = hashlib.sha256(output.read_bytes()).hexdigest()
        output.with_suffix(".apk.sha256").write_text(f"{digest}  {output.name}\n", encoding="ascii")
        print(digest, output.name)


if __name__ == "__main__":
    main()
