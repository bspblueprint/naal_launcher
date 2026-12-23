"""Has the boy sing his songs: python sing.py <folder with ta/fastpitch and ta/hifigan> <work folder of make.py>.

The same voice as in make.py, but every syllable gets a note and a length. The words are in Fun.kt; the tunes were written for Naal.
"""
import os, re, subprocess, sys
import numpy as np, soundfile as sf, torch
from fractions import Fraction
from scipy.signal import resample_poly

from make import CAST, RATE, Voice, spoken
from pack import key

BEAT = .28  # seconds, before the voice is made higher
# line: (note in semitones above the lowest, length in beats) for each syllable
SONGS = {
    "மழையே மழையே வா வா!": "4 1 5 1 7 2 4 1 5 1 7 2 9 2 7 2",
    "மண்ணின் வாசம் தா தா!": "5 1 5 1 4 1 2 1 4 2 0 2",
    "குட்டிக் குடையில் நான் வருவேன்!": "0 1 2 1 4 .5 4 .5 5 1 7 1 9 .5 9 .5 7 2",
    "கூடவே ஆடலாம் வா வா!": "9 1 7 .5 5 1.5 4 1 5 .5 2 1.5 4 1 0 2",
    "சின்னச் சின்ன ரயில் வண்டி!": "0 1 0 1 4 1 4 1 7 .5 7 1.5 5 1 4 1",
    "சீட்டி அடிக்குது கேளு!": "5 1 5 1 4 .5 4 .5 2 .5 2 .5 4 2 0 2",
    "ஜன்னல் ஓரம் நான் உட்கார்ந்தால்!": "7 1 7 1 9 1 9 1 7 1 5 .5 4 .5 5 2",
    "ஊரே நகருது பாரு!": "4 1 5 1 7 .5 5 .5 4 .5 2 .5 2 2 0 2",
}
LOWEST = 165  # Hz, before the voice is made higher
SIGNS = "\u0bbe\u0bbf\u0bc0\u0bc1\u0bc2\u0bc6\u0bc7\u0bc8\u0bca\u0bcb\u0bcc"
PULLI = "\u0bcd"


def syllables(text):
    """Which characters belong to each syllable; a letter without a vowel closes the one before it."""
    out = []
    for i, c in enumerate(text):
        if c in SIGNS or c == PULLI:
            continue
        if not "\u0b80" <= c <= "\u0bff":
            continue
        after = text[i + 1] if i + 1 < len(text) else ""
        if after == PULLI:
            if out and out[-1][-1] < i:
                out[-1] += [i, i + 1]
            continue
        out.append([i] + ([i + 1] if after and after in SIGNS else []))
    return out


def pitch_of(y):
    """The middle pitch in Hz."""
    found = []
    for at in range(0, len(y) - 2048, 512):
        s = y[at:at + 2048]
        if (s ** 2).mean() < 1e-4:
            continue
        r = np.correlate(s, s, "full")[2047:]
        lo, hi = RATE // 600, RATE // 120
        p = lo + int(np.argmax(r[lo:hi]))
        if r[p] > .5 * r[0]:
            found.append(RATE / p)
    return float(np.median(found)) if found else 0.


class Singer(Voice):
    def __init__(self, folder):
        super().__init__(folder)
        self.plain_durations = self.net.format_durations
        self.plain_pitch = self.net._forward_pitch_predictor

    def render(self, text, frames=None, pitch=None):
        ids = torch.tensor([[self.ids[x] for x in text]])
        net = self.net
        net.length_scale = 1.
        net.format_durations = (lambda log, mask: torch.tensor(frames).float().view(1, 1, -1)) if frames else self.plain_durations

        def predict(o_en, mask):
            emb, p, dr = self.plain_pitch(o_en, mask)
            p = torch.tensor(pitch).float().view(1, 1, -1)
            return net.pitch_emb(p), p, dr
        net._forward_pitch_predictor = predict if pitch else self.plain_pitch
        out = net.inference(ids, {"d_vectors": None, "speaker_ids": torch.tensor([CAST["BOY"][0]])})
        return self.gen.inference(out["model_outputs"].transpose(1, 2)).squeeze().numpy(), out

    def tune(self):
        """How the model's own measure of pitch goes with Hz, where it holds a steady voice."""
        text = "வா வா வா வா வா வா,"
        points = []
        for p in np.arange(0, 2.6, .5):
            y, _ = self.render(text, [14 if c != " " else 1 for c in text], [p] * len(text))
            if pitch_of(y) > (points[-1][1] if points else 0):
                points.append((p, pitch_of(y)))
        return points

    def sing(self, line, points):
        text = spoken(line)
        text = "".join(c for c in text if c in self.ids)
        notes = SONGS[line].split()
        notes = [(float(a), float(b)) for a, b in zip(notes[::2], notes[1::2])]
        parts = syllables(text)
        assert len(parts) == len(notes), (line, len(parts), len(notes), ["".join(text[i] for i in p) for p in parts])
        hop = 256 / RATE
        frames, pitch = [1] * len(text), [0.] * len(text)
        xs, ys = [h for _, h in points], [p for p, _ in points]
        for part, (note, beats) in zip(parts, notes):
            total = round(beats * BEAT / hop)
            hz = LOWEST * 2 ** (note / 12)
            level = float(np.interp(hz, xs, ys))
            quick = [i for i in part if text[i] == PULLI or (i + 1 < len(text) and text[i + 1] == PULLI)]
            signs = [i for i in part if text[i] in SIGNS]
            body = signs[0] if signs else part[0]
            for i in part:
                frames[i] = 4 if i in quick else 6
                pitch[i] = level
            frames[body] = max(4, total - sum(frames[i] for i in part if i != body))
        # a few tries, each one moving the syllables that came out too high or too low
        best = None
        for _ in range(5):
            y, _ = self.render(text, frames, pitch)
            at, off, fixes = 0, [], []
            for part, (note, beats) in zip(parts, notes):
                piece = y[int(at * RATE):int((at + beats * BEAT) * RATE)]
                at += beats * BEAT
                hz = pitch_of(np.pad(piece, (0, 2600)))
                wrong = 12 * np.log2(hz / LOWEST) - note if hz else 0.
                off.append(abs(wrong))
                fixes.append((part, wrong))
            if best is None or np.mean(off) < best[0]:
                best = (float(np.mean(off)), y)
            for part, wrong in fixes:
                for i in part:
                    pitch[i] -= max(-3., min(3., wrong)) * .12
        self.off = best[0]
        return best[1]


if __name__ == "__main__":
    folder, work = sys.argv[1:3]
    voice = Singer(folder)
    points = voice.tune()
    up = Fraction(CAST["BOY"][1]).limit_denominator(50)
    for line in SONGS:
        y = voice.sing(line, points)
        y = resample_poly(y, up.denominator, up.numerator)
        y = y * (.12 / np.sqrt((y[abs(y) > .02] ** 2).mean()))
        y = np.where(abs(y) > .7, np.sign(y) * (.7 + .25 * np.tanh((abs(y) - .7) / .25)), y)
        file = f"{work}/BOY/{key(line)}.ogg"
        sf.write(work + "/song.wav", y, RATE)
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", work + "/song.wav", "-c:a", "libopus", "-b:a", "24k", "-vbr", "on", "-application", "audio", "-f", "ogg", file], check=True)
        print(round(len(y) / RATE, 2), "s", f"{voice.off:.1f} semitones off")
    os.remove(work + "/song.wav")
