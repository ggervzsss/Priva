package app.priva.vault

import android.hardware.biometrics.BiometricPrompt
import org.junit.Assert.*
import org.junit.Test

class AuthenticationTest {
    @Test fun onlyDeliberateCancellationIsSilent() {
        assertSame(BiometricResult.Cancelled,biometricError(BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED))
        assertSame(BiometricResult.LockedOut,biometricError(BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT))
        assertSame(BiometricResult.LockedOut,biometricError(BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT))
        assertSame(BiometricResult.Unavailable,biometricError(BiometricPrompt.BIOMETRIC_ERROR_CANCELED))
        assertSame(BiometricResult.Unavailable,biometricError(BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE))
    }

    @Test fun onlyLockedMaskedPromptCanSupplyBackdrop() {
        val locked = Ui(true,Appearance(),operation = Operation.Prompt,bioEnabled = true)
        assertTrue(locked.unlockPrompt)
        assertFalse(locked.copy(operation = null).unlockPrompt)
        assertFalse(locked.copy(operation = Operation.Open).unlockPrompt)
        assertFalse(locked.copy(vault = Vault(emptyList())).unlockPrompt)
        assertFalse(locked.copy(reveal = "unlock").unlockPrompt)
        assertFalse(locked.copy(exists = false).unlockPrompt)
        assertFalse(locked.copy(bioEnabled = false).unlockPrompt)
        assertFalse(locked.copy(notice = "Backup details").unlockPrompt)
    }
}
