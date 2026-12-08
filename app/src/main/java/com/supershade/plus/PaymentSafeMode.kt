package com.supershade.plus

import android.content.Context

/**
 * Payment-safe mode. UPI, wallet and banking apps refuse to run, or silently ignore taps, while any
 * other app has a window drawn over them ("screen overlay detected"). SuperShade keeps a thin touch
 * strip along the top edge and shows pop-ups, so while one of these apps is in front it takes
 * every one of its windows down, and puts them back when you leave.
 *
 * It only removes SuperShade's own windows. Apps that look at Developer options, USB / wireless
 * debugging, or at which accessibility services are enabled still see those; that is a property of
 * the phone's settings, not of anything this app draws.
 */
object PaymentSafeMode {

    /** True while a payment / banking app is the foreground app. */
    @Volatile var active: Boolean = false

    private val KNOWN = setOf(
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",
        "com.phonepe.app.preprod",
        "net.one97.paytm",
        "in.org.npci.upiapp", // BHIM
        "com.dreamplug.androidapp", // CRED
        "com.mobikwik_new",
        "com.freecharge.android",
        "in.amazon.mShop.android.shopping",
        "com.amazon.mShop.android.shopping",
        "com.sbi.upi",
        "com.sbi.lotusintouch",
        "com.snapwork.hdfc",
        "com.csam.icici.bank.imobile",
        "com.axis.mobile",
        "com.kotak.mobile",
        "com.infrasofttech.centralbankofindia",
        "com.canarabank.mobility",
        "com.pnb.pnbone",
        "com.whatsapp.payments",
    )

    /** Fragments that mark a payment or banking app's package name. */
    private val FRAGMENTS = listOf("upi", "paisa", "phonepe", "paytm", "bhim", "netbanking", "mobilebank", "bank.")

    const val KEY_EXTRA = "payment_safe_extra_packages"

    fun enabled(context: Context): Boolean = PlusSettings.paymentSafe(context)

    fun matches(context: Context, pkg: String): Boolean {
        if (!enabled(context) || pkg.isBlank()) return false
        if (pkg in KNOWN) return true
        if (pkg in PlusSettings.oneUiStringSet(context, KEY_EXTRA)) return true
        val lower = pkg.lowercase()
        return FRAGMENTS.any { lower.contains(it) }
    }
}
