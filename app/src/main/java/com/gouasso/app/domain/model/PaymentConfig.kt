package com.gouasso.app.domain.model

import kotlin.math.roundToLong

enum class PaymentMode {
    SIMULATION,
    PRODUCTION
}

/**
 * Configuration centrale du système de portefeuille et de retrait Gouasso.
 *
 * Pour basculer vers une API de paiement réelle :
 * 1. Déployer les Cloud Functions Firebase Mobile Money et configurer les clés côté serveur.
 * 2. Remplacer [PAYMENT_MODE] par [PaymentMode.PRODUCTION].
 */
object PaymentConfig {
    val PAYMENT_MODE: PaymentMode = PaymentMode.SIMULATION

    const val CURRENCY: String = "FCFA"
    const val MIN_WITHDRAWAL_AMOUNT: Double = 100.0

    /**
     * Frais configurés (0.0 par défaut = aucun frais appliqué).
     */
    const val CONFIGURED_FEE_RATE: Double = 0.0
    const val CONFIGURED_FIXED_FEE: Double = 0.0

    const val SIMULATION_DISCLAIMER: String = "MODE SIMULATION — Aucun transfert réel effectué"

    val hasConfiguredFees: Boolean
        get() = CONFIGURED_FEE_RATE > 0.0 || CONFIGURED_FIXED_FEE > 0.0

    fun computeFee(amount: Double): Double {
        if (!hasConfiguredFees || amount <= 0.0) return 0.0
        return ((amount * CONFIGURED_FEE_RATE) + CONFIGURED_FIXED_FEE).roundToLong().toDouble()
    }
}

data class PaymentRuntimeConfig(
    val paymentMode: PaymentMode = PaymentConfig.PAYMENT_MODE,
    val isDebugBuild: Boolean = false
) {
    val isSimulationMode: Boolean
        get() = paymentMode == PaymentMode.SIMULATION

    /**
     * Les boutons/outils de simulation ne sont jamais exposés aux encadreurs en build de production,
     * ni lorsque [paymentMode] vaut [PaymentMode.PRODUCTION].
     */
    val canUseSimulationControls: Boolean
        get() = isSimulationMode && isDebugBuild
}
