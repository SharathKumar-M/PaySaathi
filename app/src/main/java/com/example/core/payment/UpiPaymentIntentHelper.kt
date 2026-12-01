package com.example.core.payment

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Utility for opening installed UPI applications (Google Pay, PhonePe, Paytm, BHIM)
 * via NPCI standard upi://pay URI Intent.
 * PaySaathi NEVER collects or stores UPI PINs, banking passwords, or bank OTPs.
 */
object UpiPaymentIntentHelper {

    fun launchUpiIntent(
        context: Context,
        upiId: String,
        payeeName: String,
        amountText: String,
        note: String,
        onError: (String) -> Unit
    ) {
        val cleanUpi = upiId.trim()
        val cleanName = payeeName.trim()
        val cleanAmount = amountText.trim().filter { it.isDigit() || it == '.' }
        val cleanNote = note.trim()

        if (cleanUpi.isBlank()) {
            onError("UPI ID cannot be blank.")
            return
        }

        val uriBuilder = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", cleanUpi)

        if (cleanName.isNotBlank()) {
            uriBuilder.appendQueryParameter("pn", cleanName)
        }
        val amountVal = cleanAmount.toDoubleOrNull() ?: 0.0
        if (amountVal > 0.0) {
            uriBuilder.appendQueryParameter("am", String.format(java.util.Locale.US, "%.2f", amountVal))
        }
        uriBuilder.appendQueryParameter("cu", "INR")
        if (cleanNote.isNotBlank()) {
            uriBuilder.appendQueryParameter("tn", cleanNote)
        }

        val intent = Intent(Intent.ACTION_VIEW, uriBuilder.build())
        val chooser = Intent.createChooser(intent, "Pay via UPI App (GPay, PhonePe, Paytm, BHIM)")

        try {
            context.startActivity(chooser)
        } catch (e: Exception) {
            onError("No supported UPI app (Google Pay, PhonePe, Paytm, BHIM) found on this device.")
        }
    }
}
