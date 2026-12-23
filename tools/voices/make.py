"""Records everything Naal says in Tamil, with AI4Bharat's Tamil voices, into app/src/main/assets/voice.

To give someone another voice, change their row in CAST, delete their recordings in the work folder and run this again:
    python make.py <folder with ta/fastpitch and ta/hifigan> <work folder> [part of] [parts]
It needs torch, coqui-tts, scipy, soundfile and ffmpeg. The voices come from the release "v1-checkpoints-release" of
github.com/AI4Bharat/Indic-TTS (ta.zip). Then run pack.py.
"""
import json, os, re, subprocess, sys, unicodedata
from fractions import Fraction
import numpy as np, soundfile as sf, torch
from scipy.signal import resample_poly
from TTS.tts.configs.fast_pitch_config import FastPitchConfig
from TTS.tts.models.forward_tts import ForwardTTS, ForwardTTSArgs
from TTS.vocoder.models.hifigan_generator import HifiganGenerator

from pack import key, lines

# who: the speaker (0 a woman, 1 a man), how much higher the whole voice is made, and how slowly they speak
CAST = {"AKKA": (0, 1.07, 1.08), "BOY": (0, 1.22, 1.05), "THATHA": (1, .86, 1.15)}
RATE = 22050

UNITS = "|ஒன்று|இரண்டு|மூன்று|நான்கு|ஐந்து|ஆறு|ஏழு|எட்டு|ஒன்பது|பத்து|பதினொன்று|பன்னிரண்டு|பதிமூன்று|பதினான்கு|பதினைந்து|பதினாறு|பதினேழு|பதினெட்டு|பத்தொன்பது".split("|")
TENS = {2: ("இருபது", "இருபத்து"), 3: ("முப்பது", "முப்பத்து"), 4: ("நாற்பது", "நாற்பத்து"), 5: ("ஐம்பது", "ஐம்பத்து"), 6: ("அறுபது", "அறுபத்து"), 7: ("எழுபது", "எழுபத்து"), 8: ("எண்பது", "எண்பத்து"), 9: ("தொண்ணூறு", "தொண்ணூற்று")}
HUNDREDS = {1: ("நூறு", "நூற்று"), 2: ("இருநூறு", "இருநூற்று"), 3: ("முந்நூறு", "முந்நூற்று"), 4: ("நானூறு", "நானூற்று"), 5: ("ஐந்நூறு", "ஐந்நூற்று"), 6: ("அறுநூறு", "அறுநூற்று"), 7: ("எழுநூறு", "எழுநூற்று"), 8: ("எண்ணூறு", "எண்ணூற்று"), 9: ("தொள்ளாயிரம்", "தொள்ளாயிரத்து")}
SIGNS = {"ஒ": "ொ", "இ": "ி", "ஐ": "ை", "ஆ": "ா", "ஏ": "ே", "எ": "ெ"}
HALF = "|ஒன்றரை|இரண்டரை|மூன்றரை|நான்கரை|ஐந்தரை|ஆறரை|ஏழரை|எட்டரை|ஒன்பதரை|பத்தரை|பதினொன்றரை|பன்னிரண்டரை".split("|")
STARS = dict(zip(
    "Aswini Bharani Karthigai Rohini Mirugasirisham Thiruvathirai Punarpoosam Poosam Ayilyam Magam Pooram Uthiram Hastham Chithirai Swathi Visakam Anusham Kettai Moolam Pooradam Uthiradam Thiruvonam Avittam Sathayam Poorattathi Uthirattathi Revathi".split(),
    "அஸ்வினி பரணி கார்த்திகை ரோகிணி மிருகசீரிஷம் திருவாதிரை புனர்பூசம் பூசம் ஆயில்யம் மகம் பூரம் உத்திரம் ஹஸ்தம் சித்திரை சுவாதி விசாகம் அனுஷம் கேட்டை மூலம் பூராடம் உத்திராடம் திருவோணம் அவிட்டம் சதயம் பூரட்டாதி உத்திரட்டாதி ரேவதி".split(),
))


