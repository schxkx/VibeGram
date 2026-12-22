"""Prepare the manual VibeGram CI build without committing credentials."""
import json
import os
import re
import tempfile
from pathlib import Path


PACKAGE = "com.vibegram.messenger"
BUILD_VARS = Path("TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java")
FIREBASE_FILE = Path("TMessagesProj_App/google-services.json")
FIREBASE_ERROR = "FIREBASE_GOOGLE_SERVICES_JSON must contain the VibeGram Android client"


class ConfigurationError(Exception):
    """A safe, actionable configuration error that does not contain secrets."""


def nonempty_string(value):
    return isinstance(value, str) and bool(value.strip())


def validate_environment(env):
    api_id = env.get("API_ID", "")
    api_hash = env.get("API_HASH", "")
    if not re.fullmatch(r"[1-9][0-9]{0,9}", api_id) or int(api_id) > 2147483647:
        raise ConfigurationError("Invalid TELEGRAM_API_ID")
    if not re.fullmatch(r"[a-fA-F0-9]{32}", api_hash):
        raise ConfigurationError("Invalid TELEGRAM_API_HASH")

    try:
        config = json.loads(env.get("FIREBASE_CONFIG", ""))
        if not isinstance(config, dict):
            raise ValueError()
        clients = config["client"]
        if not isinstance(clients, list):
            raise ValueError()
        matches = []
        for client in clients:
            if not isinstance(client, dict):
                raise ValueError()
            info = client["client_info"]
            if not isinstance(info, dict):
                raise ValueError()
            android = info["android_client_info"]
            if not isinstance(android, dict) or not nonempty_string(android.get("package_name")):
                raise ValueError()
            if android["package_name"] == PACKAGE:
                matches.append(client)
        if len(matches) != 1:
            raise ValueError()

        client = matches[0]
        if not nonempty_string(client["client_info"].get("mobilesdk_app_id")):
            raise ValueError()
        keys = client["api_key"]
        if not isinstance(keys, list) or not keys or not isinstance(keys[0], dict):
            raise ValueError()
        if not nonempty_string(keys[0].get("current_key")):
            raise ValueError()
        project = config["project_info"]
        if not isinstance(project, dict) or not nonempty_string(project.get("project_id")):
            raise ValueError()
        number = project.get("project_number")
        if not (nonempty_string(number) or (type(number) is int and number > 0)):
            raise ValueError()
    except (ValueError, KeyError, TypeError):
        raise ConfigurationError(FIREBASE_ERROR) from None

    return api_id, api_hash, config


def replace_once(text, pattern, replacement, name):
    text, count = re.subn(pattern, lambda _: replacement, text)
    if count != 1:
        raise ConfigurationError("Unexpected upstream declaration: " + name)
    return text


def patch_build_vars(source, api_id, api_hash):
    source = replace_once(source, r"public static int APP_ID = \d+;", "public static int APP_ID = " + api_id + ";", "APP_ID")
    source = replace_once(source, r'public static String APP_HASH = "[^"]*";', 'public static String APP_HASH = "' + api_hash + '";', "APP_HASH")
    for flag in ("SUPPORTS_PASSKEYS", "SUPPORTS_FPNV", "CHECK_UPDATES"):
        source = replace_once(source, r"public static boolean " + flag + r" = (?:true|false);", "public static boolean " + flag + " = false;", flag)
    return replace_once(source, r"public static boolean IS_BILLING_UNAVAILABLE = (?:true|false);", "public static boolean IS_BILLING_UNAVAILABLE = true;", "IS_BILLING_UNAVAILABLE")


def write_configurations(outputs):
    # Stage both complete files before replacing either destination. This avoids
    # truncation and prevents a missing output directory from partially updating
    # the checkout. The individual replacements are atomic, not a transaction.
    staged = []
    try:
        for destination, content in outputs:
            if destination.exists() and not destination.is_file():
                raise OSError("Output is not a regular file")
            with tempfile.NamedTemporaryFile(
                dir=destination.parent, prefix=".vibegram-config-", mode="w",
                encoding="utf-8", delete=False
            ) as handle:
                temporary = Path(handle.name)
                staged.append((temporary, destination))
                handle.write(content)
        for temporary, destination in staged:
            temporary.replace(destination)
    finally:
        for temporary, _ in staged:
            temporary.unlink(missing_ok=True)


def main():
    try:
        api_id, api_hash, config = validate_environment(os.environ)
        source = BUILD_VARS.read_text(encoding="utf-8")
        source = patch_build_vars(source, api_id, api_hash)
        output = json.dumps(config, indent=2) + "\n"
        write_configurations([(BUILD_VARS, source), (FIREBASE_FILE, output)])
    except ConfigurationError as error:
        raise SystemExit(str(error)) from None
    except (OSError, UnicodeError):
        # Never print an exception that might contain a secret or its raw input.
        raise SystemExit("Unable to prepare VibeGram CI configuration files") from None
    print("VibeGram CI configuration validated.")


if __name__ == "__main__":
    main()
