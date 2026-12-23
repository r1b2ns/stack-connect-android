"""What a language needs to be complete: every text, the placeholders of English, its plural forms, no English left."""
import json
import pathlib
import re

TOOL = pathlib.Path(__file__).resolve().parent
# The plural forms that each language needs. The others of CLDR (`many` of the Romance languages, for millions) are
# optional: without them the app uses `other`.
ONE_OTHER = ("one", "other")
PLURALS = {
    "ru": ("one", "few", "many", "other"),
    "ja": ("other",),
    "ko": ("other",),
    "zh-Hant": ("other",),
}
# Languages whose `one` is also used for 21, 31…: it must keep the number.
ONE_IS_NOT_ONLY_1 = ("ru",)
PLACEHOLDER = re.compile(r"%\d+\$[sd]|\{\w+\}")


def placeholders(text):
    return sorted(set(PLACEHOLDER.findall(text)))


def allowed_english():
    """{language: texts that are the same as in English}, from same_as_english.json."""
    lists = json.loads((TOOL / "same_as_english.json").read_text())
    return {language: {text.casefold() for text in texts} for language, texts in lists.items()}


def is_english(text, english, language, allowed):
    if text.casefold() != english.casefold():
        return False
    # Symbols, units after a number, placeholders alone: nothing to translate.
    if not re.search(r"[^\W\d_]{2}", PLACEHOLDER.sub("", text)):
        return False
    return not any(english.casefold() in allowed.get(key, ()) for key in ("all", language))


def problems_of(language, english, table, allowed):
    """`english` and `table` are {name: text or {quantity: text}}. Returns the problems as texts."""
    found = [f"{name}: missing" for name in sorted(set(english) - set(table))]
    found += [f"{name}: not in English" for name in sorted(set(table) - set(english))]
    for name in sorted(set(table) & set(english)):
        value, source = table[name], english[name]
        if isinstance(value, dict) != isinstance(source, dict):
            found.append(f"{name}: a plural in one language and not in the other")
            continue
        forms = value if isinstance(value, dict) else {"other": value}
        source = source if isinstance(source, dict) else {"other": source}
        if isinstance(value, dict):
            lacking = [quantity for quantity in PLURALS.get(language, ONE_OTHER) if quantity not in forms]
            if lacking:
                found.append(f"{name}: no plural form for {', '.join(lacking)}")
        expected = placeholders(source.get("other", ""))
        for quantity, text in forms.items():
            place = f"{name}[{quantity}]" if isinstance(value, dict) else name
            if not text.strip():
                found.append(f"{place}: empty")
                continue
            actual = placeholders(text)
            # "One account" may leave the number out.
            may_drop = quantity in ("zero", "one", "two") and language not in ONE_IS_NOT_ONLY_1
            if actual != expected and not (may_drop and set(actual) <= set(expected)):
                found.append(f"{place}: placeholders {actual}, English has {expected}")
        if language != "en" and is_english(forms.get("other", ""), source.get("other", ""), language, allowed):
            found.append(f"{name}: still in English: {forms['other']!r} (or add it to same_as_english.json)")
    return found
