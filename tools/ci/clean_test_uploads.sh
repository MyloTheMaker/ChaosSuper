#!/bin/bash
# Removes the CI test player's uploads ("Tester") from the public gallery after the showcase has checked them.
set -e
dir=$(mktemp -d)
git clone -q -b animations "https://x-access-token:${GH_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" "$dir"
cd "$dir"
python3 - <<'PY'
import json, os, subprocess
for idx, key in (("index.json", "animations"), ("themes.json", "themes"), ("presets.json", "presets")):
    if not os.path.exists(idx): continue
    d = json.load(open(idx))
    keep = [e for e in d[key] if e.get("author") != "Tester"]
    for e in d[key]:
        if e.get("author") == "Tester" and e.get("file") and os.path.exists(e["file"]):
            subprocess.run(["git", "rm", "-q", e["file"]], check=True)
    d[key] = keep
    json.dump(d, open(idx, "w"), indent=1)
PY
git add -A
if ! git diff --cached --quiet; then
  git -c user.name="ChaosSuper gallery" -c user.email="gallery@users.noreply.github.com" commit -qm "Remove test uploads"
  git push -q origin HEAD:animations && echo "test uploads removed"
fi
