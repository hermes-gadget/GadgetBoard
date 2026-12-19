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
# The Android release comparison also excludes families used while developing
# the multi-error decoder. Keep the glide pool independent of spelling work.
SPELLING_PRACTICE = """
accident across action actual advice amaz angry anger answer anonym anx anyone
autumn avail awesome beauti belief better bicycle boot brought busy camera
careful chaos chocolate colou color concentrat confiden consider construct control
could decis differ difficult disappoint divid doubt dyslex early earn earth enough
evening everyone example excit family favour favor februar feel front frustrat
haven hear honest hospital hurt husband illnes importan insur knife know librar
light listen losin lucy manag many medicin meet messag mother negativ neighbo
night nothing notice ocean office outside particular patient perfect phone phot
phys pictur plann pleas possib prepar presen pretty psycholog queu receipt
respons rough sandwich saturda school scien search should soccer someth sometim
stomach stuff sugar suppos sure suspici techni these thought through togeth tough
tuesda twelfth unnecess water wednesda welcome went what witch would wrong
yesterday yours
""".split()
EXCLUDED = tuple(DEVELOPMENT + SPELLING_PRACTICE)
# A mechanical deletion can result in a real word. Never label one a mandatory fix.
AMBIGUOUS = set(("archie booing bots brach breed brig center drove hose meal modeling "
                 "nit oder pace patty pint pres roes seep tale tryst tuck").split())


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
    pool = bank(locale)
    words = {term: value for term, value in pool.items() if not term.startswith(EXCLUDED)}
    rng = random.Random(502)
    available = list(words)
    rng.shuffle(available)
    # Keep regional forms in the control set, independent of the keyboard dictionary.
    controls = sorted(available, key=lambda w: not words[w][2])[:1000]
    cases = []
    for w in controls:
        cases.append(dict(kind="regional" if words[w][2] else "control", prefix=words[w][0],
                          typed=w, expected=w, group="control"))
    seen = set()
    known = set(pool) | set(EXCLUDED)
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
                   "for now|every time|in fact|by mistake|next week|last time|see you|"
                   "a few|we are|do not|a bit|no one|each other|on time|so much|at least|"
                   "good luck|let me").split("|"):
        cases.append(dict(kind="space", prefix="", typed=phrase.replace(" ", ""),
                          expected=phrase, group="typo"))
    # Test the same separator for a given case on every keyboard. Preserve
    # the error mix and the shuffled order when selecting the separators.
    rng.shuffle(cases)
    for group in ("typo", "control"):
        subset = [row for row in cases if row["group"] == group]
        for row in subset[::5]:
            row["end"] = "."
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


def regional():
    """Regression cases only. Preserve a deliberate choice of either spelling."""
    pairs = (
        ("We ordered ", "yoghurt", "yogurt"), ("I bought two ", "yoghurts", "yogurts"),
        ("We saw an ", "aeroplane", "airplane"), ("It is made of ", "aluminium", "aluminum"),
        ("I need a new ", "tyre", "tire"), ("He wrote a ", "cheque", "check"),
        ("We left the ", "kerb", "curb"), ("She chose the ", "jewellery", "jewelry"),
        ("They are ", "sceptical", "skeptical"), ("We made an ", "omelette", "omelet"),
        ("The doctor used an ", "anaesthetic", "anesthetic"), ("One more ", "instalment", "installment"),
        ("I packed my ", "pyjamas", "pajamas"), ("The kitchen is ", "cosy", "cozy"),
        ("She noticed the ", "mould", "mold"), ("They delivered the ", "plough", "plow"),
        ("The chess ", "manoeuvre", "maneuver"), ("Healthy ", "ageing", "aging"),
        ("We intend to ", "fulfil", "fulfill"), ("She noticed a ", "draught", "draft"),
    )
    return [dict(kind="regional", prefix=prefix, typed=w, expected=w, end="." if i % 2 else " ")
            for i, (prefix, uk, us) in enumerate(pairs) for w in (uk, us)]


