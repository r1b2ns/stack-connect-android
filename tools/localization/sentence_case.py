"""English titles, buttons and menu items in sentence case, the rule of Material. iOS writes them in Title Case.

A text counts as a title when all its words but the small ones (of, the, to…) start with a capital and it does not
end like a sentence. Other texts only change where they quote a title ("Tap Add Account" follows the button).
sentence_case.json holds the exceptions: `proper_names` keep their capitals, `texts` are written as given, and
`not_quoted` are titles that other texts use as the name of something in another product. `capitals_left` finds the
capitals that no rule explains; `capitals` are the phrases that may keep them.
"""
import json
import pathlib
import re

SMALL = set(
    "a an the and or but nor of in on at to for from by with as per via vs is are your it into over out up off "
    "this that be".split()
)
WORD = re.compile(r"(?<![$%\w])[A-Za-z][A-Za-z'’]*(?:-[A-Za-z'’]+)*")
SPECIFIER = re.compile(r"%\d+\$[sd]")
# The word after one of these starts a new label: "Parameters: 3 · Conditions: 2".
NEW_LABEL = re.compile(r"(?:^|[:·–—\n?.]\s*)[\"“\[]?$")
EXTENSION = re.compile(r"(?<!\w)\.\w+")
SENTENCE_END = re.compile(r"[.!]$")
# A path in the menus of another product.
PATH = re.compile(r"[›→]|\w > \w")


def any_of(phrases):
    """Whole phrases, the longest first."""
    return re.compile(r"(?<!\w)(?:" + "|".join(re.escape(p) for p in sorted(phrases, key=len, reverse=True)) + r")(?!\w)")


class SentenceCase:
    def __init__(self, proper_names, texts, not_quoted=(), capitals=()):
        self.texts = texts
        self.not_quoted = set(not_quoted)
        self.names = any_of(proper_names)
        self.may_keep = any_of([*proper_names, *capitals])
        self.kept_in_quotes = any_of([*proper_names, *not_quoted])

    @classmethod
    def load(cls):
        data = json.loads((pathlib.Path(__file__).resolve().parent / "sentence_case.json").read_text())
        return cls(data["proper_names"], data["texts"], data["not_quoted"], data["capitals"])

    @staticmethod
    def is_title(text):
        words = WORD.findall(EXTENSION.sub(" ", SPECIFIER.sub(" ", text)))
        large = [word for word in words if word.lower() not in SMALL]
        # "Save" is only a word with a capital; "7 Days", "%1$s Days" and "To-Do" are titles.
        several = len(words) > 1 or re.search(r"\d", text) or any("-" in word for word in words)
        # iOS and cURL have their capital inside.
        capital = all(word[0].isupper() or word[1:].lower() != word[1:] for word in large)
        return bool(several and large and capital) and not SENTENCE_END.search(text) and not PATH.search(text)

    def capitals_left(self, text):
        """The words of a label with a capital that is neither the start of it nor part of a name we know."""
        if SENTENCE_END.search(text) or PATH.search(text):
            return []
        kept = [match.span() for match in self.may_keep.finditer(text)]
        left = []
        for match in WORD.finditer(text):
            if any(start <= match.start() < end for start, end in kept):
                continue
            first = NEW_LABEL.search(text[:match.start()]) is not None
            parts = match[0].split("-")[1 if first else 0:]
            if any(part[:1].isupper() and part != "I" and part[1:].lower() == part[1:] for part in parts):
                left.append(match[0])
        return left

    def title(self, text):
        if text in self.texts:
            return self.texts[text]
        if not self.is_title(text):
            return text
        kept = [match.span() for match in self.names.finditer(text)]

        def lowered(match):
            word = match[0]
            if any(start <= match.start() < end for start, end in kept):
                return word
            first = NEW_LABEL.search(text[:match.start()]) is not None
            parts = word.split("-")
            for index, part in enumerate(parts):
                # An acronym or a name with a capital inside keeps its letters.
                if (first and index == 0) or part == "I" or any(letter.isupper() for letter in part[1:]):
                    continue
                parts[index] = part.lower()
            return "-".join(parts)

        return WORD.sub(lowered, text)

    def apply(self, table):
        """The table {name: text or {quantity: text}} with its titles, and the titles quoted by other texts."""
        def texts():
            for value in table.values():
                yield from [value] if isinstance(value, str) else value.values()

        changed = {text: self.title(text) for text in texts()}
        quoted = {text: new for text, new in changed.items()
                  if new != text and text not in self.not_quoted and not SPECIFIER.search(text) and len(re.findall(r"\b[A-Z]", text)) > 1}
        pattern = any_of(quoted) if quoted else None

        def convert(text):
            if changed[text] != text or text in self.texts or pattern is None or PATH.search(text) or self.is_title(text):
                return changed[text]
            kept = [match.span() for match in self.kept_in_quotes.finditer(text)]
            return pattern.sub(
                lambda m: m[0] if any(s < m.end() and m.start() < e and (s < m.start() or e > m.end()) for s, e in kept)
                else quoted[m[0]], text)

        return {name: convert(value) if isinstance(value, str) else {q: convert(t) for q, t in value.items()}
                for name, value in table.items()}
