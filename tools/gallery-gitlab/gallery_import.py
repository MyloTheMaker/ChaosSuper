"""Adds "[Animation] ..." issues to the gallery (run by the scheduled pipeline in .gitlab-ci.yml)."""
import json, os, re, subprocess, urllib.request, urllib.parse

API = os.environ["CI_API_V4_URL"]
PID = os.environ["CI_PROJECT_ID"]
TOKEN = os.environ["GALLERY_TOKEN"]
SLOTS = ["transform", "homing", "fly", "run", "revert", "victory"]
BONES = {"head", "body", "rightarm", "leftarm", "rightleg", "leftleg"}
MANUAL = os.environ.get("ANIMATIONS_MANUAL", "") == "true"  # then only issues labelled "approved" are added


def api(method, path, data=None):
    req = urllib.request.Request(API + path, method=method, headers={"PRIVATE-TOKEN": TOKEN})
    if data is not None:
        req.data = urllib.parse.urlencode(data).encode()
    with urllib.request.urlopen(req) as r:
        return json.loads(r.read() or "null")


def field(body, name):
    m = re.search(r"^" + name + r":[ \t]*(.*)$", body, re.M | re.I)
    return m.group(1).strip() if m else ""


def check(body):
    name, slot = field(body, "Name").lower(), field(body, "Slot").lower()
    m = re.search(r"```(?:json)?\s*(.*?)```", body, re.S)
    raw = m.group(1).strip() if m else ""
    problems = []
    if slot not in SLOTS:
        problems.append("Slot must be one of: " + ", ".join(SLOTS))
    if not re.fullmatch(r"[a-z]+\.[a-z0-9_]{1,40}", name):
        problems.append("Name must look like victory.backflip")
    elif name.split(".")[0] != slot:
        problems.append("The name should start with the slot (" + slot + ".)")
    if len(raw) > 24000:
        problems.append("The animation is too big (24 KB max)")
    a = None
    try:
        a = json.loads(raw)
        if "animations" in a:
            a = next(iter(a["animations"].values()))
        assert isinstance(a.get("bones"), dict) and a["bones"], "no bones"
        for b, v in a["bones"].items():
            if b.lower().replace("_", "") not in BONES:
                raise ValueError("unknown bone " + b)
        assert 0 < float(a.get("animation_length", 1)) <= 30, "length must be 0-30 seconds"
    except Exception as e:
        problems.append("The animation isn't valid: " + str(e))
    return name, slot, field(body, "Tags"), field(body, "Description"), a, problems


def main():
    issues = api("GET", "/projects/%s/issues?state=opened&per_page=50&search=%s&in=title" % (PID, urllib.parse.quote("[Animation]")))
    idx = json.load(open("index.json")) if os.path.exists("index.json") else {"animations": []}
    added = []
    for it in issues:
        if not it["title"].startswith("[Animation]"):
            continue
        if MANUAL and "approved" not in it.get("labels", []):
            continue
        name, slot, tags, desc, a, problems = check(it.get("description") or "")
        iid = it["iid"]
        if problems:
            note = "Couldn't add this yet:\n- " + "\n- ".join(problems) + "\n\nEdit the issue to fix it; it'll be checked again."
            notes = api("GET", "/projects/%s/issues/%s/notes?per_page=5" % (PID, iid))
            if not any(n["body"] == note for n in notes):
                api("POST", "/projects/%s/issues/%s/notes" % (PID, iid), {"body": note})
            continue
        author = it["author"]["username"]
        a["name"] = name
        fname = "animations/%s/%s_by_%s.animation.json" % (slot, name.split(".", 1)[1], re.sub(r"[^A-Za-z0-9_-]", "_", author))
        os.makedirs(os.path.dirname(fname), exist_ok=True)
        json.dump({"format_version": "1.8.0", "animations": {"animation.chaossuper." + name: a}}, open(fname, "w"), indent=1)
        idx["animations"] = [e for e in idx["animations"] if e.get("file") != fname]
        idx["animations"].append({"name": name, "slot": slot, "author": author, "tags": tags[:120], "description": desc[:300], "file": fname, "issue": iid})
        added.append((iid, name, author))
    if not added:
        print("Nothing new.")
        return
    json.dump(idx, open("index.json", "w"), indent=1)
    remote = "https://oauth2:%s@%s/%s.git" % (TOKEN, os.environ["CI_SERVER_HOST"], os.environ["CI_PROJECT_PATH"])
    g = ["git", "-c", "user.name=ChaosSuper gallery", "-c", "user.email=gallery@noreply"]
    subprocess.run(g + ["add", "-A"], check=True)
    subprocess.run(g + ["commit", "-qm", "Add " + ", ".join(n for _, n, _ in added)], check=True)
    subprocess.run(["git", "push", "-q", remote, "HEAD:" + os.environ["CI_COMMIT_REF_NAME"]], check=True)
    for iid, name, author in added:
        api("POST", "/projects/%s/issues/%s/notes" % (PID, iid), {"body": "Added to the gallery! Find it in game under Style & Super forms > Animations > Online (press Refresh)."})
        api("PUT", "/projects/%s/issues/%s" % (PID, iid), {"state_event": "close"})


main()
