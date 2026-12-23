"""Installs the APK on a connected test phone, makes it the home app, and checks and photographs it at different hours.
usage: try_on_phone.py app.apk pictures_folder      (the phone must allow `adb root`, as emulators do)"""
import os, re, subprocess, sys, time
APK, OUT = sys.argv[1], sys.argv[2]
PKG = "com.bspblueprint.naal"
os.makedirs(OUT, exist_ok=True)
problems = []
def adb(*a, check=True):
    return subprocess.run(["adb", *a], check=check, capture_output=True, timeout=120).stdout
def sh(cmd, check=False):
    return adb("shell", cmd, check=check).decode("utf8", "replace")
def shot(name):
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(adb("exec-out", "screencap", "-p"))
    print("picture", name, flush=True)
    if os.environ.get("SHOW"):  # small copies in the log, for reading where files can't be downloaded
        import base64, io
        from PIL import Image
        b = io.BytesIO()
        im = Image.open(f"{OUT}/{name}.png").convert("RGB")
        im.resize((432, im.height * 432 // im.width)).save(b, "JPEG", quality=62)
        print("JPEG", name, base64.b64encode(b.getvalue()).decode(), flush=True)
def texts():
    for _ in range(3):
        sh("uiautomator dump /sdcard/ui.xml")
        x = sh("cat /sdcard/ui.xml")
        if "<node" in x:
            break
    out = []
    for n in re.findall(r"<node [^>]*>", x):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        t = re.search(r' text="([^"]*)"', n).group(1) or re.search(r'content-desc="([^"]*)"', n).group(1)
        if t and b:
            x0, y0, x1, y1 = map(int, b.groups())
            out.append((t, (x0 + x1) // 2, (y0 + y1) // 2))
    return out
def find(text, seconds=12):
    end = time.time() + seconds
    while True:
        for t, x, y in texts():
            if text.lower() in t.lower():
                return x, y
        if time.time() > end:
            return None
        time.sleep(1)
def want(text, seconds=12):
    p = find(text, seconds)
    print("ok  " if p else "MISSING", repr(text), flush=True)
    if not p:
        problems.append(text)
    return p
def tap(text, seconds=12):
    p = want(text, seconds)
    if p:
        sh(f"input tap {p[0]} {p[1]}")
    return p
def clock(date, hour, minute=2):
    sh(f"date {date[5:7]}{date[8:10]}{hour:02d}{minute:02d}{date[:4]}.00")
    sh("am broadcast -a android.intent.action.TIME_SET")
def home():
    sh("input keyevent KEYCODE_HOME")
def open_settings():
    """Naal's settings open from the menu that holding an empty spot of the home screen brings up."""
    home()
    time.sleep(2)
    w, h = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1])
    sh(f"input swipe {w * 3 // 4} {h * 62 // 100} {w * 3 // 4} {h * 62 // 100} 1200")  # below his bubble
    time.sleep(1)
    ok = tap("Naal settings", 5)
    time.sleep(1.2)
    return ok
GROUPS = {"Black": "Home screen", "Tamil month": "Home screen", "Show it now": "Screen saver", "Phone’s voices": "The boy, ", "Talk to him in": "The boy, ", "Say which app": "The boy, ",
          "Picture on the lock screen": "Lock screen", "Put it up again": "Lock screen", "Check now": "App updates", "Created by": "About Naal", "Remind me": "Water reminder"}
def settings(text, swipes=8):
    """Opens the group of the settings that has this, and scrolls until it shows."""
    if not open_settings():
        return None
    at = next(((x, y) for t, x, y in texts() if t.startswith(GROUPS[text])), None)
    if not at:
        problems.append("settings group " + GROUPS[text])
        return None
    sh(f"input tap {at[0]} {at[1]}")
    time.sleep(1.2)
    for _ in range(swipes):
        if find(text, 0):
            break
        sh("input swipe 540 1700 540 900 400")
        time.sleep(1)
    return want(text, 2)
def ask(question, seconds=3):
    """Asks him something as if he had heard it; only builds for the test phone can be asked this way."""
    sh(f"am start -n {PKG}/.MainActivity --es ask '{question}' >/dev/null 2>&1")
    time.sleep(seconds)
adb("root", check=False)
time.sleep(3)
adb("wait-for-device")
sh("settings put global auto_time 0; settings put global auto_time_zone 0; setprop persist.sys.timezone Asia/Kolkata; settings put system screen_off_timeout 1800000; svc power stayon true")
clock("2026-12-22", 8)
adb("install", "-r", "-g", APK)
sh(f"cmd package set-home-activity {PKG}/.MainActivity")
sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
adb("logcat", "-c")
NAME = re.search(r"versionName=(\S+)", sh(f"dumpsys package {PKG}")).group(1)
def finger(kind, x, y):
    return sh(f"input motionevent {kind} {int(x)} {int(y)} 2>&1")
def carry(name, path, picture=None):
    """Holds the app with this name and takes it along the path; each stop is x, y and seconds to stay."""
    at = next(((x, y) for t, x, y in texts() if t == name), None)
    if not at:
        print("MISSING app", name, flush=True)
        problems.append("app " + name)
        return
    x, y = at[0], at[1] - 90
    finger("DOWN", x, y)
    time.sleep(1.2)
    for i, (px, py, stay) in enumerate(path):
        for k in (.3, .7, 1):
            finger("MOVE", x + (px - x) * k, y + (py - y) * k)
        x, y = px, py
        time.sleep(stay)
        if picture and i == len(path) - 1:
            shot(picture)
    finger("UP", x, y)
    time.sleep(1.5)
def page():
    return next((t for t, x, y in texts() if t.startswith(("Month page", "Home page", "Apps page"))), "no page")
home(); want("Margazhi", 30); tap("I drank", 60); time.sleep(12)
print("--- widgets")
def tiles():
    """The widgets on the pages, as kept: page, spot, number, spots across and down."""
    return [tuple(map(int, t)) for t in re.findall(r"(\d+) (\d+) #(\d+)/(\d)x(\d)", sh(f"cat /data/data/{PKG}/shared_prefs/*.xml"))]
def hosted():
    x = sh("dumpsys appwidget").split("\nWidgets:")[-1]
    return x.count(f"{PKG}")
def hold(x, y, path=(), picture=None):
    finger("DOWN", x, y)
    time.sleep(1.2)
    for px, py in path:
        for k in (.3, .7, 1):
            finger("MOVE", x + (px - x) * k, y + (py - y) * k)
        x, y = px, py
        time.sleep(.6)
    if picture:
        shot(picture)
    finger("UP", x, y)
    time.sleep(1.5)
def middle(t):
    """The middle of a widget on the screen, from its spot. The pages are 4 spots across, from below the clock to above the tab."""
    b = re.search(r'content-desc="[^"]* widget"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', sh("uiautomator dump /sdcard/ui.xml >/dev/null; cat /sdcard/ui.xml"))
    return tuple(map(int, b.groups())) if b else None
home()
want("Home page", 40)
time.sleep(5)
sh("input swipe 900 1200 200 1200 200")
time.sleep(1.5)
if tap("Add a widget"):
    time.sleep(3)
    shot("70-widgets")
    exact = lambda name: next(((x, y) for t, x, y in texts() if t == name), None)
    if not exact("Clock"):
        sh("input swipe 540 1700 540 900 400")
        time.sleep(1)
    if at := exact("Clock"):
        sh(f"input tap {at[0]} {at[1]}")
        time.sleep(2)
        shot("71-clock-widgets")
        tap("igital", 5)
        time.sleep(2)
        shot("72-android-asks")
        for name in ("Create", "CREATE", "Allow", "ALLOW"):
            if at := exact(name):
                sh(f"input tap {at[0]} {at[1]}")
                break
        time.sleep(3)
        now = tiles()
        print("on the page:", now, "| shown by Android:", hosted(), "|", page(), flush=True)
        shot("73-widget")
        if len(now) != 1 or not page().startswith("Apps page"):
            problems.append("widget not added")
        elif box := middle(now[0]):
            cx, cy = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2
            hold(cx, cy)
            if tap("Change size", 5):
                time.sleep(1)
                shot("74-change-size")
                w = (box[3] - box[1]) // now[0][4]
                sh(f"input swipe {cx} {box[3] - 45} {cx} {box[3] - 45 + w} 700")
                time.sleep(1.5)
                grown = tiles()
                print("pulled down by one:", now, "->", grown, flush=True)
                if [t[4] for t in grown] != [now[0][4] + 1]:
                    problems.append("widget size")
                shot("75-taller")
                sh("input keyevent KEYCODE_BACK")
                time.sleep(1)
            was = tiles()
            box = middle(was[0]) or box
            cx, cy = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2
            hold(cx, cy, [(cx, cy + 420)], "76-carrying-a-widget")
            moved = tiles()
            print("carried down:", was, "->", moved, flush=True)
            if not moved or moved[0][1] <= was[0][1]:
                problems.append("widget not moved")
            # it is there after the app was closed, and the pages and the drawer still work over it
            sh(f"am force-stop {PKG}")
            home()
            time.sleep(5)
            sh("input swipe 900 1200 200 1200 200")
            time.sleep(2)
            shot("77-widget-after-restart")
            if tiles() != moved or not (box := middle(moved[0])):
                problems.append("widget not kept")
            else:
                cx, cy = (box[0] + box[2]) // 2, (box[1] + box[3]) // 2
                sh(f"input swipe {box[0] + 60} {cy} {box[0] + 860} {cy} 250")
                time.sleep(1.5)
                print("swiped back over it to:", page(), flush=True)
                if page() != "Home page":
                    problems.append("swipe over a widget")
                sh("input swipe 900 1200 200 1200 200")
                time.sleep(1.5)
                sh(f"input swipe {cx} {cy} {cx} {cy - 900} 250")
                time.sleep(1.5)
                want("Search apps")
                sh("input keyevent KEYCODE_BACK")
                time.sleep(1.5)
                hold(cx, cy)
                if tap("Remove widget", 5):
                    time.sleep(1.5)
                    print("after removing it:", tiles(), hosted(), page(), flush=True)
                    if tiles():
                        problems.append("widget not removed")
                    want("Add a widget", 5)
        else:
            problems.append("the widget doesn't show")
    else:
        problems.append("no clock widgets")
home()
time.sleep(2)
print("--- the boy on the other pages")
want("Home page", 20)  # a slow phone may still be on its way back from the widgets
time.sleep(1)
played = lambda: [l.split("played ")[1].split(":")[0] for l in sh("logcat -d -s Naal | grep ' played '").split("\n") if " played " in l]
for name, swipe, there in (("apps", "900 1200 200 1200", "Apps page"), ("street", "200 1200 900 1200", "Home page"), ("month", "200 1200 900 1200", "Month page"), ("street-again", "900 1100 200 1100", "Home page"), ("apps-again", "900 1200 200 1200", "Apps page")):
    sh(f"input swipe {swipe} 200")
    time.sleep(1.6)
    shot(f"80-{name}-on-the-way")
    time.sleep(4.5)
    at = find("Talk to him", 5)
    print("on the", name, "page he is at", at, flush=True)
    shot(f"81-{name}")
    if not at or not page().startswith(there):
        problems.append("the boy on the " + name + " page")
if at and tap("Talk to him"):
    time.sleep(2)
    shot("82-listening-there")
    if tap("the time"):
        time.sleep(5)
        want("now.")
        shot("83-akka-there")
        time.sleep(9)
    if not page().startswith("Apps page"):
        problems.append("he did not stay on the page")
full = re.findall(r'name="home">([^<]*)<', sh(f"cat /data/data/{PKG}/shared_prefs/naal.xml"))
print("under the street:", len(full and full[0].split("&#10;")), flush=True)
home()
time.sleep(3)
def back_home():
    home()
    time.sleep(2.5)
def language(name):
    """Chooses the language he is talked to in."""
    if settings("Talk to him in"):
        seen = texts()
        row = next((y for t, x, y in seen if t == "Talk to him in"), 0)
        chip = next(((x, y) for t, x, y in seen if t == name and y > row), None)
        if chip:
            sh(f"input tap {chip[0]} {chip[1]}")
            time.sleep(1)
    home()
    time.sleep(2)
def own(since):
    """What was said with Naal's own voice after so many log lines: who, and for how long the voice could be heard."""
    log = [l for l in sh("logcat -d -s Naal").split("\n") if re.search(r"speaking as|voice (starts|ends)", l)][since:]
    out, who, began = [], None, None
    for l in log:
        h, m, sec = l[6:18].split(":")
        t = int(h) * 3600 + int(m) * 60 + float(sec)
        if "speaking as" in l:
            who = l.split("speaking as ")[1].split()[0] if "own voice" in l else None
        elif "voice starts" in l:
            began = t
        elif who and began:
            out.append((who, round(t - began, 1)))
    return out
def saver():
    return "SaverActivity" in sh("dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'")
def plug():
    sh("cmd battery unplug; sleep 2; cmd battery set ac 1")
    time.sleep(10)
    return saver()
def locked(name):
    """A picture of the lock screen, and of the wallpaper file behind it."""
    sh("locksettings set-disabled false; input keyevent KEYCODE_POWER; sleep 7; input keyevent KEYCODE_WAKEUP")
    time.sleep(3)
    shot(name)
    if os.environ.get("SHOW"):
        import base64, io
        from PIL import Image
        file = adb("exec-out", "cat /data/system/users/0/wallpaper_lock_orig", check=False)
        if file[:3] == b"\xff\xd8\xff":
            b = io.BytesIO()
            im = Image.open(io.BytesIO(file)).convert("RGB")
            im.resize((432, im.height * 432 // im.width)).save(b, "JPEG", quality=70)
            print("JPEG", name + "-file", base64.b64encode(b.getvalue()).decode(), flush=True)
    sh("wm dismiss-keyguard; sleep 1; input swipe 540 1900 540 600 200; sleep 1; locksettings set-disabled true")
def changed(bit, seconds=60):
    """Waits until the lock screen picture for this day and part of the day has been set."""
    end = time.time() + seconds
    while time.time() < end:
        if bit in sh("logcat -d -s Naal | grep 'picture set'"):
            print("ok   lock screen picture", bit, flush=True)
            return
        time.sleep(3)
    print("MISSING lock screen picture", bit, flush=True)
    problems.append("lock screen picture " + bit)

print("--- probes")
def look(what):
    print("==", what, flush=True)
    t = sh("logcat -d -s Touch").split("MARK")[-1]
    print(re.sub(r"(?m)^\S+ (\S+) +\d+ +\d+ D Touch *: ", r"\1 ", t)[-5000:], flush=True)
print(re.sub(r"(?m)^\S+ (\S+) +\d+ +\d+ D Touch *: ", r"\1 ", sh("logcat -d -s Touch | grep -E 'fling|settled' | tail -40")), flush=True)
def exact(n): return next(((x, y) for t, x, y in texts() if t == n), None)
bad = 0
for n in range(6):
    home(); want("Home page", 20); time.sleep(2)
    for _ in range(4):
        if page().startswith("Apps"): break
        sh("input swipe 900 1200 200 1200 200"); time.sleep(2)
    tap("Add a widget"); time.sleep(3)
    if not exact("Clock"):
        sh("input swipe 540 1700 540 900 400"); time.sleep(1)
    at = exact("Clock")
    if not at: print("no clock"); continue
    sh(f"input tap {at[0]} {at[1]}"); time.sleep(2)
    tap("igital", 5); time.sleep(2)
    for name in ("Create", "CREATE", "Allow", "ALLOW"):
        if at := exact(name): sh(f"input tap {at[0]} {at[1]}"); break
    time.sleep(3)
    if not tiles(): print("no widget", page(), flush=True); shot(f"p-{n}-none"); continue
    b = middle(tiles()[0])
    hold((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    tap("Remove widget", 5); time.sleep(1.5)
    home(); want("Home page", 20); time.sleep(1 if n % 2 else 3)
    sh("log -t Touch MARK; input swipe 900 1200 200 1200 200"); time.sleep(2)
    look(f"after removal {n}")
    p = page(); print("page:", p, flush=True)
    if not p.startswith("Apps"): bad += 1
print("lost swipes:", bad, "of 6", flush=True)
crash = []
if crash:
    print("\n".join(crash[:80]))
    problems.append("crash")
if problems:
    sys.exit("Problems: " + ", ".join(problems))
print("All good")