def number(n):
    if n >= 1000:
        assert 2000 <= n < 3000
        return "இரண்டாயிரம்" if n == 2000 else "இரண்டாயிரத்து " + number(n - 2000)
    if n >= 100:
        whole, stem = HUNDREDS[n // 100]
        return whole if n % 100 == 0 else stem + " " + number(n % 100)
    if n < 20:
        return UNITS[n]
    whole, stem = TENS[n // 10]
    if n % 10 == 0:
        return whole
    unit = UNITS[n % 10]
    # இருபத்து + ஒன்று is said as one word, இருபத்தொன்று
    return stem[:-1] + SIGNS[unit[0]] + unit[1:] if unit[0] in SIGNS else stem + " " + unit


def thousands(n, more):
    """மூவாயிரம், or மூவாயிரத்து when more follows."""
    end = "யிரத்து" if more else "யிரம்"
    odd = {1: "ஆ", 2: "இரண்டா", 3: "மூவா", 5: "ஐயா", 11: "பதினோரா"}
    if n in odd:
        return odd[n] + end
    if n > 20 and n % 10 == 1:
        return TENS[n // 10][1][:-1] + "ோரா" + end
    return number(n)[:-1] + "ா" + end


def spoken(text):
    """The line in letters only, the way it is read aloud."""
    for en, ta in STARS.items():
        text = text.replace("நட்சத்திரம் " + en, "நட்சத்திரம் " + ta)
    text = re.sub(r"\b(\d+):30\b", lambda m: HALF[int(m[1])] + " மணி", text)
    text = re.sub(r"\b(\d+)(?= (?:முதல்|வரை))", lambda m: ("ஒரு" if m[1] == "1" else number(int(m[1]))) + " மணி", text)
    text = re.sub(r"(\d+) (ஆயிரத்து|ஆயிரம்)", lambda m: thousands(int(m[1]), m[2] == "ஆயிரத்து"), text)
    text = re.sub(r"\b1(?= (?:மணி|நிமிடம்|விநாடி|லட்ச|சதவீதம்))", "ஒரு", text)
    text = re.sub(r"\b0(?=\W|$)", "பூஜ்ஜியம்", text)
    text = re.sub(r"\d+", lambda m: number(int(m[0])), text)
    return unicodedata.normalize("NFC", text)


class Voice:
    def __init__(self, folder):
        torch.set_grad_enabled(False)
        config = json.load(open(folder + "/fastpitch/config.json"))
        c = config["characters"]
        self.ids = {x: i for i, x in enumerate([c["pad"], *c["punctuations"], *c["characters"], c["blank"]])}
        args = {k: v for k, v in config["model_args"].items() if k in ForwardTTSArgs.__dataclass_fields__}
        args["speakers_file"] = folder + "/fastpitch/speakers.pth"
        self.net = ForwardTTS(FastPitchConfig(model_args=ForwardTTSArgs(**args), use_speaker_embedding=True, speakers_file=args["speakers_file"]))
        self.net.load_state_dict(torch.load(folder + "/fastpitch/best_model.pth", map_location="cpu", weights_only=True, mmap=True)["model"])
        self.net.eval()
        p = json.load(open(folder + "/hifigan/config.json"))["generator_model_params"]
        self.gen = HifiganGenerator(80, 1, p["resblock_type"], p["resblock_dilation_sizes"], p["resblock_kernel_sizes"], p["upsample_kernel_sizes"], p["upsample_initial_channel"], p["upsample_factors"], inference_padding=5)
        weights = torch.load(folder + "/hifigan/best_model.pth", map_location="cpu", weights_only=True, mmap=True)["model"]
        self.gen.load_state_dict({k[8:]: v for k, v in weights.items() if k.startswith("model_g.")})
        self.gen.eval()
        self.gen.remove_weight_norm()

    def say(self, text, who):
        speaker, higher, slow = CAST[who]
        text = spoken(text)
        if text[-1] not in ".,!?":
            text += ","  # so that it sounds as if more is coming
        # a single word comes out hurried, so it is spoken after another one, which is cut away again
        lead = [self.ids[x] for x in "வணக்கம், "] if " " not in text else []
        self.net.length_scale = slow * higher
        ids = torch.tensor([lead + [self.ids[x] for x in text if x in self.ids]])
        out = self.net.inference(ids, {"d_vectors": None, "speaker_ids": torch.tensor([speaker])})
        y = self.gen.inference(out["model_outputs"].transpose(1, 2)).squeeze().numpy()
        if lead:
            timing = out["alignments"].squeeze(0)
            timing = timing if timing.shape[0] == ids.shape[1] else timing.T
            y = y[max(0, int(timing[:len(lead)].sum()) - 1) * 256:]
        f = Fraction(higher).limit_denominator(50)
        y = resample_poly(y, f.denominator, f.numerator)
        # cut the silence at both ends; the app adds its own
        n = RATE // 100
        level = np.sqrt(np.convolve(y ** 2, np.ones(n) / n, "same"))
        loud = np.where(level > max(.004, level.max() * .025))[0]
        y = y[max(0, loud[0] - n * 2):loud[-1] + n * 5]
        y = y * (.11 / np.sqrt((y[level[max(0, loud[0] - n * 2):loud[-1] + n * 5] > level.max() * .1] ** 2).mean()))
        y = np.where(abs(y) > .7, np.sign(y) * (.7 + .25 * np.tanh((abs(y) - .7) / .25)), y)
        ramp = np.linspace(0, 1, n)
        y[:n] *= ramp
        y[-n:] *= ramp[::-1]
        return y


if __name__ == "__main__":
    torch.set_num_threads(1)
    folder, work = sys.argv[1:3]
    part, parts = (int(sys.argv[3]), int(sys.argv[4])) if len(sys.argv) > 4 else (0, 1)
    voice = Voice(folder)
    for i, (who, text) in enumerate(lines()):
        file = f"{work}/{who}/{key(text)}.ogg"
        if i % parts != part or os.path.exists(file):
            continue
        os.makedirs(os.path.dirname(file), exist_ok=True)
        y = voice.say(text, who)
        wav = f"{work}/{part}.wav"
        sf.write(wav, y, RATE)
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", wav, "-c:a", "libopus", "-b:a", "16k", "-vbr", "on", "-application", "audio", "-f", "ogg", file + ".new"], check=True)
        os.replace(file + ".new", file)
