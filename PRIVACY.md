# Privacy-hardened fork

This branch restricts the accessibility service to Orna (playorna.com.orna).
Every event source, traversal root, and child node is checked against this package;
password and editable nodes are not read. The app uses the accessibility overlay
rather than the separate system-alert-window permission. Screen-derived log
output and the developer's GitHub debug upload code are disabled/removed.

Internet, network state, log-reading, and system-alert-window permissions are
explicitly removed during manifest merging. The 12 item databases are derived
at build time from the original Orna-tools/OA_Database repository at the revision
recorded in tools/item-database-lock.json and verified against per-file SHA-256
digests. There is no runtime download. Change the database language in Settings
> Data Management. OS-managed cloud backups are disabled; explicit local exports
remain available. Only restore backups you trust.

The application uses a distinct package ID (com.lloir.ornaassistant.privacy;
.debug for debug builds) so it does not replace the upstream installation.
Uninstall or disable the upstream accessibility service separately.

## Build and verify
Requires JDK 17, Android SDK 36, Python 3, and Gradle's wrapper.
```sh
python3 tools/prepare_item_database.py
python3 tools/check_privacy.py
bash gradlew :app:assembleDebug :app:testDebugUnitTest
```
To populate assets from an already downloaded database checkout, pass
`--source-dir /path/to/OA_Database`. The files must match the lock file exactly.
Use the hosted Privacy build workflow to run the same checks and produce a debug
APK with a permissions report and SHA-256 digest. Independently validate the
merged manifest and runtime behavior before granting accessibility access.

## Diagnostic build
Debug builds emit fixed event labels, screen-type enums, and aggregate row counts
under the logcat tag `OrnaDiag`; no names, screen text, item attributes, material
quantities, or exception messages are emitted by this diagnostic logger.
```sh
adb logcat -c
adb logcat -v time -s OrnaDiag:I AndroidRuntime:E
```
Enable Material Tracking, open the English-language game's Materials tab, scroll
slowly, then refresh the Assistant Materials page. The parser reads visible
accessibility rows only. Other languages and layouts require additional testing.

## In-place updates

On your own computer, create a private PKCS12 keystore using Java keytool,
with alias `ornaassistant`. Keep a secure backup of the file and password.
Set the repository's GitHub Actions secrets `ORNA_SIGNING_KEYSTORE` (base64 of
the file, on one line) and `ORNA_SIGNING_PASSWORD` (keystore password).
Do not commit signing credentials. The workflow signs the verified diagnostic
APK with the same key each time, preserves the app ID and uses the Git-based
increasing version code. Only permanently signed artifacts are published as
GitHub Releases. Without both secrets, CI produces a test-only artifact (or
fails if only one secret is present). The APK remains a debuggable
diagnostic build, not a production release.
