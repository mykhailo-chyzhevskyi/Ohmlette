import unittest
from pdf_text import page_text
class PdfTextTests(unittest.TestCase):
    def test_adds_layout_rows_without_losing_original(self):
        class Page:
            def extract_text(self, **kwargs):
                return 'C  0.1  uF' if kwargs else 'C\n0.1\nuF'
        text=page_text(Page())
        self.assertIn('C\n0.1\nuF',text)
        self.assertIn('C 0.1 uF',text)
    def test_legacy_extractor_retains_plain(self):
        class Page:
            def extract_text(self):return 'original source'
        self.assertEqual('original source',page_text(Page()))
