# Artifact comparison tools

Run from the root of VibeGram using Python 3 (no third-party dependencies):

```sh
python apkdiff.py original.apk candidate.apk
python apkfrombundle.py app.aab candidate.apk
python -m unittest discover -s tests -p 'test_artifact_comparison.py' -v
```

Exit status is **0** for a match, **1** for a difference, and **2** for
invalid usage or unreadable/ambiguous archives. Do not ignore these exit
statuses in automation.

The APK-to-APK comparison checks uncompressed ZIP file contents, excluding
the existing v1 signing records. It does not compare the APK signing block,
ZIP metadata or compression and does not authenticate the signing key.

The bundle comparison checks the untransformed payloads of APK entries
against the AAB base module; the compiled manifest, resources and APK
metadata are excluded. It is not a full byte-for-byte reconstruction or
proof of provenance. It does not verify extra bundle entries, app
installation or signatures. Use the Android SDK's signing verification
and the project's APK build and device checks independently.