def glide(locale):
    pool = sorted(bank(locale), key=seed)
    chosen = ["to", "in", "at", "on", "do", "it", "go", "so", "no", "of",
              "letter", "coffee", "hello", "book", "apple", "sister", "address",
              "shopping", "football", "banana"]
    chosen += [w for w in pool if w not in chosen][:200-len(chosen)]
    return [dict(typed=w, expected=w, duration=d, kind="glide", variation=v)
            for i,w in enumerate(chosen) for d in (155,315,550)
            for v in (("clean","noise","offset","pause")[i%4],)]


def everyday(locale):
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
    rows += [dict(kind="local-spelling", typed=typo, expected=uk if locale == "en-GB" else us, prefix="The ")
             for typo,uk,us in (("colur","colour","color"), ("favrite","favourite","favorite"),
                                ("centar","centre","center"), ("neigbor","neighbour","neighbor"))]
    # Regressions from development do not count towards the unseen score.
    rows += [dict(kind="practice", typed=w, expected=right, prefix="Type ")
             for w, right in (
                 ("booots", "boots"), ("feelling", "feeling"), ("shud", "should"),
                 ("wud", "would"), ("thort", "thought"), ("dout", "doubt"),
                 ("becos", "because"), ("enuff", "enough"), ("rong", "wrong"),
                 ("whould", "would"), ("noing", "knowing"), ("sciense", "science"),
                 ("fone", "phone"), ("fotograf", "photograph"), ("fizics", "physics"),
                 ("pashent", "patient"), ("medecine", "medicine"), ("axident", "accident"),
                 ("acshually", "actually"), ("defintely", "definitely"), ("probly", "probably"),
                 ("watre", "water"), ("mothre", "mother"), ("conshus", "conscious"),
                 ("unecessary", "unnecessary"), ("necisery", "necessary"),
                 ("beutifull", "beautiful"), ("accomodate", "accommodate"),
                 ("libary", "library"), ("beter", "better"), ("diferent", "different"),
                 ("tommorrow", "tomorrow"), ("mesage", "message"), ("serch", "search"),
                 ("choclate", "chocolate"), ("peple", "people"), ("nite", "night"),
                 ("relly", "really"), ("pichure", "picture"), ("sumtimes", "sometimes"))]
    # Whole-message checks type every word, including intermediate separators.
    # Keep these separate from single-word ranking and the human phone trial.
    for raw,expected in (
        ("the meeting is at ten", "The meeting is at ten"),
        ("please leave it over there", "Please leave it over there"),
        ("see you on the way home", "See you on the way home"),
        ("their house is near the park", "Their house is near the park"),
        ("we have two more to go", "We have two more to go"),
        ("can you hear me now", "Can you hear me now"),
        ("no need to wait for us", "No need to wait for us"),
        ("it looks good to me", "It looks good to me"),
        ("see you in the morning", "See you in the morning"),
        ("let me know when you get in", "Let me know when you get in"),
        ("meet me at teh station", "Meet me at the station"),
        ("my freind is on the train", "My friend is on the train"),
        ("we can do that tommorow", "We can do that tomorrow"),
        ("let me know if you recieve it", "Let me know if you receive it"),
        ("we definately have time", "We definitely have time"),
        ("please send the adress", "Please send the address"),
        ("it is a seperate order", "It is a separate order"),
        ("he is realy nice", "He is really nice"),
        ("one more peice of cake", "One more piece of cake"),
        ("thier dog is at the door", "Their dog is at the door")):
        rows.append(dict(kind="sentence" if raw != expected.lower() else "sentence-control",
                         typed="^" + raw, expected=expected, strip=False, end="."))
    return rows


def messages():
    """Type the entire CC0 sentence, including Shift, every space and a final full stop."""
    rows = []
    for line in Path(__file__).with_name("messages.tsv").read_text().splitlines():
        source, kind, index, mistake, expected = line.split("\t")
        words = expected.lower().split()
        start = int(index)
        words[start:start + (2 if kind == "space" else 1)] = [mistake]
        rows.append(dict(kind="sentence-" + kind, typed="^" + " ".join(words), expected=expected,
                         end=".", strip=False, source_id=source, target_index=start))
    return rows


def cases(name, locale):
    tests = {"smoke": smoke, "everyday": lambda: everyday(locale), "suite": lambda: suite(locale),
             "glide": lambda: glide(locale), "messages": messages, "regional": regional}[name]()
    return [dict(id=f"{name}-{locale}-{i:04}", **t) for i,t in enumerate(tests)]
