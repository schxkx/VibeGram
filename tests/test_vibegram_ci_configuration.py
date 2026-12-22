import copy
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


SCRIPT = Path(__file__).resolve().parents[1] / "Tools/configure-vibegram-ci.py"
PACKAGE = "com.vibegram.messenger"
# These are synthetic fixtures, not working credentials.
JAVA = '''public class BuildVars {
public static int APP_ID = 0;
public static String APP_HASH = "";
public static boolean SUPPORTS_PASSKEYS = true;
public static boolean SUPPORTS_FPNV = true;
public static boolean CHECK_UPDATES = true;
public static boolean IS_BILLING_UNAVAILABLE = false;
}
'''
FAKE_HASH = "0" * 32
FAKE_KEY = "test-fixture-not-a-real-key"


def fixture_config():
    return {
        "project_info": {"project_id": "test-project", "project_number": "123"},
        "client": [{
            "client_info": {
                "mobilesdk_app_id": "test-app-id",
                "android_client_info": {"package_name": PACKAGE},
            },
            "api_key": [{"current_key": FAKE_KEY}],
        }],
    }


class VibeGramConfigurationTests(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        self.java = self.root / "TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java"
        self.java.parent.mkdir(parents=True)
        self.java.write_text(JAVA, encoding="utf-8")
        self.firebase = self.root / "TMessagesProj_App/google-services.json"
        self.firebase.parent.mkdir()
        self.firebase.write_text("original firebase", encoding="utf-8")

    def run_configuration(self, config=None, **changes):
        env = {
            **os.environ,
            "API_ID": "123",
            "API_HASH": FAKE_HASH,
            "FIREBASE_CONFIG": json.dumps(fixture_config() if config is None else config),
            **changes,
        }
        return subprocess.run(
            [sys.executable, str(SCRIPT)], cwd=self.root, env=env,
            capture_output=True, text=True, check=False,
        )

    def assert_rejected(self, result, expected):
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(expected, result.stderr)
        self.assertNotIn("Traceback", result.stderr)
        self.assertNotIn(FAKE_HASH, result.stderr + result.stdout)
        self.assertNotIn(FAKE_KEY, result.stderr + result.stdout)
        self.assertEqual(self.java.read_text(encoding="utf-8"), JAVA)
        self.assertEqual(self.firebase.read_text(encoding="utf-8"), "original firebase")

    def test_valid_configuration_and_maximum_api_id(self):
        config = fixture_config()
        other = copy.deepcopy(config["client"][0])
        other["client_info"]["android_client_info"]["package_name"] = "com.example.other"
        config["client"].append(other)
        result = self.run_configuration(config, API_ID="2147483647")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("APP_ID = 2147483647;", self.java.read_text())
        self.assertIn('APP_HASH = "' + FAKE_HASH + '";', self.java.read_text())
        for flag in ("SUPPORTS_PASSKEYS", "SUPPORTS_FPNV", "CHECK_UPDATES"):
            self.assertIn(flag + " = false;", self.java.read_text())
        self.assertIn("IS_BILLING_UNAVAILABLE = true;", self.java.read_text())
        self.assertEqual(json.loads(self.firebase.read_text()), config)
        self.assertNotIn(FAKE_HASH, result.stdout)
        self.assertNotIn(FAKE_KEY, result.stdout)
        self.assertEqual(list(self.firebase.parent.glob(".vibegram-config-*")), [])

    def test_invalid_api_ids_are_rejected_without_writing(self):
        for value in ("", "0", "-1", "0123", "2147483648", "123456789012"):
            with self.subTest(value=value):
                self.assert_rejected(self.run_configuration(API_ID=value), "Invalid TELEGRAM_API_ID")

    def test_invalid_api_hash_not_echoed(self):
        result = self.run_configuration(API_HASH="private-input-must-not-be-printed")
        self.assert_rejected(result, "Invalid TELEGRAM_API_HASH")
        self.assertNotIn("private-input-must-not-be-printed", result.stderr + result.stdout)

    def test_invalid_json_and_non_object_roots(self):
        for value in ("not json", "null", "[]", "123", '"private-firebase-input"'):
            with self.subTest(value=value):
                self.assert_rejected(self.run_configuration(FIREBASE_CONFIG=value), "FIREBASE_GOOGLE_SERVICES_JSON")
                self.assertNotIn("private-firebase-input", self.run_configuration(FIREBASE_CONFIG=value).stderr)

    def test_bad_client_shapes_are_reported_consistently(self):
        for value in ({}, None, [None], [1], [{"client_info": []}], [{"client_info": {"android_client_info": []}}]):
            config = fixture_config()
            config["client"] = value
            with self.subTest(value=value):
                self.assert_rejected(self.run_configuration(config), "FIREBASE_GOOGLE_SERVICES_JSON")

    def test_wrong_or_duplicate_package_rejected(self):
        config = fixture_config()
        config["client"][0]["client_info"]["android_client_info"]["package_name"] = "com.other.app"
        self.assert_rejected(self.run_configuration(config), "FIREBASE_GOOGLE_SERVICES_JSON")
        config = fixture_config()
        config["client"].append(copy.deepcopy(config["client"][0]))
        self.assert_rejected(self.run_configuration(config), "FIREBASE_GOOGLE_SERVICES_JSON")

    def test_bad_api_key_shapes_rejected(self):
        for value in ([], {}, [None], [1], [{}], [{"current_key": 123}], [{"current_key": "  " }]):
            config = fixture_config()
            config["client"][0]["api_key"] = value
            with self.subTest(value=value):
                self.assert_rejected(self.run_configuration(config), "FIREBASE_GOOGLE_SERVICES_JSON")

    def test_bad_project_or_app_id_rejected(self):
        config = fixture_config()
        config["project_info"] = {"project_id": [], "project_number": "123"}
        self.assert_rejected(self.run_configuration(config), "FIREBASE_GOOGLE_SERVICES_JSON")
        config = fixture_config()
        config["client"][0]["client_info"]["mobilesdk_app_id"] = 1
        self.assert_rejected(self.run_configuration(config), "FIREBASE_GOOGLE_SERVICES_JSON")

    def test_unexpected_java_declaration_keeps_both_files_unchanged(self):
        bad_java = JAVA + "\npublic static int APP_ID = 1;"
        self.java.write_text(bad_java, encoding="utf-8")
        result = self.run_configuration()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Unexpected upstream declaration: APP_ID", result.stderr)
        self.assertEqual(self.java.read_text(), bad_java)
        self.assertEqual(self.firebase.read_text(), "original firebase")

    def test_missing_output_directory_does_not_replace_java(self):
        self.firebase.unlink()
        self.firebase.parent.rmdir()
        result = self.run_configuration()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Unable to prepare VibeGram CI configuration files", result.stderr)
        self.assertEqual(self.java.read_text(), JAVA)
        self.assertEqual(list(self.java.parent.glob(".vibegram-config-*")), [])


if __name__ == "__main__":
    unittest.main()
