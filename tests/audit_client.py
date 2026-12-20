"""Run the smoke fixture in an isolated source copy. Never open the developer's saves.

    python tests/audit_client.py                     # Fabric, with Mod Menu
    python tests/audit_client.py --no-mod-menu       # Fabric, without Mod Menu
    python tests/audit_client.py --loader neoforge   # NeoForge
"""
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import sys

loader = sys.argv[sys.argv.index("--loader") + 1] if "--loader" in sys.argv else "fabric"
if loader not in ("fabric", "neoforge"):
    raise SystemExit("--loader must be fabric or neoforge")
root = Path(__file__).resolve().parents[1]
project = Path(tempfile.mkdtemp(prefix=f"imt-smoke-{loader}-"))
print("Audit fixture", project, flush=True)
for name in ("build.gradle", "settings.gradle", "gradle.properties", "LICENSE"):
    shutil.copy2(root / name, project / name)
ignore = shutil.ignore_patterns("build", "run", "run-server", ".gradle")
for name in ("common", "fabric", "neoforge"):
    shutil.copytree(root / name, project / name, ignore=ignore)

# The fixture itself is shared; each loader only gets a tiny entrypoint that starts it.
if loader == "fabric":
    source = project / "fabric/src/client/java/audit"
    resources = project / "fabric/src/main/resources/fabric.mod.json"
    metadata = json.loads(resources.read_text(encoding="utf8"))
    metadata["entrypoints"]["client"].append("audit.SmokeFabric")
    resources.write_text(json.dumps(metadata), encoding="utf8")
    entry = """package audit;

public final class SmokeFabric implements net.fabricmc.api.ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Smoke.start();
	}
}
"""
    entry_name = "SmokeFabric.java"
else:
    source = project / "neoforge/src/main/java/audit"
    entry = """package audit;

@net.neoforged.fml.common.Mod(value = dev.yotgun.imtweakin.ImTweakin.MOD_ID, dist = net.neoforged.api.distmarker.Dist.CLIENT)
public final class SmokeNeoForge {
	public SmokeNeoForge() {
		Smoke.start();
	}
}
"""
    entry_name = "SmokeNeoForge.java"
source.mkdir(parents=True)
shutil.copy2(root / "tests/Smoke.java", source / "Smoke.java")
(source / entry_name).write_text(entry, encoding="utf8")

run = project / loader / "run"
(run / "config").mkdir(parents=True)
(run / "options.txt").write_text("onboardAccessibility:false\nrenderDistance:3\nsimulationDistance:5\nmaxFps:60\npauseOnLostFocus:false\n")
(run / "config/imtweakin.json").write_text('{"version":2,"unknown":42,"modules":{"seed_map":{"seed":"123"},"sign_copy":{"last_text":"private"},"potion_hud":{"hide_vanilla":false},"pumpkin_blur":{"enabled":true,"opacity":0.4}}}')
gradle = root / ("gradlew.bat" if os.name == "nt" else "gradlew")
if "--no-mod-menu" in sys.argv:
    build = project / "fabric/build.gradle"
    build.write_text("\n".join(line for line in build.read_text(encoding="utf8").splitlines()
                               if "localRuntime" not in line), encoding="utf8")
subprocess.run([str(gradle), "--offline", "--console=plain", f":{loader}:runClient"], cwd=project, check=True)
log = (run / "logs/latest.log").read_text(encoding="utf8", errors="replace")
if "IMT_SMOKE_PASS" not in log or "IMT_SMOKE_FAIL" in log:
    raise RuntimeError("Client did not finish the smoke test")
config = run / "config/imtweakin.json"
saved = json.loads(config.read_text(encoding="utf8"))
if (saved.get("version") != 3 or saved.get("unknown") != 42
        or not config.with_name("imtweakin.json.v2.bak").is_file()
        or "last_text" in saved["modules"]["sign_copy"] or "seed" in saved["modules"]["seed_map"]):
    raise RuntimeError("Settings migration or persistence failed")
print("Passed. Logs and scratch world retained in", project)
