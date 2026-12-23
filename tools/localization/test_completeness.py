"""python3 -m unittest discover -s tools/localization"""
import json
import pathlib
import tempfile
import unittest
from collections import defaultdict
from unittest import mock

import convert
from completeness import problems_of

ENGLISH = {
    "greeting": "Hello %1$s",
    "order": "Delete %2$d events before %1$s",
    "brand": "GitHub",
    "accounts": {"one": "%1$d account", "other": "%1$d accounts"},
}
GERMAN = {
    "greeting": "Hallo %1$s",
    "order": "Vor %1$s: %2$d Ereignisse löschen",
    "brand": "GitHub",
    "accounts": {"one": "Ein Konto", "other": "%1$d Konten"},
}


class CompletenessTest(unittest.TestCase):
    def problems(self, language="de", **changes):
        table = {name: text for name, text in {**GERMAN, **changes}.items() if text is not None}
        return problems_of(language, ENGLISH, table, {"all": {"github"}})

    def assert_only(self, expected, problems):
        self.assertEqual(1, len(problems), problems)
        self.assertIn(expected, problems[0])

    def test_a_complete_language_has_no_problems(self):
        self.assertEqual([], self.problems())

    def test_a_missing_or_an_extra_text(self):
        self.assert_only("greeting: missing", self.problems(greeting=None))
        self.assert_only("extra: not in English", self.problems(extra="Neu"))

    def test_an_empty_text(self):
        self.assert_only("greeting: empty", self.problems(greeting=" "))

    def test_other_placeholders(self):
        self.assert_only("placeholders", self.problems(greeting="Hallo"))
        self.assert_only("placeholders", self.problems(order="Vor %1$d: %2$s Ereignisse löschen"))

    def test_a_text_that_is_still_in_english(self):
        self.assert_only("still in English", self.problems(greeting="Hello %1$s"))

    def test_the_plural_forms_of_the_language(self):
        self.assert_only("no plural form for one", self.problems(accounts={"other": "%1$d Konten"}))
        self.assertEqual([], self.problems("ja", accounts={"other": "%1$d 件"}))
        self.assert_only("no plural form for few, many",
                         self.problems("ru", accounts={"one": "%1$d аккаунт", "other": "%1$d аккаунта"}))

    def test_the_russian_one_keeps_the_number(self):
        forms = {"few": "%1$d аккаунта", "many": "%1$d аккаунтов", "other": "%1$d аккаунта"}
        self.assertEqual([], self.problems("ru", accounts={"one": "%1$d аккаунт", **forms}))
        self.assert_only("accounts[one]: placeholders", self.problems("ru", accounts={"one": "Один аккаунт", **forms}))

    def test_every_language_of_the_app_is_complete(self):
        self.assertEqual([], convert.verify())


class TranslationsTest(unittest.TestCase):
    def test_a_translation_replaces_the_ios_text_and_leaves_the_report(self):
        tables = {"en": {"minute": "Minute", "hour": "Hour"}, "ja": {"hour": "hour"}}
        report = defaultdict(list, {
            "Missing: ja": ["minute", "other"],
            "Wrong arguments": [("ja", "hour", "Hour"), ("ko", "hour", "Hour")],
        })
        problems = convert.Problems()
        with tempfile.TemporaryDirectory() as folder, mock.patch.object(convert, "TRANSLATIONS", pathlib.Path(folder)):
            (convert.TRANSLATIONS / "ja.json").write_text(json.dumps({"minute": "分", "hour": "時", "gone": "無"}))
            convert.add_translations(tables, report, problems)
        self.assertEqual({"hour": "時", "minute": "分", "gone": "無"}, tables["ja"])
        self.assertEqual(["other"], report["Missing: ja"])
        self.assertEqual([("ko", "hour", "Hour")], report["Wrong arguments"])
        self.assertEqual(["ja.json: no text has the name 'gone'"], list(problems))


if __name__ == "__main__":
    unittest.main()
