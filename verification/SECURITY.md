# Security review notes

## Scope

Assume an uncompromised Android installation. Protect local data at rest, portable snapshots and incidental display exposure. A malicious IME, accessibility service, rooted OS or external camera can see unlocked data. Clipboard consumers and file managers operate outside Priva. Anyone with a copy of a vault or backup can attempt offline guesses. There is no recovery service.

## Key lifecycle

The Android writer uses 32 random bytes as the local data key. It derives a wrapping key using Argon2id 1.3 with 65,536 KiB, three iterations and four lanes. Every wrapper and portable export gets a fresh 16-byte salt. AES-256-GCM uses independent 12-byte random IVs and 128-bit tags. Local headers bind the complete passphrase wrapper to the data. Data, wrapper, biometrics and backup use distinct associated data. The platform generates the biometric IV. Strong authentication authorizes each biometric key operation.

Mutable buffers are wiped where feasible. Kotlin strings, OS inputs, platform cryptography, JNI and parser buffers can leave copies in managed or native memory. An in-flight KDF can finish after lock. Session cancellation prevents its result from reopening a locked vault. The repository closes an undelivered key even if cancellation occurs while dispatching back from IO. Biometric failure leaves the passphrase path available. The enrollment offer follows creation or rotation. Enabling biometrics later in Settings requires another vault passphrase check. A fresh export approval expires after two minutes and is consumed before the save attempt, including on failure.

Closing a local key clears its mutable material and prevents later reads or duplication through the key object. Each background mutation holds a separate working copy for its own lifetime. Biometric wrappers must be exactly 60 bytes. Priva removes the shortcut on a missing alias, a malformed wrapper, a failed authentication tag or [permanent key invalidation](https://developer.android.com/reference/android/security/keystore/KeyPermanentlyInvalidatedException). Cancellation and temporary prompt errors keep the existing shortcut. Android enrollment remains under user control.

## Storage and transactions

AtomicFile writes encrypted bytes only under noBackupFilesDir. The repository checks the staged sibling against the intended bytes and authenticates it before finishWrite, then checks the committed bytes. Android AtomicFile staging uses an implementation-specific .new suffix, so validate it on each Android release. A mutex serializes access. Mutations check the prior decrypted snapshot. For edits the repository compares authenticated bytes against a validated serialization of the expected prior vault. A mismatch takes the full decode and equality path. The staging check compares authenticated plaintext against a temporary SHA-256 digest of the validated serialization. No plaintext fingerprint is stored. This check cannot detect errors shared by the writer and serializer, so the tests separately compare v1 output against the previous sorted-key implementation and independent Python reader. The retry timer and display preferences contain no credentials. The retry deadline survives process restarts. When the boot counter is available and unchanged, it uses elapsed time. After reboot, on older stored state or when the counter is unavailable, it uses the wall clock. Wall clock changes can affect this fallback. Idle expiry uses elapsed time. There is no rollback protection against a privileged adversary replacing an entire previous snapshot.

Rotation stages and authenticates the new vault before retiring the old biometric shortcut, then commits the vault. If interrupted between retiring the shortcut and committing the file, the old passphrase still works and the user may have to enable biometrics again. At startup, cleanup runs under the writer mutex and discards abandoned vault staging files. The [AtomicFile contract](https://developer.android.com/reference/android/util/AtomicFile) requires callers to coordinate access.

MediaStore publication happens after reopening the pending download and comparing the authenticated snapshot. Recovery explicitly selects [pending rows](https://developer.android.com/reference/android/provider/MediaStore.MediaColumns#IS_PENDING) owned by this package in Download/Priva and rechecks those conditions during deletion. Cleanup is best effort and retried on startup. If the process stops after publication but before recording history, the last-backup date can lag behind the valid file in Downloads. A backup and its history are separate writes. Import reads a single content URI from system local document providers. The document picker, provider ownership and OEM migration behavior deserve explicit device tests. Only an in-memory operation and URI bridge picker reauthentication.

## Display and input

Priva retains [Android screenshot protection](https://developer.android.com/security/fraud-prevention/activities#flag_secure) for the activity, dialogs and bottom sheet. Recents screenshots are disabled. During a [window focus handoff](https://developer.android.com/reference/android/app/Activity#onWindowFocusChanged(boolean)), only a focused, attached Priva modal can leave the masked activity visible. Android biometric prompts and unrelated windows get an opaque themed cover. The [Add sheet and brief action confirmations](motion/README.md) render inside the secure activity. The sheet requires no focus handoff. Lock removes both with the session. See the [window tests](interior/README.md).

The activity requests that Android suppress non-system overlays. Secret inputs clear accessibility event text and previous text as well as node text. They retain the password flag and hidden or revealed state. This limits incidental disclosure. It does not establish that the entire app is inaccessible to a malicious accessibility service or that every screen reader announces controls correctly.

## Delegated network requests

The Beta network test caught a startup request from AndroidX EmojiCompat to the system font provider. The [AndroidX emoji documentation](https://developer.android.com/develop/ui/views/text-and-emoji/emoji2) describes the default provider and removal rule. The merged manifest disables EmojiCompatInitializer. Priva uses installed emoji glyphs and its local font assets. Newer emoji may have no glyph on older software. The verifier rejects the initializer in the packaged APK. Repeat online tests on a fresh system image before distribution. A previously cached font can mask regressions. Inspect the system provider logs alongside traffic counters. Android [TrafficStats](https://developer.android.com/reference/android/net/TrafficStats#setThreadStatsUid(int)) permits system attribution of delegated work.

## File contract

The fixed ASCII header schema has only strings, small exact integers and objects. The encoder sorts keys and emits compact UTF-8, sufficient for the v1 RFC 8785 header domain. It is not a general JSON canonicalizer. Readers reject malformed encoding, duplicate keys, extra or missing fields, type errors and noncanonical Base64. Future schema versions need separate code. Test randomness belongs only to verification/interop.py. The known phrase and encrypted test vector are public synthetic test data.

## Review before distribution

Check the PRD acceptance matrix and OWASP MASVS storage, cryptography, authentication and platform controls with an independent reviewer. Audit dependency versions, key invalidation, GCM invocation bounds, error handling, process death, memory under hostile files, picker identity, saved state, side channels and migration. No security certification is claimed.
