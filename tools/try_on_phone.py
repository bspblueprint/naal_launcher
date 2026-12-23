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
print("WebView:", sh("dumpsys package com.google.android.webview | grep versionName").strip().split("\n")[0])

home()
want("Margazhi", 30)
time.sleep(4)
shot("01-morning-wakes-up")
want("I drank", 40)
time.sleep(2)
shot("02-water-reminder")
time.sleep(3.5)
shot("03-water-offer")
tap("I drank")
time.sleep(2.2)
shot("04-drinking")
time.sleep(2.2)
shot("05-happy")
time.sleep(6)
shot("06-morning")

print("--- all apps, search, settings")
sh("input swipe 540 2000 540 700 250")
time.sleep(1.5)
want("All apps")
shot("07-all-apps")
tap("Naal settings")
want("Water reminder")
time.sleep(1)
shot("08-settings")
sh("input swipe 540 1900 540 500 400")
time.sleep(1)
shot("09-settings-more")
home()
time.sleep(1.5)

print("--- a narrower screen with large text, like many real phones")
sh("wm density 540; settings put system font_scale 1.3")
time.sleep(4)
home()
time.sleep(3)
shot("15-large-home")
sh("input swipe 540 2000 540 700 250")
time.sleep(1.5)
shot("16-large-apps")
if tap("Naal settings"):
    time.sleep(1)
    shot("17-large-settings")
    sh("input swipe 540 1900 540 500 400")
    time.sleep(1)
    shot("18-large-settings-more")
home()
sh("wm density 480; settings put system font_scale 1.15")  # a Realme X with its usual display size
time.sleep(4)
home()
time.sleep(3)
shot("19-realme-home")
sh("input swipe 540 2000 540 700 250")
time.sleep(1.5)
shot("19-realme-apps")
home()
sh("wm density reset; settings put system font_scale 1.0")
time.sleep(4)

print("--- the month")
if find("Tamil month calendar", 0):
    problems.append("the calendar button is still at the top")
sh("input swipe 200 1200 900 1200 200")
time.sleep(1.5)
if want("Tamil month calendar") and want("Month page"):
    want("Days to remember")
    time.sleep(1)
    shot("40-month")
    tap("Next month")
    want("Thai Pongal")
    shot("41-next-month")
    # a swipe over the days goes back to the street, and so does the back key
    sh("input swipe 900 1100 200 1100 200")
    time.sleep(1.5)
    want("Home page")
    sh("input swipe 200 1200 900 1200 200")
    time.sleep(1.5)
    want("Month page")
    if find("Thai Pongal", 0):
        problems.append("the calendar did not go back to this month")
    sh("input keyevent KEYCODE_BACK")
    time.sleep(1.5)
    want("Home page")


def settings(text, swipes=8):
    """Opens Naal's settings and scrolls until the text shows."""
    sh("input swipe 540 2000 540 700 250")
    time.sleep(1.5)
    tap("Naal settings")
    time.sleep(1)
    for _ in range(swipes):
        if find(text, 0):
            break
        sh("input swipe 540 1700 540 900 400")
        time.sleep(1)
    return want(text, 2)


print("--- black theme")
if settings("Tamil month"):
    tap("Black")
    time.sleep(1)
    shot("42-black-settings")
    home()
    time.sleep(2)
    shot("43-black-home")
    sh("input swipe 200 1200 900 1200 200")
    time.sleep(1.5)
    if want("Tamil month calendar"):
        shot("44-black-month")
    home()
    time.sleep(1)
    if tap("Talk to him"):
        time.sleep(3)
        shot("45-black-listening")
        sh("input tap 540 1500")
    home()
    time.sleep(2)
    settings("Tamil month")
    tap("Tamil month")
    home()
    time.sleep(1)

