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

    @Test fun biometricOpeningRequiresAnEmptyLockedScreen() {
        val opening = Ui(true,Appearance(),operation = Operation.BiometricOpen,bioEnabled = true)
        assertTrue(opening.busy && opening.unlockPrompt)
        assertFalse(opening.copy(vault = Vault()).unlockPrompt)
        assertFalse(opening.copy(operation = Operation.Verify).unlockPrompt)
        assertFalse(opening.copy(operation = Operation.Refresh).unlockPrompt)
        assertFalse(opening.copy(reveal = "unlock").unlockPrompt)
        assertFalse(opening.copy(error = "Failure").unlockPrompt)
        assertFalse(opening.copy(notice = "Backup details").unlockPrompt)
        assertFalse(opening.copy(bioEnabled = false).unlockPrompt)
        assertFalse(opening.copy(exists = false).unlockPrompt)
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
