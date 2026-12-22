import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import warnings
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[1]


class ArtifactComparisonTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.directory = Path(self.temp.name)

    def archive(self, name, entries):
        path = self.directory / name
        with ZipFile(path, "w") as archive:
            for entry, payload in entries:
                with warnings.catch_warnings():
                    warnings.simplefilter("ignore", UserWarning)
                    archive.writestr(entry, payload)
        return path

    def run_tool(self, name, *args):
        return subprocess.run(
            [sys.executable, str(ROOT / name), *map(os.fspath, args)],
            capture_output=True, text=True, check=False,
        )

    def apk(self, name, entries):
        return self.archive(name, [("AndroidManifest.xml", b"APK manifest"), *entries])

    def bundle(self, name, entries):
        return self.archive(name, [("base/manifest/AndroidManifest.xml", b"AAB manifest"), *entries])

    def test_equal_archives_ignore_only_existing_signing_records(self):
        a = self.apk("a.apk", [("classes.dex", b"code"), ("META-INF/CERT.RSA", b"one")])
        b = self.apk("b.apk", [("META-INF/CERT.RSA", b"two"), ("classes.dex", b"code")])
        result = self.run_tool("apkdiff.py", a, b)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("APKs are the same", result.stdout)

    def test_different_payload_returns_nonzero(self):
        a = self.apk("a.apk", [("classes.dex", b"aaaa")])
        b = self.apk("b.apk", [("classes.dex", b"bbbb")])
        result = self.run_tool("apkdiff.py", a, b)
        self.assertEqual(result.returncode, 1)
        self.assertIn("classes.dex does not match", result.stdout)

    def test_missing_and_extra_file_return_nonzero(self):
        a = self.apk("a.apk", [("classes.dex", b"code")])
        b = self.apk("b.apk", [])
        self.assertEqual(self.run_tool("apkdiff.py", a, b).returncode, 1)
        self.assertEqual(self.run_tool("apkdiff.py", b, a).returncode, 1)

    def test_missing_or_corrupt_same_path_is_not_success(self):
        missing = self.directory / "missing.apk"
        corrupt = self.directory / "bad.apk"
        corrupt.write_bytes(b"not a zip")
        for path in (missing, corrupt):
            result = self.run_tool("apkdiff.py", path, path)
            self.assertEqual(result.returncode, 2)
            self.assertIn("Unable to compare", result.stderr)

    def test_duplicate_names_are_rejected(self):
        duplicate = self.apk("dupe.apk", [("classes.dex", b"a"), ("classes.dex", b"b")])
        self.assertEqual(self.run_tool("apkdiff.py", duplicate, duplicate).returncode, 2)

    def test_bundle_mapping_preserves_inner_base_paths(self):
        bundle = self.bundle("app.aab", [
            ("base/dex/classes.dex", b"code"),
            ("base/root/base/config", b"config"),
            ("base/lib/arm64-v8a/libfoo.so", b"lib"),
        ])
        apk = self.apk("app.apk", [
            ("classes.dex", b"code"),
            ("base/config", b"config"),
            ("lib/arm64-v8a/libfoo.so", b"lib"),
            ("res/drawable/foo.png", b"transformed"),
        ])
        result = self.run_tool("apkfrombundle.py", bundle, apk)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("Compared APK file payloads", result.stdout)

    def test_bundle_missing_and_different_payloads_fail(self):
        apk = self.apk("app.apk", [("classes.dex", b"code")])
        for entries in ([], [("base/dex/classes.dex", b"oops")]):
            bundle = self.bundle("app.aab", entries)
            self.assertEqual(self.run_tool("apkfrombundle.py", bundle, apk).returncode, 1)

    def test_bundle_rejects_apk_used_as_its_own_bundle(self):
        apk = self.apk("app.apk", [("classes.dex", b"code")])
        self.assertEqual(self.run_tool("apkfrombundle.py", apk, apk).returncode, 2)

    def test_bundle_rejects_conflicting_mapped_names(self):
        bundle = self.bundle("app.aab", [
            ("base/dex/classes.dex", b"code"), ("base/root/classes.dex", b"code"),
        ])
        apk = self.apk("app.apk", [("classes.dex", b"code")])
        result = self.run_tool("apkfrombundle.py", bundle, apk)
        self.assertEqual(result.returncode, 2)
        self.assertIn("Multiple AAB entries", result.stderr)

    def test_manifest_prefix_is_not_an_exclusion(self):
        bundle = self.bundle("app.aab", [])
        apk = self.apk("app.apk", [("AndroidManifest.xml.backup", b"extra")])
        self.assertEqual(self.run_tool("apkfrombundle.py", bundle, apk).returncode, 1)

    def test_apk_without_manifest_is_not_valid_input(self):
        archive = self.archive("plain.zip", [("classes.dex", b"code")])
        self.assertEqual(self.run_tool("apkdiff.py", archive, archive).returncode, 2)

    def test_bundle_without_comparable_payloads_is_not_success(self):
        apk = self.apk("resources.apk", [("res/drawable/foo.png", b"compiled")])
        bundle = self.bundle("app.aab", [])
        result = self.run_tool("apkfrombundle.py", bundle, apk)
        self.assertEqual(result.returncode, 2)
        self.assertIn("no comparable file payloads", result.stderr)

    def test_invalid_cli_usage_returns_error(self):
        for script in ("apkdiff.py", "apkfrombundle.py"):
            self.assertEqual(self.run_tool(script).returncode, 2)


if __name__ == "__main__":
    unittest.main()
