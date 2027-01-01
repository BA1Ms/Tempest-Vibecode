#!/usr/bin/env python3
"""Check that the V9 source files and effect assets survived checkout."""
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
JAVA = "src/main/java/com/example/tempest/"
RES = "src/main/resources/"
ASSETS = "assets/tempestslime/"
EFFECTS = """
blade bolt feast flame heal jet maw pyre ray rift scan shock silk sun tide venom ward wing
""".split()
ICONS = """
PREDATOR GREAT_SAGE WATER_BLADE BLACK_FLAME BLACK_LIGHTNING STICKY_STEEL_THREAD
SHADOW_MOTION BEELZEBUTH MEGIDDO WATER_JET PARALYSIS_BREATH BARRIER MAGIC_FLIGHT
RECOVERY VITALITY MIGHT SWIFTNESS LEAP TOUGHNESS DAMAGE RANGE MASTERY CAPACITY FLOW LEVEL
""".split()
errors = []


def require(condition, message):
    if not condition:
        errors.append(message)


def verify_source():
    for path in (
        "build.gradle", "settings.gradle", "gradle.properties",
        "gradlew", "gradle/wrapper/gradle-wrapper.jar",
        "gradle/wrapper/gradle-wrapper.properties", RES + "fabric.mod.json",
        JAVA + "SlimeCoreItem.java", JAVA + "SkillTreeScreen.java",
        JAVA + "Sigils.java", JAVA + "Effects.java", JAVA + "Skills.java",
        JAVA + "Channels.java", JAVA + "TempestClient.java",
    ):
        require((ROOT / path).is_file(), "Missing " + path)
    if errors:
        return
    sigils = (ROOT / (JAVA + "Sigils.java")).read_text(encoding="utf-8")
    for icon in ICONS:
        require(bool(re.search(r'case\s+"' + icon + r'"\s*->', sigils)),
                "Custom icon missing from Sigils.java: " + icon)
    for path in ("SkillTreeScreen.java", "TempestClient.java"):
        require("Sigils.draw(" in (ROOT / (JAVA + path)).read_text(encoding="utf-8"),
                path + " does not use the V9 icons")
    effects = (ROOT / (JAVA + "Effects.java")).read_text(encoding="utf-8")
    require("tempestslime:fx_%s" in effects, "Effects.java does not select the V9 models")
    verify_assets(lambda path: (ROOT / (RES + path)).read_bytes())


def verify_assets(read):
    for effect in EFFECTS:
        base = "fx_" + effect
        item_path = ASSETS + "items/" + base + ".json"
        model_path = ASSETS + "models/item/" + base + ".json"
        texture_path = ASSETS + "textures/item/" + base + ".png"
        try:
            item = json.loads(read(item_path))
            model = json.loads(read(model_path))
            texture = read(texture_path)
        except (OSError, KeyError, ValueError) as exc:
            errors.append(f"{base}: {exc}")
            continue
        require(item.get("model", {}).get("model") == "tempestslime:item/" + base,
                f"{item_path}: incorrect model reference")
        require(model.get("textures", {}).get("art") == "tempestslime:item/" + base,
                f"{model_path}: incorrect texture reference")
        require(bool(model.get("elements")), f"{model_path}: missing geometry")
        require(texture.startswith(b"\x89PNG\r\n\x1a\n"), f"{texture_path}: expected PNG")


def verify_jar(path):
    with ZipFile(path) as jar:
        broken = jar.testzip()
        require(broken is None, f"Corrupt JAR member: {broken}")
        for name in ("Sigils", "SkillTreeScreen", "Effects", "SlimeCoreItem"):
            member = "com/example/tempest/" + name + ".class"
            require(member in jar.namelist(), "JAR missing " + member)
        verify_assets(jar.read)
        try:
            metadata = json.loads(jar.read("fabric.mod.json"))
            require(metadata.get("id") == "tempestslime", "Unexpected mod ID")
        except (KeyError, ValueError) as exc:
            errors.append(str(exc))


def main():
    if len(sys.argv) == 1:
        verify_source()
    elif len(sys.argv) == 3 and sys.argv[1] == "--jar":
        verify_jar(Path(sys.argv[2]))
    else:
        sys.exit("Usage: verify_v9.py [--jar path/to/mod.jar]")
    if errors:
        print("\n".join("ERROR: " + error for error in errors), file=sys.stderr)
        sys.exit(1)
    print("V9 verification passed: custom icons and 18 effect models present.")


if __name__ == "__main__":
    main()
