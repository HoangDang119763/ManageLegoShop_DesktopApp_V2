"""Prepare the existing snapshot for an isolated database already migrated to V4.

The output stays in target/ and must never be applied to a shared database.
"""

from pathlib import Path
import re


root = Path(__file__).resolve().parents[1]
source = root / "Data/postgresql/04_seed_data.sql"
target = root / "target/phase02-test-seed.sql"
seed = source.read_text(encoding="utf-8-sig")

for table in ("status", "module", "permission", "role", "role_permission", "leave_type"):
    pattern = rf"^INSERT INTO {table}\b[\s\S]*?;[ \t]*\n?"
    seed, removed = re.subn(pattern, "", seed, flags=re.MULTILINE)
    if removed == 0:
        raise RuntimeError(f"Expected reference INSERT for {table} in {source}")

target.parent.mkdir(parents=True, exist_ok=True)
target.write_text(seed, encoding="utf-8")
print(target)
