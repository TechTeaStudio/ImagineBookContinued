"""Build ImagineBook Surpassed without Gradle, from the jars an installed launcher already has.

Why: the owner works over a slow, metered mobile link. A first Gradle + Loom build downloads about
460-500 MB (Gradle, JDK 25, Minecraft server jar and libraries). This script downloads about 6 MB once
(the ECJ compiler and the JUnit console launcher) and compiles against the launcher's copy of Minecraft
26.3: MultiMC's (the laptop) or, without one, the Modrinth App's (the home PC).
CI builds with Gradle (build.gradle); both read VERSION, which VersionDriftTest checks.

Usage (from the repository root):
    python tools/build_local.py            # jar + sources jar into build/libs
    python tools/build_local.py --test     # also run the JUnit tests and the release script tests
Environment:
    MULTIMC_ROOT      MultiMC folder (default D:/UslessTrash/MultiMC)
    MODRINTH_META     the Modrinth App's meta folder (default %APPDATA%/ModrinthApp/meta), used when there is no MultiMC
    IMAGINEBOOK_JAVA  java.exe of a Java 25 runtime (a JRE is enough for ECJ)
"""
import argparse
import hashlib
import io
import json
import os
import shutil
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools" / ".cache"
OUT = ROOT / "build" / "local"
LIBS_OUT = ROOT / "build" / "libs"
MC = "26.3"
LOADER = "0.20.1"
WEBP = "webp-imageio-0.1.6.jar"
MIXINEXTRAS = "0.5.5"  # the version nested in Fabric Loader 0.20.1; build.gradle names the same one
# Compiled against, never packaged: the mixins in mixin/scribble apply only when the player has Scribble.
SCRIBBLE = "scribble-2.1.0+mc26.3.jar"
# Compiled against, never packaged: only Mod Menu loads platform/ModMenuEntrypoint.
MODMENU = "modmenu-21.0.0.jar"

# name -> (url, sha1). Checksums pin exactly what was reviewed; a mismatch aborts the build.
DOWNLOADS = {
    "ecj-3.46.100.jar": ("https://repo1.maven.org/maven2/org/eclipse/jdt/ecj/3.46.100/ecj-3.46.100.jar",
                         "a06c482cdb8601a94328aae668c7236e3818fbe9"),
    "junit-platform-console-standalone-1.11.4.jar": (
        "https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.11.4/"
        "junit-platform-console-standalone-1.11.4.jar", None),
    "webp-imageio-0.1.6-raw.jar": ("https://repo1.maven.org/maven2/org/sejda/imageio/webp-imageio/0.1.6/webp-imageio-0.1.6.jar",
                                   None),
    SCRIBBLE: ("https://api.modrinth.com/maven/maven/modrinth/scribble/2.1.0+mc26.3/" + SCRIBBLE,
               "cac789e572d205e933f597a03e9e03b5a089d1f6"),
    MODMENU: ("https://api.modrinth.com/maven/maven/modrinth/modmenu/21.0.0/" + MODMENU,
              "66ec40f1cd0c037ddca2b5fc6b4b976d479c18e8"),
}
DEFAULT_JAVA = Path.home() / "AppData/Roaming/ModrinthApp/meta/java_versions/zulu25.36.205-ca-jre25.0.4.1-win_x64/bin/java.exe"


def sha1(path):
    return hashlib.sha1(path.read_bytes()).hexdigest()


def cached(name):
    path = CACHE / name
    if path.exists():
        return path
    url, digest = DOWNLOADS[name]
    CACHE.mkdir(parents=True, exist_ok=True)
    print(f"downloading {name} from {url}")
    with urllib.request.urlopen(url, timeout=60) as r:
        data = r.read()
    tmp = path.with_suffix(".part")
    tmp.write_bytes(data)
    if digest and sha1(tmp) != digest:
        tmp.unlink()
        sys.exit(f"checksum mismatch for {name}")
    tmp.replace(path)
    return path


def nested_webp():
    """webp-imageio as Fabric expects a nested library: with a generated fabric.mod.json, like Loom's include."""
    path = CACHE / WEBP
    if path.exists():
        return path
    raw = cached("webp-imageio-0.1.6-raw.jar")
    meta = {"schemaVersion": 1, "id": "org_sejda_imageio_webp-imageio", "version": "0.1.6",
            "name": "webp-imageio", "custom": {"fabric-loom:generated": True}}
    with zipfile.ZipFile(raw) as src, zipfile.ZipFile(path, "w", zipfile.ZIP_DEFLATED) as dst:
        for item in src.infolist():
            dst.writestr(item, src.read(item.filename))
        dst.writestr("fabric.mod.json", json.dumps(meta, indent=2))
    return path


def maven_path(libs, name):
    parts = name.split(":")
    group, artifact, version = parts[0], parts[1], parts[2]
    classifier = f"-{parts[3]}" if len(parts) > 3 else ""
    return libs / group.replace(".", "/") / artifact / version / f"{artifact}-{version}{classifier}.jar"


def launcher_root():
    """MultiMC when it is there, else the Modrinth App's meta folder."""
    multimc = Path(os.environ.get("MULTIMC_ROOT", "D:/UslessTrash/MultiMC"))
    if (multimc / "libraries").is_dir():
        return multimc
    return Path(os.environ.get("MODRINTH_META", Path.home() / "AppData/Roaming/ModrinthApp/meta"))


def loader_jar(root):
    return root / f"libraries/net/fabricmc/fabric-loader/{LOADER}/fabric-loader-{LOADER}.jar"


