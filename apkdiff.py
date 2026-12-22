"""Compare the contents of two APK ZIP archives, excluding v1 signing records."""
import sys
import zlib
from zipfile import BadZipFile, ZipFile


FILES_TO_IGNORE = {"META-INF/MANIFEST.MF", "META-INF/CERT.RSA", "META-INF/CERT.SF"}


def compareFiles(first, second):
    while True:
        first_bytes = first.read(65536)
        second_bytes = second.read(65536)
        if first_bytes != second_bytes:
            return False
        if not first_bytes:
            return True


def index_entries(archive, include):
    """Reject ambiguous names rather than silently selecting one ZIP entry."""
    entries = {}
    for info in archive.infolist():
        if not include(info.filename):
            continue
        if info.filename in entries:
            raise ValueError(f"Duplicate archive entry: {info.filename}")
        entries[info.filename] = info
    return entries


def compare(first, second):
    with ZipFile(first, "r") as first_zip, ZipFile(second, "r") as second_zip:
        first_entries = index_entries(first_zip, lambda name: name not in FILES_TO_IGNORE)
        second_entries = index_entries(second_zip, lambda name: name not in FILES_TO_IGNORE)
        if "AndroidManifest.xml" not in first_entries or "AndroidManifest.xml" not in second_entries:
            raise ValueError("APK manifest is missing from one or both archives")

        for name in sorted(first_entries.keys() - second_entries.keys()):
            print(f"file {name} not found in second APK")
            return False
        for name in sorted(second_entries.keys() - first_entries.keys()):
            print(f"file {name} not found in first APK")
            return False
        for name, first_info in first_entries.items():
            second_info = second_entries[name]
            if first_info.file_size != second_info.file_size:
                print(f"APK file {name} does not match")
                return False
            with first_zip.open(first_info) as first_file, second_zip.open(second_info) as second_file:
                if not compareFiles(first_file, second_file):
                    print(f"APK file {name} does not match")
                    return False
    return True


def main(args=None):
    args = sys.argv[1:] if args is None else args
    if len(args) != 2:
        print("Usage: apkdiff <pathToFirstApk> <pathToSecondApk>", file=sys.stderr)
        return 2
    try:
        matched = compare(*args)
    except (OSError, BadZipFile, ValueError, RuntimeError, EOFError, zlib.error) as error:
        print(f"Unable to compare APKs: {error}", file=sys.stderr)
        return 2
    print("APKs are the same!" if matched else "APKs are different!")
    return 0 if matched else 1


if __name__ == "__main__":
    sys.exit(main())
