"""Puts the recordings into a few files with an index: python pack.py <work folder of make.py>. Stops if a line is missing."""
import hashlib, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = HERE + "/../../app/src/main/assets"
MOST = 40_000_000  # so that no file is too large for GitHub


def key(text):
    return hashlib.sha1(text.encode()).hexdigest()[:12]


def stories():
    """Thatha's stories, a sentence at a time, cut as Stories.kt does."""
    told = [l for l in open(ASSETS + "/stories.txt", encoding="utf8").read().split("\n") if l and l[0] != "#"]
    return [("THATHA", t) for l in told for t in re.split(r"(?<=[.!?]) ", l)]


def answers():
    """(who, line) for every answer: the fixed and joined pieces first, then the couplets, then their meanings."""
    out = [tuple(l.split("\t")) for l in open(HERE + "/lines.tsv", encoding="utf8").read().split("\n") if l]
    kural = [l.split("\t") for l in open(ASSETS + "/kural.tsv", encoding="utf8").read().split("\n") if l]
    return out + [("THATHA", f"{k[1]} {k[2]}") for k in kural] + [("THATHA", k[3]) for k in kural]


def lines():
    return answers() + stories()


if __name__ == "__main__":
    out = ASSETS + "/voice"
    os.makedirs(out, exist_ok=True)
    for f in os.listdir(out):
        if f.endswith(".pak"):
            os.remove(f"{out}/{f}")
    index = []
    # the stories have a file of their own, so that a new story doesn't change the large files
    said = set(answers())
    groups = [(who, who.lower(), {t for w, t in said if w == who}) for who in ("AKKA", "BOY", "THATHA")]
    groups.append(("THATHA", "stories", {t for w, t in stories() if (w, t) not in said}))
    for who, group, texts in groups:
        number, file = 0, None
        for text in sorted(texts):
            data = open(f"{sys.argv[1]}/{who}/{key(text)}.ogg", "rb").read()
            if file and file.tell() + len(data) > MOST:
                file.close()
                number, file = number + 1, None
            name = f"{group}{number}"
            file = file or open(f"{out}/{name}.pak", "wb")
            index.append(f"{who}/{key(text)}\t{name}\t{file.tell()}\t{len(data)}")
            file.write(data)
        file.close()
    open(out + "/index.tsv", "w").write("\n".join(sorted(index)) + "\n")
    print(len(index), "recordings,", sum(os.path.getsize(f"{out}/{f}") for f in os.listdir(out)) // 1000, "kB")