def game_jars(root):
    """Minecraft, its libraries and Fabric Loader, as the launcher downloaded them."""
    libs = root / "libraries"
    modrinth = root / f"versions/{MC}-{LOADER}/{MC}-{LOADER}.json"
    if modrinth.exists():
        client = modrinth.with_suffix(".jar")
        metas = [modrinth]
    else:
        client = libs / f"com/mojang/minecraft/{MC}/minecraft-{MC}-client.jar"
        metas = [root / f"meta/net.minecraft/{MC}.json", root / f"meta/net.fabricmc.fabric-loader/{LOADER}.json"]
        intermediary = root / f"meta/net.fabricmc.intermediary/{MC}.json"
        if intermediary.exists():
            metas.insert(0, intermediary)
    missing = [j for j in [client, loader_jar(root)] + metas if not j.exists()]
    if missing:
        sys.exit("missing from the launcher: " + ", ".join(map(str, missing)))
    jars = [client]
    for meta in metas:
        for lib in json.loads(meta.read_text(encoding="utf-8")).get("libraries", []):
            path = maven_path(libs, lib["name"])
            if path.exists() and path not in jars:
                jars.append(path)
    if loader_jar(root) not in jars:
        jars.append(loader_jar(root))
    return jars


def classpath(root):
    jars = game_jars(root)
    jars.append(mixinextras(loader_jar(root)))
    jars.append(cached(SCRIBBLE))
    jars.append(cached(MODMENU))
    return jars


def mixinextras(loader):
    """MixinExtras (@WrapOperation, @Local) as Fabric Loader ships it, nested in the loader jar."""
    path = CACHE / f"mixinextras-fabric-{MIXINEXTRAS}.jar"
    if not path.exists():
        CACHE.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(loader) as z:
            path.write_bytes(z.read(f"META-INF/jars/mixinextras-fabric-{MIXINEXTRAS}.jar"))
    return path


def java_exe():
    java = Path(os.environ.get("IMAGINEBOOK_JAVA", DEFAULT_JAVA))
    if not java.exists():
        sys.exit(f"Java 25 not found at {java}; set IMAGINEBOOK_JAVA")
    return java


def ecj(java, cp, out, sources):
    out.mkdir(parents=True, exist_ok=True)
    cmd = [str(java), "-jar", str(cached("ecj-3.46.100.jar")), "-25", "-encoding", "UTF-8", "-nowarn",
           "-proc:none", "-cp", os.pathsep.join(map(str, cp)), "-d", str(out)] + [str(s) for s in sources]
    if subprocess.run(cmd).returncode != 0:
        sys.exit("compilation failed")


def version():
    return (ROOT / "VERSION").read_text(encoding="utf-8").strip() + f"+{MC}"


def package(classes):
    ver = version()
    LIBS_OUT.mkdir(parents=True, exist_ok=True)
    jar = LIBS_OUT / f"imaginebook-surpassed-fabric-{ver}.jar"
    resources = ROOT / "src/main/resources"
    with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as z:
        for f in sorted(classes.rglob("*.class")):
            z.write(f, f.relative_to(classes).as_posix())
        for f in sorted(resources.rglob("*")):
            if f.is_dir() or f.suffix == ".psd":
                continue
            rel = f.relative_to(resources).as_posix()
            if rel == "fabric.mod.json":
                meta = json.loads(f.read_text(encoding="utf-8").replace("${version}", ver).replace("${minecraft}", MC))
                meta["jars"] = [{"file": f"META-INF/jars/{WEBP}"}]
                z.writestr(rel, json.dumps(meta, indent=2))
            else:
                z.write(f, rel)
        z.write(nested_webp(), f"META-INF/jars/{WEBP}")
        z.write(ROOT / "LICENSE", "LICENSE")
    sources = LIBS_OUT / f"imaginebook-surpassed-fabric-{ver}-sources.jar"
    with zipfile.ZipFile(sources, "w", zipfile.ZIP_DEFLATED) as z:
        for base in (ROOT / "src/main/java", resources):
            for f in sorted(base.rglob("*")):
                if f.is_file() and f.suffix != ".psd":
                    z.write(f, f.relative_to(base).as_posix())
        z.write(ROOT / "LICENSE", "LICENSE")
    print("built", jar)
    print("built", sources)
    return jar


def run_tests(java, cp, classes):
    console = cached("junit-platform-console-standalone-1.11.4.jar")
    test_classes = OUT / "test-classes"
    shutil.rmtree(test_classes, ignore_errors=True)
    ecj(java, cp + [classes, console], test_classes, sorted((ROOT / "src/test/java").rglob("*.java")))
    run_cp = os.pathsep.join(map(str, [test_classes, classes] + cp))
    cmd = [str(java), "-jar", str(console), "execute", "--class-path", run_cp,
           "--scan-class-path", str(test_classes), "--disable-banner", "--details=tree"]
    if subprocess.run(cmd, cwd=ROOT).returncode != 0:
        sys.exit("tests failed")
    # The release scripts' tests, as CI runs them.
    if subprocess.run([sys.executable, "-m", "unittest", "discover", "-s", "tools", "-p", "test_*.py"], cwd=ROOT).returncode != 0:
        sys.exit("release script tests failed")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--test", action="store_true")
    args = ap.parse_args()
    java = java_exe()
    cp = classpath(launcher_root())
    classes = OUT / "classes"
    shutil.rmtree(classes, ignore_errors=True)
    ecj(java, cp, classes, sorted((ROOT / "src/main/java").rglob("*.java")))
    if args.test:
        run_tests(java, cp, classes)
    package(classes)


if __name__ == "__main__":
    main()
