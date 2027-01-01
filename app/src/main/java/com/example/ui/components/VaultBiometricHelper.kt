package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.hardware.fingerprint.FingerprintManagerCompat
import androidx.fragment.app.FragmentActivity

/**
 * Detailed status covering ALL Android fingerprint sensor placements:
 * in-display (layar), side power button (samping), and rear-mounted (belakang).
 */
enum class VaultBiometricStatus {
    READY,
    NONE_ENROLLED,
    UNAVAILABLE,
    NO_HARDWARE
}

/**
 * Detects fingerprint/biometric readiness across all sensor types (in-display, side, rear),
 * checking BIOMETRIC_STRONG, BIOMETRIC_WEAK, and legacy FingerprintManagerCompat fallback.
 */
fun getVaultBiometricStatus(context: Context): VaultBiometricStatus {
    val bm = runCatching { BiometricManager.from(context) }.getOrNull()
    val strong = runCatching { bm?.canAuthenticate(BIOMETRIC_STRONG) }.getOrNull()
    val weak = runCatching { bm?.canAuthenticate(BIOMETRIC_WEAK) }.getOrNull()
    val legacyFp = runCatching { FingerprintManagerCompat.from(context) }.getOrNull()
    val legacyHardware = runCatching { legacyFp?.isHardwareDetected == true }.getOrDefault(false)
    val legacyEnrolled = runCatching { legacyFp?.hasEnrolledFingerprints() == true }.getOrDefault(false)

    return when {
        strong == BiometricManager.BIOMETRIC_SUCCESS ||
            weak == BiometricManager.BIOMETRIC_SUCCESS ||
            (legacyHardware && legacyEnrolled) -> VaultBiometricStatus.READY

        strong == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
            weak == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
            legacyHardware -> VaultBiometricStatus.NONE_ENROLLED

        strong == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ||
            weak == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> VaultBiometricStatus.UNAVAILABLE

        else -> VaultBiometricStatus.NO_HARDWARE
    }
}

fun isVaultBiometricAvailable(context: Context): Boolean =
    getVaultBiometricStatus(context) == VaultBiometricStatus.READY

/**
 * Chooses the most compatible authenticator flag for the device's fingerprint sensor
 * (works equally for in-display, side button, and rear capacitive sensors).
 */
private fun resolveAllowedAuthenticators(context: Context): Int {
    val bm = runCatching { BiometricManager.from(context) }.getOrNull()
    val strong = runCatching { bm?.canAuthenticate(BIOMETRIC_STRONG) }.getOrNull()
    val weak = runCatching { bm?.canAuthenticate(BIOMETRIC_WEAK) }.getOrNull()
    return when {
        strong == BiometricManager.BIOMETRIC_SUCCESS -> BIOMETRIC_STRONG
        weak == BiometricManager.BIOMETRIC_SUCCESS -> BIOMETRIC_WEAK
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> BIOMETRIC_STRONG or BIOMETRIC_WEAK
        else -> BIOMETRIC_STRONG
    }
}

/**
 * Opens Android system fingerprint / biometric enrollment settings so the user can add
 * a fingerprint directly when none is enrolled yet.
 */
fun openBiometricEnrollSettings(context: Context) {
    val intents = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            add(
                Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                    putExtra(
                        Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                        BIOMETRIC_STRONG or BIOMETRIC_WEAK
                    )
                }
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            add(Intent(Settings.ACTION_FINGERPRINT_ENROLL))
        }
        add(Intent(Settings.ACTION_SECURITY_SETTINGS))
    }
    for (intent in intents) {
        val launched = runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (launched) break
    }
}

/**
 * Launches the system BiometricPrompt sheet supporting ALL fingerprint sensor placements
 * (layar, tombol samping, maupun belakang). Falls back gracefully to PIN/Pola if canceled.
 */
fun showVaultBiometricPrompt(
    activity: FragmentActivity,
    title: String = "Buka Folder Aman",
    subtitle: String = "Tempelkan sidik jari di layar, samping, atau belakang",
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            val isUserDismissal = errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                errorCode == BiometricPrompt.ERROR_CANCELED
            if (!isUserDismissal) {
                val friendly = when (errorCode) {
                    BiometricPrompt.ERROR_NO_BIOMETRICS ->
                        "Belum ada sidik jari terdaftar di pengaturan HP."
                    BiometricPrompt.ERROR_HW_NOT_PRESENT ->
                        "Perangkat tidak memiliki sensor sidik jari."
                    BiometricPrompt.ERROR_HW_UNAVAILABLE ->
                        "Sensor sidik jari sedang sibuk. Coba lagi."
                    BiometricPrompt.ERROR_LOCKOUT, BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                        "Terlalu banyak percobaan. Gunakan PIN / Pola."
                    else -> errString.toString().ifBlank { "Autentikasi sidik jari gagal." }
                }
                onError(friendly)
            }
        }
    }

    val allowed = resolveAllowedAuthenticators(activity)
    val promptInfo = runCatching {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Gunakan PIN / Pola")
            .setAllowedAuthenticators(allowed)
            .build()
    }.getOrElse {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Gunakan PIN / Pola")
            .build()
    }

    runCatching {
        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }.onFailure {
        // Retry once with default prompt info if an OEM ROM rejects explicit authenticator flags
        runCatching {
            val fallbackInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText("Gunakan PIN / Pola")
                .build()
            BiometricPrompt(activity, executor, callback).authenticate(fallbackInfo)
        }.onFailure {
            onError("Sidik jari tidak dapat dibuka di perangkat ini.")
        }
    }
}
