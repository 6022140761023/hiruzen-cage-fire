"""Verify the Forge probe's LivingDamage and entity join events, not just animation constants."""
import re
from pathlib import Path

log = Path("probe.log").read_bytes().decode("utf-8", "replace")
assert 'BUILD SUCCESSFUL' in log and '/ERROR]' not in log
events = re.findall(r"PROBE damage (\w+) age=(\d+) who=(\w+) source=(\w+) hpLoss=([\d.]+)", log)
assert events, "No Forge damage events in probe.log"

expected = {
    "CAGE_FIRE": [(12,"primary",22.176)],
    "STORM": [(34,"primary",14)] + [(t,"primary",3) for t in range(44,115,10)],
    "FIRE": [(3,"primary",15.84),(9,"other",15.84)],
    "GUST": [(2,"primary",6),(7,"other",6)],
    "BOLT": [(2,"primary",10)],
    "MAGMA": [(4,"primary",20),(11,"other",20)],
    "FIVE": [(44,"primary",32)],
    "AIM_FIRE_CAGE": [(12,"primary",22.176)],
    "AIM_FIRE_NOLOCK": [(12,"primary",15.84)],
    "MAGMA_WIDTH": [(4,"primary",20)],
}
for kind, hits in expected.items():
    found = [(int(age), who, float(hp)) for k, age, who, source, hp in events
             if k == kind and source != "onFire"]
    assert found == hits, (kind, found, hits)
    print(kind, "PASS", found)
for kind,hp in [("STAFF",6),("EARTH_Z",8),("WATER_Z",9),("INPUT_C",32),("INPUT_ZX",20)]:
    assert any(k==kind and float(loss)==hp for k,_,_,_,loss in events),kind
# Z and X in the same tick overlap vanilla damage immunity. The second hit adds 20-8.
for kind,damage in [("INPUT_C",32), ("REPEAT_ZX",8), ("REPEAT_ZX",12)]:
    times = [int(age) for k,age,_,_,loss in events if k==kind and float(loss)==damage]
    assert len(times)==2 and 10 < times[1]-times[0] < 25, (kind,times)
    print(kind, "two casts PASS", times)
assert "PROBE legacy remaining=0" in log
assert "PROBE cooldown on saved=70,90,300" in log
assert "PROBE cooldown off saved=0,0,0" in log
assert log.count("PROBE puddle STORM age=34") == 1
assert "PROBE cancelled health=100.0" in log
assert "PROBE moved out=100.0 entered=86.0" in log
assert not any(k=="DODGE" and who=="primary" for k,_,who,_,_ in events)
# 1.3.3: staff windup shortened to 4 ticks; cage fire aims at crosshair instead of locking to the cage.
assert not any(k=="AIM_FIRE_NOLOCK" and who=="other" for k,_,who,_,_ in events), "Aimed cage fire still locked onto off-axis cage"
assert "PROBE aimNoLock otherHealth=100.0" in log
assert re.search(r"PROBE timingReady cageId=[1-9]\d* windup=0", log), "Cage was not deployed and ready before X"
launch_m = re.search(r"PROBE staffTiming launchTicks=(\d+)", log)
cage_m = re.search(r"PROBE staffTiming cageTicks=(\d+)", log)
assert launch_m and int(launch_m.group(1)) <= 5, launch_m
assert cage_m and int(cage_m.group(1)) < 20, cage_m
print(f"1.3.3 staff timing PASS: launch={launch_m.group(1)} ticks, cage deployed={cage_m.group(1)} ticks after Z")
print("1.3.3 cage fire un-locked aim PASS: hits crosshair target, ignores off-axis cage, still +40% inside cage")
assert "PROBE magmaWidth farHealth=100.0" in log, "MAGMA_WIDTH far dummy (6.0m lateral) took damage"
print("1.3.5 magma widened hitbox PASS: 2.8m lateral target hit for 20, 6.0m lateral target untouched")
print("Projectile contacts, first-person C and Z/X, puddle creation, cancellation and dodging PASS")
