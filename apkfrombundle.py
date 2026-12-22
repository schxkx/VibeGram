"""Compare APK file payloads with the corresponding entries of an AAB base module."""
import sys
import zlib
from zipfile import BadZipFile, ZipFile

from apkdiff import compareFiles, index_entries


FILES_TO_IGNORE = {"resources.arsc", "stamp-cert-sha256", "AndroidManifest.xml"}
BASE_PREFIXES = ("base/root/", "base/dex/", "base/manifest/", "base/")


def compared_apk_entry(name):
    return name not in FILES_TO_IGNORE and not name.startswith(("META-INF/", "res/"))


def bundle_apk_name(name):
    # Apply exactly one prefix; an inner "base/" directory is part of the path.
    for prefix in BASE_PREFIXES:
        if name.startswith(prefix):
            return name[len(prefix):]
    return None


def compareApkFromBundle(bundle, apk):
    with ZipFile(apk, "r") as apk_zip, ZipFile(bundle, "r") as bundle_zip:
        apk_entries = index_entries(apk_zip, lambda name: True)
        bundle_entries = index_entries(bundle_zip, lambda name: name.startswith("base/"))
        if "AndroidManifest.xml" not in apk_entries or "base/manifest/AndroidManifest.xml" not in bundle_entries:
            raise ValueError("APK or AAB base manifest is missing")

        mapped = {}
        for name, info in bundle_entries.items():
            if info.is_dir():
                continue
            apk_name = bundle_apk_name(name)
            if not apk_name or not compared_apk_entry(apk_name):
                continue
            if apk_name in mapped:
                raise ValueError(f"Multiple AAB entries map to APK path: {apk_name}")
            mapped[apk_name] = info

        candidates = {name: info for name, info in apk_entries.items()
                      if not info.is_dir() and compared_apk_entry(name)}
        if not candidates:
            raise ValueError("APK has no comparable file payloads")
        for name, apk_info in candidates.items():
            bundle_info = mapped.get(name)
            if bundle_info is None:
                print(f"file {name} not found in AAB base module")
                return False
            if apk_info.file_size != bundle_info.file_size:
                print(f"APK file {name} does not match")
                return False
            with apk_zip.open(apk_info) as apk_file, bundle_zip.open(bundle_info) as bundle_file:
                if not compareFiles(apk_file, bundle_file):
                    print(f"APK file {name} does not match")
                    return False
    return True


def main(args=None):
    args = sys.argv[1:] if args is None else args
    if len(args) != 2:
        print("Usage: apkfrombundle <pathToBundle> <pathToApk>", file=sys.stderr)
        return 2
    try:
        matched = compareApkFromBundle(*args)
    except (OSError, BadZipFile, ValueError, RuntimeError, EOFError, zlib.error) as error:
        print(f"Unable to compare APK with bundle: {error}", file=sys.stderr)
        return 2
    print("Compared APK file payloads match the AAB base module." if matched else "APK has difference!")
    return 0 if matched else 1


if __name__ == "__main__":
    sys.exit(main())