print("--- screen saver")
if settings("Show it now"):
    tap("Show it now")
    time.sleep(8)
    shot("46-saver")
    # he does something every few seconds, and never the same thing for long
    was = sh("logcat -d -s Naal | grep -c ' played '")
    time.sleep(35)
    acts = [l.split("played ")[1].split(":")[0] for l in sh("logcat -d -s Naal | grep ' played '").split("\n") if " played " in l][int(was or 0):]
    print("in 35 seconds of the screen saver he did:", " ".join(acts), flush=True)
    if len(set(acts)) < 3:
        problems.append("the screen saver hardly moves")
    shot("46-saver-later")
    sh("input tap 540 1200")
    time.sleep(1)
    home()
sh(f"settings put secure screensaver_enabled 1; settings put secure screensaver_components {PKG}/.saver.NaalDream; am start -n com.android.systemui/.Somnambulator")
time.sleep(8)
shot("47-phones-own-saver")
if PKG not in sh("dumpsys dreams"):
    print("MISSING the phone's own screen saver", flush=True)
    problems.append("dream")
sh("input tap 540 1200; input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
home()
time.sleep(2)

print("--- talking to him")
if tap("Talk to him"):
    time.sleep(1.5)
    shot("10-listening")
    if tap("Thirukkural"):
        time.sleep(2)
        shot("11-thatha-comes")
        want("Thirukkural ")
        time.sleep(1)
        shot("12-thatha-kural")
        time.sleep(22)
if tap("Talk to him"):
    if tap("the time"):
        time.sleep(3.2)
        want("now.")
        shot("13-akka-time")
        time.sleep(8)

print("--- app pages")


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


home()
time.sleep(2)
names = [t for t, x, y in texts() if y > 1500 and "•" not in t and t != "Talk to him"]
print("under the street:", names, flush=True)
mover = names[0] if names else "Phone"
carry(mover, [(1072, 1200, 1.6), (400, 900, .5)], "52-carrying")
print("after taking", mover, "over the edge:", page(), flush=True)
if page() != "Apps page 1 of 1" or mover not in [t for t, x, y in texts()]:
    problems.append("no new page")
shot("53-second-page")
sh("input swipe 200 1200 900 1200 200")
time.sleep(1.5)
if page() != "Home page" or mover in [t for t, x, y in texts() if y > 1500]:
    problems.append("swipe back to the first page")
shot("54-first-page-with-dots")
# the drawer still opens with a swipe up, on both pages, and a second app comes from it
sh("input swipe 900 1200 200 1200 200")
time.sleep(1.5)
sh("input swipe 540 1900 540 600 250")
time.sleep(1.5)
want("Search apps")
extra = next((t for t, x, y in texts() if 700 < y < 1700 and t not in names and len(t) > 3), None)
if extra:
    carry(extra, [(800, 1300, .6)])
    print("from all apps:", extra, page(), flush=True)
    if page() != "Apps page 1 of 1" or extra not in [t for t, x, y in texts()]:
        problems.append("an app from the drawer")
    shot("55-two-apps")
    # it is all there after the app was closed
    sh(f"am force-stop {PKG}")
    home()
    time.sleep(5)
    sh("input swipe 900 1200 200 1200 200")
    time.sleep(1.5)
    now = [t for t, x, y in texts()]
    if mover not in now or extra not in now:
        problems.append("the pages were not kept")
    # dropped at the top it leaves the home screen, but stays installed
    carry(extra, [(540, 150, .5)], "56-taking-off")
    if extra in [t for t, x, y in texts()]:
        problems.append("an app was not taken off")
# taken back to the street, its page goes away
carry(mover, [(8, 1200, 1.6), (150, 1900, .5)])
print("back under the street:", page(), [t for t, x, y in texts() if y > 1500], flush=True)
if page() != "Home page" or mover not in [t for t, x, y in texts() if y > 1500]:
    problems.append("the way back")
shot("57-back")
sh("input swipe 900 1200 200 1200 200")
time.sleep(1.5)
want("Open all apps")
shot("57-no-apps-yet")
home()
time.sleep(2)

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

print("--- the voices")
if settings("Phone’s voices"):
    find("Akka", 60)  # it listens to each voice once
    shot("50-voices-tamil")
    seen = texts()
    top = next((y for t, x, y in seen if t == "Voices"), 0)
    english = next(((x, y) for t, x, y in seen if t == "English" and y > top), None)
    if top and english:
        sh(f"input tap {english[0]} {english[1]}")
        time.sleep(1)
        find("Akka", 60)
        time.sleep(1)
        shot("50-voices-english")
        tap("Woman 1", 3)
        time.sleep(5)
    home()
    time.sleep(2)

print("--- listening in Tamil")
if settings("Talk to him in"):
    seen = texts()
    row = next((y for t, x, y in seen if t == "Talk to him in"), 0)
    chip = next(((x, y) for t, x, y in seen if t == "தமிழ்" and y > row), None)
    if row and chip:
        sh(f"input tap {chip[0]} {chip[1]}")
        time.sleep(1)
        home()
        time.sleep(2)
        if tap("Talk to him"):
            want("கேட்கிறேன்")
            time.sleep(2)
            shot("51-listening-in-tamil")
            time.sleep(14)
            said = [l.split("Naal")[-1] for l in sh("logcat -d -s Naal").split("\n") if "Tamil model" in l]
            print("\n".join(said), flush=True)
            if not any("is ready after" in l for l in said):
                problems.append("the Tamil model did not load")
    if settings("Talk to him in"):
        seen = texts()
        row = next((y for t, x, y in seen if t == "Talk to him in"), 0)
        chip = next(((x, y) for t, x, y in seen if t == "English" and y > row), None)
        if chip:
            sh(f"input tap {chip[0]} {chip[1]}")
    home()
    time.sleep(2)

print("--- not now")
sh("input keyevent KEYCODE_POWER; sleep 1")
clock("2026-12-22", 9, 30)
sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
home()
if tap("Not now", 30):
    time.sleep(1.8)
    shot("14-sad")
    time.sleep(6)

print("--- Naal's own Tamil voices")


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


said = lambda: len([l for l in sh("logcat -d -s Naal").split("\n") if re.search(r"speaking as|voice (starts|ends)", l)])
language("தமிழ்")
for chip, who, least, most in (("நேரம் என்ன?", "AKKA", 2, 5.5), ("திருக்குறள்", "THATHA", 5, 40), ("இன்று என்ன நாள்?", "BOY", 4, 9)):
    before = said()
    if tap("Talk to him") and tap(chip, 15):
        time.sleep(8)
        shot("58-own-voice-" + who.lower())
        time.sleep(26 if who == "THATHA" else 8)
        heard = own(before)
        print(chip, heard, flush=True)
        if not heard or heard[-1][0] != who or not least <= heard[-1][1] <= most:
            problems.append("own voice of " + who)

print("--- thatha's stories")
if tap("Talk to him") and tap("கதை சொல்லு", 15):
    time.sleep(9)
    shot("59-story")
    first = texts()
    awake = lambda: re.search(r"SCREEN_BRIGHT_WAKE_LOCK\s+'WindowManager", sh("dumpsys power")) is not None
    lit = awake()
    time.sleep(25)
    shot("59-story-later")
    later = texts()
    body = lambda seen: max((t for t, _, _ in seen), key=len)
    print("kept on:", lit, "| first:", body(first)[:40], "| later:", body(later)[:40], flush=True)
    if not lit:
        problems.append("the screen can go off during a story")
    if len(body(later)) < 40 or body(first) == body(later):
        problems.append("the story did not go on")
    home()
    time.sleep(1)
    tap("Talk to him", 5)  # a tap stops him
    time.sleep(3)
    if awake():
        problems.append("the screen stays on after a story")
before = said()
if tap("Talk to him") and tap("இன்று ஒரு தகவல்", 15):
    time.sleep(48)
    shot("59-thagaval")
    heard = own(before)
    print("thagaval", heard, flush=True)
    if len(heard) < 4 or any(w != "THATHA" for w, _ in heard):
        problems.append("thagaval")
language("English")

print("--- the hours of the day")
for name, date, hour, wait in [
    ("20-midday", "2026-12-22", 12, 7), ("21-afternoon", "2026-12-22", 15, 6), ("22-evening", "2026-12-22", 19, 6), ("23-night", "2026-12-22", 23, 6),
    ("24-before-dawn", "2026-12-23", 4, 6), ("25-pongal", "2027-01-15", 7, 9), ("26-aadi", "2027-07-20", 16, 6), ("27-deepavali", "2027-10-28", 19, 7),
]:
    sh("input keyevent KEYCODE_POWER; sleep 1")
    clock(date, hour, 50)
    sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
    home()
    time.sleep(wait)
    shot(name + "-a")
    if find("Not now", 1):
        tap("Not now", 1)
        time.sleep(9)
    shot(name + "-b")

print("--- tearing the sheet")
sh("input swipe 540 450 560 1300 900")
time.sleep(2.5)
want("இன்று")
shot("30-next-day")
home()
want("28 October 2027")
shot("31-back-to-today")

print("--- the charger, on the home screen")
if find("Not now", 2):
    tap("Not now", 1)
    time.sleep(8)


def saver():
    return "SaverActivity" in sh("dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'")


def plug():
    sh("cmd battery unplug; sleep 2; cmd battery set ac 1")
    time.sleep(10)
    return saver()


sh("svc power stayon false")
print("the screen saver", "opened" if plug() else "DID NOT OPEN", flush=True)
if not saver():
    problems.append("charger")
shot("48-charger")
time.sleep(12)
shot("48-charger-later")
sh("input tap 540 1200")
time.sleep(3)
if saver():
    problems.append("a touch did not close the screen saver")
if plug():
    problems.append("the screen saver came straight back after a touch")
sh("am start -a android.settings.SETTINGS")
time.sleep(3)
if plug():
    problems.append("the screen saver opened over another app")
sh("cmd battery reset; svc power stayon true")
home()
time.sleep(2)

print("--- the lock screen")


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


sh("input keyevent KEYCODE_POWER; sleep 1")
clock("2026-12-23", 8, 30)
sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
home()
time.sleep(6)
if find("Not now", 8):
    tap("Not now", 1)
    time.sleep(8)
if settings("Picture on the lock screen"):
    shot("49-lock-setting")
    tap("Picture on the lock screen")
    changed("2026-12-23-1")
    time.sleep(25)  # the next one is painted meanwhile
    sets = lambda: int(sh("logcat -d -s Naal | grep -c 'picture set'").strip() or 0)
    before = sets()
    home()  # out of the settings first
    time.sleep(1)
    if settings("Put it up again"):
        shot("49-lock-status")
        tap("Put it up again")
        time.sleep(12)
        print("put up again:", before, "to", sets(), flush=True)
        if sets() == before:
            problems.append("lock screen picture not put up again")
    home()
    locked("49-lock-morning")
    # later, with another app open, the alarm has to change it
    sh("am start -a android.settings.SETTINGS")
    for hour, bit, name in ((10, "2026-12-23-2", "midday"), (18, "2026-12-23-4", "evening")):
        clock("2026-12-23", hour, 0)
        changed(bit)
        locked("49-lock-" + name)
        sh("am start -a android.settings.SETTINGS")
    home()
    time.sleep(5)
    if settings("Picture on the lock screen"):
        tap("Picture on the lock screen")
        time.sleep(4)
        if sh("ls /data/system/users/0/wallpaper_lock_orig").startswith("/data"):
            problems.append("the lock screen picture was not taken off")
        locked("49-lock-off")
    print("\n".join(l.split("Naal")[-1] for l in sh("logcat -d -s Naal").split("\n") if "lock screen" in l), flush=True)
    home()

log = adb("logcat", "-d", check=False).decode("utf8", "replace")
crash = [l for l in adb("logcat", "-b", "crash", "-d", check=False).decode("utf8", "replace").split("\n") if "beginning of" not in l and l.strip()] + [l for l in log.split("\n") if f"ANR in {PKG}" in l]
mine = [l for l in log.split("\n") if "AndroidRuntime" in l or "chromium" in l]
open(f"{OUT}/log.txt", "w").write("\n".join(mine[-300:]))
print("\n".join(l.split("Naal")[-1] for l in log.split("\n") if " played " in l or "the voice stopped" in l))
print("--- who speaks")
print("\n".join(l.split("Naal")[-1] for l in log.split("\n") if re.search(r"Naal.*: (voice .* Hz|speaking as)", l)))
print("--- voice and mouth")
speech = [l for l in log.split("\n") if re.search(r"Naal.*: (voice (starts|ends)|mouth (moves|stops))", l)]
print("\n".join(l[6:18] + l.split("Naal")[-1] for l in speech))
# nobody may move their mouth unless the phone is speaking just then
speaking = mouth = False
for word in (l.rsplit(": ", 1)[-1].strip() for l in speech):
    speaking = word == "voice starts" or speaking and word != "voice ends"
    if word == "mouth moves":
        mouth = True
        if not speaking:
            problems.append("mouth without voice")
if not mouth and any("voice starts" in l for l in speech):
    problems.append("voice without mouth")
print(sh(f"dumpsys gfxinfo {PKG} | grep -E 'Total frames|Janky frames|percentile' | head -8"))
print("memory:", sh(f"dumpsys meminfo {PKG} | grep -E 'TOTAL( PSS)?:?'").strip()[:200])
if len(sys.argv) > 3:
    print("--- updates, from an old version")
    adb("uninstall", PKG)
    adb("install", "-g", sys.argv[3])
    sh(f"cmd package set-home-activity {PKG}/.MainActivity; appops set {PKG} REQUEST_INSTALL_PACKAGES allow; date -u {time.strftime('%m%d%H%M%Y', time.gmtime())}")
    home()
    time.sleep(8)
    # it looks once by itself, so the button on the home screen may already be there; then the settings show the update first
    if tap("Update", 15):
        want("Download and install", 5)
        home()
        time.sleep(2)
    # asked for in the settings, it stays in its place
    sh(f"am force-stop {PKG}")
    home()
    time.sleep(6)
    if settings("Check now"):
        was = next((y for t, x, y in texts() if t == "App updates"), 0)
        tap("Check now")
        time.sleep(6)
        now = next((y for t, x, y in texts() if t == "App updates"), 0)
        print("App updates was at", was, "and is at", now, flush=True)
        if abs(now - was) > 40:
            problems.append("App updates moved")
    # GitHub limits how often one address may ask, and test phones share theirs
    for _ in range(4):
        if find("Download and install", 12):
            break
        print("     the app says:", [t for t, x, y in texts() if "GitHub" in t or "version" in t.lower() or "internet" in t.lower()], flush=True)
        print(sh("logcat -d -s Naal:W | tail -8; ping -c 1 -W 3 github.com 2>&1 | tail -2; ping -c 1 -W 3 8.8.8.8 | tail -2; date; ip route"), flush=True)
        time.sleep(20)
        tap("Check again", 2)
    if tap("Download and install", 30):
        # with the same key, Android asks and then installs over the old version; with another key, the app must say so and leave the old one in place
        end = time.time() + 120
        while time.time() < end and not find("different key", 0) and not find("Do you want to install an update", 0):
            time.sleep(2)
        shot("50-update")
        if find("different key", 0):
            print("ok   another key was refused", flush=True)
        elif button := next(((x, y) for t, x, y in texts() if t.lower() in ("install", "update")), None):
            sh(f"input tap {button[0]} {button[1]}")
            time.sleep(25)
            now = sh(f"dumpsys package {PKG} | grep versionCode").strip()
            print("after the update:", now, flush=True)
            if "versionCode=1 " in now + " ":
                problems.append("update not installed")
            home()
            want("Home page", 30)
            shot("51-updated")
        else:
            problems.append("no answer to the update")

    print("--- installing an update, and what can come in between")
    ASK = "Do you want to install an update"

    def button(*names):
        p = next(((x, y) for t, x, y in texts() if t.lower() in names), None)
        if p:
            sh(f"input tap {p[0]} {p[1]}")
        return p

    def wanted():
        return [l for l in sh("logcat -d -s Naal").split("\n") if "Android wants to ask" in l]

    def wants(before):
        """Waits until Android is ready to ask, and tells whether Naal was in front then."""
        for _ in range(60):
            l = wanted()
            if len(l) > before:
                print("    ", l[-1][19:], flush=True)
                return "not in front" not in l[-1]
            time.sleep(1)
        problems.append("Android never wanted to ask")

    def card():
        """Opens the settings with the update from the home screen. Right after the start the phone can be too busy to take a tap."""
        for _ in range(3):
            tap("Update", 20)
            if find("Install now", 6):
                return True
            print("     the tap did nothing:", [t for t, x, y in texts()][:12], flush=True)
            shot("60-no-card")
        return False

    def asks(when):
        if find(ASK, 20):
            print("ok   Android asks", when, flush=True)
        else:
            problems.append("no install question " + when)
            shot("60-no-question")

    # this version, as if the old one had downloaded it and was then stopped
    sh(f"am force-stop {PKG}; rm -f /data/data/{PKG}/cache/Naal-*")
    adb("push", sys.argv[1], "/data/local/tmp/new.apk")
    cache = f"/data/data/{PKG}/cache"
    sh(f"mkdir -p {cache}; cp /data/local/tmp/new.apk {cache}/Naal-{NAME}.apk; chown $(stat -c %u:%g /data/data/{PKG}) {cache} {cache}/Naal-{NAME}.apk; restorecon -R {cache}")
    home()
    time.sleep(6)
    if card():
        shot("60-downloaded")
        before = len(wanted())
        tap("Install now")
        sh("am start -a android.settings.SETTINGS")
        if wants(before):
            problems.append("Naal thought it was in front")
        time.sleep(2)
        home()
        asks("once Naal is back in front")
        shot("61-question")
        home()
        time.sleep(4)
        if find(ASK, 0):
            problems.append("the question keeps coming back")
        if card() and tap("Install now", 5):
            asks("again after it was left")
        if button("cancel") and want("Not installed. You can try again any time.", 15):
            shot("62-not-installed")
        else:
            problems.append("no word after Cancel")
        before = len(wanted())
        button("try again")
        sh("input keyevent KEYCODE_SLEEP")
        if wants(before):
            problems.append("Naal thought it was in front with the screen off")
        time.sleep(2)
        sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
        asks("once the screen is on again")
        button("install", "update")
        time.sleep(20)
        now = sh(f"dumpsys package {PKG} | grep versionName").strip()
        print("after the update:", now, flush=True)
        if NAME not in now:
            problems.append("update not installed")
        home()
        want("Home page", 30)
        time.sleep(3)
        left = sh(f"ls {cache} | grep Naal-").split()
        print("left over:", left, sh(f"dumpsys package installs 2>/dev/null | grep -c 'installerPackageName={PKG}'").strip(), flush=True)
        if left:
            problems.append("the download was left behind")
        shot("63-updated")
    else:
        problems.append("a finished download was forgotten")
if crash:
    print("\n".join(crash[:80]))
    problems.append("crash")
if problems:
    sys.exit("Problems: " + ", ".join(problems))
print("All good")
