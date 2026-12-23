"""python3 -m unittest discover -s tools/localization"""
import unittest

from sentence_case import SentenceCase


class SentenceCaseTest(unittest.TestCase):
    def setUp(self):
        self.case = SentenceCase.load()

    def check(self, pairs):
        for text, expected in pairs.items():
            with self.subTest(text):
                self.assertEqual(expected, self.case.title(text))

    def test_titles(self):
        self.check({
            "Add Account": "Add account",
            "Copy the Issuer ID and Key ID": "Copy the issuer ID and key ID",
            "Two-Factor Code": "Two-factor code",
            "Try Again": "Try again",
            "%1$s Submission": "%1$s submission",
            "Pull Request %1$s Merged": "Pull request %1$s merged",
        })

    def test_labels_with_digits_hyphens_and_file_types(self):
        self.check({
            "7 Days": "7 days",
            "1 App": "1 app",
            "To-Do": "To-do",
            "Fast-Forward": "Fast-forward",
            "Share Logs (.zip)": "Share logs (.zip)",
            "Always Masked, cURL Included": "Always masked, cURL included",
            "iOS Submission": "iOS submission",
            "iOS Ad Hoc": "iOS Ad Hoc",
            "Users and Access": "Users and access",
            "Wi-Fi": "Wi-Fi",
        })

    def test_capitals_that_no_rule_explains_are_found(self):
        for text, expected in {
            "Delete the Widget": ["Widget"],
            "Last 7 Days": ["Days"],
            "Pre-Orders": ["Pre-Orders"],
            "Edit Now": [],
            "Open App Store Connect": [],
            "Phased release — Active": [],
            "Tap Save.": [],
        }.items():
            with self.subTest(text):
                self.assertEqual(expected, self.case.capitals_left(text))

    def test_proper_names(self):
        self.check({
            "Open App Store Connect": "Open App Store Connect",
            "App Review Information": "App Review information",
            "Edit Remote Config": "Edit Remote Config",
            "Source Code on GitHub": "Source code on GitHub",
            "Open in TestFlight": "Open in TestFlight",
            "Back to Now": "Back to Now",
        })

    def test_a_new_label_starts_with_a_capital(self):
        self.check({
            "Conditions: %1$d · Failed Jobs: %2$d": "Conditions: %1$d · Failed jobs: %2$d",
            "Action Required: Privacy Policy": "Action required: Privacy policy",
        })

    def test_sentences_and_paths_stay(self):
        for text in ("Click Save.", "Your keys stay on this phone", "Users and Access › Team Keys", "Save"):
            self.assertEqual(text, self.case.title(text))

    def test_a_name_of_another_product_stays_in_the_texts_that_quote_it(self):
        table = self.case.apply({"title": "Users and Access", "help": "In the top navigation, go to Users and Access."})

        self.assertEqual("Users and access", table["title"])
        self.assertEqual("In the top navigation, go to Users and Access.", table["help"])

    def test_texts_that_quote_a_title_follow_it(self):
        table = self.case.apply({
            "button": "Grant Access",
            "help": "Tap Grant Access to allow them.",
            "count": {"one": "%1$d Failed Job", "other": "%1$d Failed Jobs"},
            "items": "Work Items",
            "scope": "The token needs the Work Items scope.",
        })

        self.assertEqual("Tap Grant access to allow them.", table["help"])
        self.assertEqual({"one": "%1$d failed job", "other": "%1$d failed jobs"}, table["count"])
        self.assertEqual("Work items", table["items"])
        self.assertEqual("The token needs the Work Items scope.", table["scope"])


if __name__ == "__main__":
    unittest.main()
