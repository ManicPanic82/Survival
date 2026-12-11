#!/usr/bin/env python3
"""Unit tests for the corpus chunker: python -m unittest scripts/test_prepare_corpus.py"""

import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

from prepare_corpus import chunk_text, title_of  # noqa: E402


class ChunkTextTest(unittest.TestCase):
    def test_empty_input(self):
        self.assertEqual([], chunk_text(""))

    def test_short_paragraphs_merge(self):
        chunks = chunk_text("a" * 100 + "\n\n" + "b" * 100, max_body=450)
        self.assertEqual(1, len(chunks))

    def test_flushes_when_over_limit(self):
        chunks = chunk_text("a" * 300 + "\n\n" + "b" * 300, max_body=450)
        self.assertEqual(2, len(chunks))
        self.assertTrue(all(len(c) <= 450 for c in chunks))
        # second chunk carries an overlap tail from the first
        self.assertTrue(chunks[1].startswith("a"))

    def test_oversized_paragraph_is_split(self):
        text = "x" * 1000
        chunks = chunk_text(text, max_body=450)
        self.assertGreater(len(chunks), 1)
        self.assertTrue(all(len(c) <= 450 for c in chunks))
        self.assertEqual(text[:450], chunks[0])

    def test_heading_starts_new_chunk(self):
        chunks = chunk_text("# Water\n\nboil it\n\n# Fire\n\nspark it", max_body=450)
        self.assertEqual(2, len(chunks))
        self.assertTrue(chunks[0].startswith("# Water"))
        self.assertTrue(chunks[1].startswith("# Fire"))

    def test_no_chunk_exceeds_limit_with_overlap(self):
        text = "\n\n".join("word " * 60 for _ in range(10))
        chunks = chunk_text(text, max_body=450, overlap=50)
        self.assertTrue(all(len(c) <= 450 for c in chunks))

    def test_title_of_uses_first_line_and_truncates(self):
        self.assertEqual("Water", title_of("Water\n\nboil"))
        long = "x" * 100
        self.assertEqual(80, len(title_of(long)) - 1)  # 80 chars + ellipsis
        self.assertTrue(title_of(long).endswith("…"))


if __name__ == "__main__":
    unittest.main()
