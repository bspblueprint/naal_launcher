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
if find("Naal settings", 0) or find("Close", 0):
    problems.append("the app list still has its buttons")
sh("input swipe 540 900 540 2000 250")
time.sleep(1.5)
if find("Search apps", 0):
    problems.append("a swipe down did not close the app list")
open_settings()
want("Water reminder")
shot("08-settings")
for group in ("Home screen", "The boy, ", "Water reminder", "Lock screen", "Screen saver", "App updates", "About Naal"):
    if tap(group, 3):
        time.sleep(1)
        shot("09-settings-" + re.sub(r"[^a-z]+", "-", group.lower()).strip("-"))
        if group in ("The boy, ", "About Naal"):
            sh("input swipe 540 1900 540 500 400")
            time.sleep(1)
            shot("09-settings-" + re.sub(r"[^a-z]+", "-", group.lower()).strip("-") + "-more")
        tap("Back", 3)
        time.sleep(1)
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
if open_settings():
    shot("17-large-settings")
    sh("input swipe 540 1900 540 500 400")  # About is the last one, below the first screen of large text
    time.sleep(1)
    tap("About Naal", 3)
    time.sleep(1)
    shot("18-large-about")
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


print("--- black theme")
if settings("Tamil month"):
    tap("Black")
    time.sleep(1)
    shot("42-black-settings")
    tap("Back", 3)
    time.sleep(1)
    shot("42-black-groups")
    tap("About Naal", 3)
    time.sleep(1)
    shot("42-black-about")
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
print("--- what he can do")
if tap("Talk to him") and tap("What can I ask", 15):
    time.sleep(3)
    shot("84-what-he-can-do")
    want("Open WhatsApp", 5)
home()
time.sleep(1)
for n, (name, number) in enumerate((("Amma", "5550001"), ("Ravi Kumar", "5550002"), ("Ravi Shankar", "5550003"))):
    sh("content insert --uri content://com.android.contacts/raw_contacts --bind account_type:s: --bind account_name:s:")
    raw = (re.findall(r"_id=(\d+)", sh("content query --uri content://com.android.contacts/raw_contacts --projection _id")) or ["1"])[-1]
    sh(f"content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:{raw} --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:'{name}'")
    sh(f"content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:{raw} --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:{number}")
volume = lambda: re.search(r"STREAM_MUSIC:.*?streamVolume:(\d+)", sh("dumpsys audio"), re.S)
top = lambda: sh("dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | head -1").strip()[-90:]
def back_home():
    home()
    time.sleep(2.5)
was = volume()
ask("Volume down", 6)
now = volume()
print("volume:", was and was[1], "->", now and now[1], flush=True)
if was and now and int(now[1]) >= int(was[1]):
    problems.append("volume")
ask("Volume up", 6)
ask("25 times 12", 2.5)
want("25 × 12 = 300", 6)
shot("85-sum")
time.sleep(4)
ask("battery", 2.5)
want("%", 5)
time.sleep(5)
ask("Black theme", 6)
shot("86-black-by-voice")
ask("black theme off", 6)
ask("Show the calendar", 6)
if not page().startswith("Month page"):
    problems.append("show the calendar")
back_home()
ask("Open settings", 6)
want("Water reminder", 5)
back_home()
time.sleep(2)
ask("Open phone settings", 6)
print("open phone settings:", top(), flush=True)
if "settings" not in top().lower():
    problems.append("open an app")
back_home()
ask("Torch on", 5)
print("torch:", [t for t, x, y in texts() if "torch" in t.lower() or "didn’t" in t], flush=True)
shot("87-torch")
back_home()
for question, intent in (("Wake me at 6", "SET_ALARM"), ("Timer for 10 minutes", "SET_TIMER")):
    ask(question, 9)
    started = [l for l in sh("logcat -d -s ActivityTaskManager").split("\n") if intent in l]
    print(question, "->", started[-1][-170:] if started else [t for t, x, y in texts()][:8], flush=True)
    if not started:
        problems.append(question)
    shot("88-" + intent.lower().replace("_", "-"))
    back_home()
calling = lambda: [l for l in sh("logcat -d -s ActivityTaskManager Telecom TelecomFramework").split("\n") if "action.CALL" in l or "action.DIAL" in l]
ask("Call Amma", 6)
want("Shall I call Amma", 5)
shot("89-call-amma")
if calling():
    problems.append("called before the name was tapped")
at = next(((x, y) for t, x, y in texts() if t == "Call"), None)
if at:
    sh(f"input tap {at[0]} {at[1]}")
    time.sleep(4)
    print("after the tap:", (calling() or [top()])[-1][-170:], flush=True)
    if not calling():
        problems.append("the call")
    shot("90-calling")
    sh("input keyevent KEYCODE_ENDCALL")
    time.sleep(2)
else:
    problems.append("no button to call")
sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
back_home()
ask("Call Ravi", 6)
want("Ravi Kumar", 5)
want("Ravi Shankar", 2)
shot("91-which-ravi")
tap("No", 3)
time.sleep(2)
before = len(played())
ask("Tell a joke", 5)
shot("92-joke")
time.sleep(9)
ask("Ask a riddle", 13)
shot("93-riddle")
tap("Tell me", 5)
time.sleep(9)
ask("Sing a song", 5)
shot("94-song")
time.sleep(12)
ask("Dance", 4)
shot("95-dance")
time.sleep(5)
ask("Go to sleep", 7)
time.sleep(4)
shot("96-asleep")
did = played()[before:]
print("he did:", " ".join(did), flush=True)
for clip in ("laugh", "think", "clap", "dance", "rise"):
    if clip not in did:
        problems.append("he did not " + clip)
back_home()
sh(f"pm revoke {PKG} android.permission.READ_CONTACTS; pm revoke {PKG} android.permission.CALL_PHONE")
time.sleep(1)
back_home()
time.sleep(3)
ask("Call Amma", 10)
if want("Allow", 10):
    shot("97-android-asks-for-contacts")
    for _ in range(2):
        at = next(((x, y) for t, x, y in texts() if t.lower() == "allow"), None)
        if at:
            sh(f"input tap {at[0]} {at[1]}")
            time.sleep(2)
    want("Shall I call Amma", 15)
    shot("98-asks-again")
back_home()
print("--- a notification")
if settings("Say which app"):
    shot("100-bell")
    tap("Say which app")
    time.sleep(2.5)
    shot("101-android-asks")
    sh(f"cmd notification allow_listener {PKG}/{PKG}.notice.Bell")
    sh("input keyevent KEYCODE_BACK")
    time.sleep(2)
    shot("102-bell-on")
    back_home()
    time.sleep(3)
    print(subprocess.run(["adb", "emu", "sms", "send", "5550001", "A secret message"], capture_output=True).stdout.decode().strip(), flush=True)
    said = want("A notification has come", 15)
    seen = [t for t, x, y in texts()]
    shot("103-notification")
    print("he says:", [t for t in seen if "otification" in t or "essag" in t], flush=True)
    if any("secret" in t for t in seen):
        problems.append("he showed what the notification says")
back_home()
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
crash = []
if crash:
    print("\n".join(crash[:80]))
    problems.append("crash")
if problems:
    sys.exit("Problems: " + ", ".join(problems))
print("All good")
