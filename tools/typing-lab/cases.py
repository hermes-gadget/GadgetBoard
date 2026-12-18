# SPDX-License-Identifier: GPL-3.0-only
"""Offline synthetic British/American QWERTY corpus. No messages or dictionaries needed."""
import hashlib
from pathlib import Path
import random

SMOKE = dict(teh="the", definatly="definitely", recieve="receive", freind="friend",
             seperate="separate", wrold="world", tommorow="tomorrow")
# Exclude the families used by v5.0.1 rules and development tests from the blind suite.
DEVELOPMENT = """
accommodat achiev address apparent argument because believ business calendar coming
conscious definit disappear embarrass environment existence experience final friend
government happen immediate independ interest knowledge language maintenan necessar
occur opportun piece people probabl real receiv recommend remember restaurant separat
success surprise tomorrow tongue until weird which writ world typ coffee letter stop
their there hello
""".split()
# A mechanical deletion can result in a real word. Never label one a mandatory fix.
AMBIGUOUS = set("modeling booing hose nit oder brach bots drove tale".split())


def bank(locale):
    pairs = {}
    for line in Path(__file__).with_name("words.txt").read_text().splitlines():
        if not line or line.startswith("#"):
            continue
        left, right, words = line.split("|")
        for w in words.split():
            term = w.split("/")[0 if locale == "en-GB" else -1]
            assert term.isascii() and term.isalpha() and term.islower()
            if term not in pairs and not term.startswith(tuple(DEVELOPMENT)):
                pairs[term] = (left + " ", right + " ", "/" in w)
    return pairs


def seed(s):
    return int(hashlib.sha256(s.encode()).hexdigest()[:12], 16)


def mutations(term, kind):
    if kind == "sound":
        for a, b in (("ph", "f"), ("tion", "shun"), ("ght", "t"), ("ck", "k"),
                     ("ea", "ee"), ("ee", "ea"), ("ou", "ow"), ("ow", "ou"),
                     ("ch", "tch"), ("qu", "kw"), ("sh", "sch"), ("ss", "s"),
                     ("igh", "i"), ("ai", "ay"), ("oo", "u"), ("er", "ur")):
            if a in term:
                yield term.replace(a, b, 1)
        return
    for i in range(1, len(term)-1):
        a, b, tail = term[:i], term[i], term[i+1:]
        if kind == "repeat":
            yield a + b + b + tail
        elif kind == "omit":
            yield a + tail
        elif kind == "transpose" and b != tail[0]:
            yield a + tail[0] + b + tail[1:]
        elif kind == "neighbour":
            for row in ("qwertyuiop", "asdfghjkl", "zxcvbnm"):
                if b in row:
                    for j in (row.index(b)-1, row.index(b)+1):
                        if 0 <= j < len(row):
                            yield a + row[j] + tail


def suite(locale):
    words = bank(locale)
    rng = random.Random(501)
    available = list(words)
    rng.shuffle(available)
    # Keep regional forms in the control set, independent of the keyboard dictionary.
    controls = sorted(available, key=lambda w: not words[w][2])[:1000]
    cases = []
    for w in controls:
        cases.append(dict(kind="regional" if words[w][2] else "control", prefix=words[w][0],
                          typed=w, expected=w, group="control"))
    seen = set()
    known = set(words) | set(DEVELOPMENT)
    for kind, n in (("sound", 70), ("transpose", 105), ("repeat", 100),
                    ("omit", 100), ("neighbour", 100)):
        for w in available:
            if w in seen or len(w) < 5:
                continue
            options = [s for s in mutations(w, kind) if s not in known and s != w]
            if not options:
                continue
            seen.add(w)
            typed = rng.choice(options)
            if typed in AMBIGUOUS:
                typed = w[0] + w[1]*2 + w[2:]
            cases.append(dict(kind=kind if typed in options else "repeat", prefix=words[w][1], typed=typed,
                              expected=w, group="typo"))
            n -= 1
            if not n:
                break
        assert n == 0, kind
    for phrase in ("good morning|thank you|as well|right now|of course|how much|how many|"
                   "for example|every time|in fact|by mistake|next week|last night|see you|"
                   "i am|we are|do not|a bit|no one|each other|on time|so much|at least|"
                   "good luck|let me").split("|"):
        cases.append(dict(kind="space", prefix="", typed=phrase.replace(" ", ""),
                          expected=phrase, group="typo"))
    rng.shuffle(cases)
    return cases


