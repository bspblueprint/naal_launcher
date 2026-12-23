"""Puts the recordings into a few files with an index: python pack.py <work folder of make.py>. Stops if a line is missing."""
import hashlib, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = HERE + "/../../app/src/main/assets"
MOST = 40_000_000  # so that no file is too large for GitHub


def key(text):
    return hashlib.sha1(text.encode()).hexdigest()[:12]


def lines():
    """(who, line) for everything: the fixed and joined pieces first, then the couplets, then their meanings."""
    out = [tuple(l.split("\t")) for l in open(HERE + "/lines.tsv", encoding="utf8").read().split("\n") if l]
    kural = [l.split("\t") for l in open(ASSETS + "/kural.tsv", encoding="utf8").read().split("\n") if l]
    return out + [("THATHA", f"{k[1]} {k[2]}") for k in kural] + [("THATHA", k[3]) for k in kural]


if __name__ == "__main__":
    out = ASSETS + "/voice"
    os.makedirs(out, exist_ok=True)
    for f in os.listdir(out):
        if f.endswith(".pak"):
            os.remove(f"{out}/{f}")
    index = []
    for who in ("AKKA", "BOY", "THATHA"):
        number, file = 0, None
        for text in sorted({t for w, t in lines() if w == who}):
            data = open(f"{sys.argv[1]}/{who}/{key(text)}.ogg", "rb").read()
            if file and file.tell() + len(data) > MOST:
                file.close()
                number, file = number + 1, None
            name = f"{who.lower()}{number}"
            file = file or open(f"{out}/{name}.pak", "wb")
            index.append(f"{who}/{key(text)}\t{name}\t{file.tell()}\t{len(data)}")
            file.write(data)
        file.close()
    open(out + "/index.tsv", "w").write("\n".join(sorted(index)) + "\n")
    print(len(index), "recordings,", sum(os.path.getsize(f"{out}/{f}") for f in os.listdir(out)) // 1000, "kB")
