#!/usr/bin/env python3
"""Guard the targeted Turtle Optimizer 26.2 particle-crash diagnosis and repair."""
from pathlib import Path

repo = Path(__file__).resolve().parents[1]
source = (repo / "TurtleLauncher/src/main/java/com/endiq/turtlelauncher/feature/log/CrashAnalyzer.kt").read_text()

assert 'title = "turtleoptimizer_particle_group_cast"' in source
assert '"QuadParticleGroup"' in source and '"java.util.Queue"' in source
assert '"ParticleEngine.liveParticles"' in source
assert r'"turtleoptimizer\$turtle\$createParticle"' in source
assert "RepairActionType.DISABLE_TURTLE_OPTIMIZER" in source
assert 'findFabricMods(modsDir, "turtleoptimizer")' in source
assert 'zip.getEntry("fabric.mod.json")' in source
assert '"${jar.name}.disabled"' in source
assert "Relaunch the game" in source

# The repair must be a reversible rename, not deleting the user's mod.
repair = source.split("RepairActionType.DISABLE_TURTLE_OPTIMIZER ->", 1)[1].split("RepairActionType.DELETE_FILE ->", 1)[0]
assert "jar.renameTo(disabledJar)" in repair
assert "jar.delete()" not in repair

print("Turtle Optimizer particle crash diagnosis and reversible repair passed")
