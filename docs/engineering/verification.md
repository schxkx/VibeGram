# Verification and reference register

## Reference candidates (not a completed source audit)
EntinyGram, InuGram, ImmoGram, AlkuGram, SnowGram and UzbekGram. Resolve exact repository, revision and license before using each source. Record source path, target path, dependencies and adaptation decisions for each port. Do not assume compatible APIs.

## Feature acceptance
For each visible control record row ID, click handler, persisted key, actual consumer, account scope, lifecycle refresh, supported Android versions and observable expected behavior. Check disabled states, cancellation and errors. Test enabling and disabling, reopening screens, process restart and account switching. For privacy features test notification and preview behavior as well as chat entry. For media test permissions and unsupported formats. For UI test login, chat, profile, nested settings and long-press message overlays with global backgrounds enabled and disabled.

## Release gate
Check active Actions runs before editing. Review diff and dependency changes. Compile APK and record run URL and exact commit. Device smoke test is separate; do not mark it passed without evidence. Record unresolved failures. No empty controls or success-returning placeholders.

## Known investigation targets
Message content missing behind long-press overlay (user screenshot; cause unverified). Theme marketplace depends on public GitHub raw URLs. Plugin system currently supports restricted JSON manifests, not a general JavaScript runtime. Full runtime verification remains outstanding.