def smoke():
    cases = [dict(typed=k, expected=v, undo=True, kind="tap") for k,v in SMOKE.items()]
    cases.extend(dict(typed=w, expected=w, kind="control") for w in ("their","there","weird"))
    cases.extend(dict(typed="teh", mode=m, expected="teh", kind="protected")
                 for m in ("password", "url", "email", "literal"))
    cases += [dict(typed="freind", expected="friend", end=".", kind="punctuation"),
              dict(typed="^teh", expected="The", undo=True, kind="capital")]
    cases.extend(dict(typed="to", duration=d, expected="to", kind="glide")
                 for d in (155,315))
    return cases


def glide(locale):
    pool = sorted(bank(locale), key=seed)
    chosen = ["to", "in", "at", "on", "do", "it", "go", "so", "no", "of",
              "letter", "coffee", "hello", "book", "apple", "sister", "address",
              "shopping", "football", "banana"]
    chosen += [w for w in pool if w not in chosen][:200-len(chosen)]
    return [dict(typed=w, expected=w, duration=d, kind="glide", variation=v)
            for i,w in enumerate(chosen) for d in (155,315,550)
            for v in (("clean","noise","offset","pause")[i%4],)]


def everyday():
    """Challenges outside the unambiguous correction score. Accept intentional wording."""
    rows = [dict(kind="abstain", typed=w, expected=w, prefix="I chose ")
            for w in "there their your were its here effect practice practise licence license colour color " \
                     "favourite favorite neighbour neighbor grey gray mate yeah cheers gonna wanna lol ok nah yep".split()]
    rows += [dict(kind="name", typed="^" + w.lower(), prefix="Message ", expected=w)
             for w in ("Ben", "Sian", "Asha", "Niall", "Zara", "Freya", "Arlo", "Kian")]
    rows += [dict(kind="literal", typed="teh", prefix=p, expected="teh")
             for p in ("me@", "https://", "https://test.invalid/", "user_", "key=", "@", "#", "v2", "ftp://")]
    rows += [dict(kind="contraction", typed=w, expected=correct)
             for w,correct in [("dont","don't"), ("cant","can't"), ("isnt","isn't"), ("wont","won't"),
                                ("couldnt","couldn't"), ("youre","you're"), ("theyre","they're")]]
    rows += [dict(kind="ambiguity", typed=w, expected=w, offer=offer)
             for w,offer in (("there","their"), ("their","there"), ("your","you're"),
                             ("its","it's"), ("to","too"), ("here","hear"))]
    rows += [dict(kind="next", prefix=prefix, typed=w, expected=w, offer=next_word)
             for prefix,w,next_word in (("", "good","morning"), ("Thank ", "you", "for"), ("See ", "you", "soon"),
                                       ("", "thank","you"), ("", "how","are"), ("I ", "am","going"),
                                       ("Let ", "me","know"), ("On ", "my","way"),
                                       ("", "looking","forward"), ("I will ", "be", "there"))]
    rows += [dict(kind="completion", typed=w[:n], expected=w[:n], offer=w, end="", learn=True)
             for w,n in (("helicopter",7),("chocolate",4),("because",5),("definition",6),("elephant",5),
                         ("keyboard",5),("computer",6),("morning",5),("wonderful",6),("phone",3))]
    rows += [dict(kind="undo", typed=w, expected=correct, end=".", undo=True)
             for w, correct in SMOKE.items()]
    return rows


def cases(name, locale):
    tests = {"smoke": smoke, "everyday": everyday, "suite": lambda: suite(locale), "glide": lambda: glide(locale)}[name]()
    return [dict(id=f"{name}-{locale}-{i:04}", **t) for i,t in enumerate(tests)]
