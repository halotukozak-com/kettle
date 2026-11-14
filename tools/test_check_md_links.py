import os
import tempfile
import unittest

import check_md_links as c


def tree(files):
    d = tempfile.mkdtemp()
    for name, text in files.items():
        p = os.path.join(d, name)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w") as f:
            f.write(text)
    return d


class CheckLinks(unittest.TestCase):
    def test_missing_relative_target_reported_with_line(self):
        d = tree({"a.md": "x\n[t](gone.md)\n"})
        r = c.check_links([d])
        self.assertEqual([(os.path.join(d, "a.md"), 2, "gone.md")], r[0])

    def test_existing_target_and_anchor_ok(self):
        d = tree({"a.md": "[t](b.md#x) [u](sub/c.md?q=1)\n", "b.md": "", "sub/c.md": ""})
        self.assertEqual([], c.check_links([d])[0])

    def test_resolved_from_linking_file_directory(self):
        d = tree({"sub/a.md": "[t](../b.md) [u](b.md)\n", "b.md": ""})
        broken = c.check_links([d])[0]
        self.assertEqual(["b.md"], [t for _, _, t in broken])
        self.assertEqual(os.path.join(d, "sub", "a.md"), broken[0][0])

    def test_ignored_targets(self):
        d = tree({"a.md": "[a](http://x/y) [b](https://x) [c](mailto:a@b) [d](#frag)\n"})
        self.assertEqual([], c.check_links([d])[0])

    def test_fenced_and_inline_code_ignored(self):
        d = tree({"a.md": "```\n[t](gone.md)\n```\n`[u](gone2.md)` text\n"})
        self.assertEqual([], c.check_links([d])[0])

    def test_counts(self):
        d = tree({"a.md": "[t](b.md)\n", "b.md": "no links\n"})
        broken, files, links = c.check_links([d])
        self.assertEqual((0, 2, 1), (len(broken), files, links))

    def test_file_argument(self):
        d = tree({"a.md": "[t](gone.md)\n"})
        self.assertEqual(1, len(c.check_links([os.path.join(d, "a.md")])[0]))

    def test_cli_exit_codes(self):
        bad = tree({"a.md": "[t](gone.md)\n"})
        good = tree({"a.md": "[t](a.md)\n"})
        self.assertEqual(1, c.main([bad]))
        self.assertEqual(0, c.main([good]))


if __name__ == "__main__":
    unittest.main()
