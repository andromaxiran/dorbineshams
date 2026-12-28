package com.example.billing

import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultRegistry
import com.example.BuildConfig
import ir.cafebazaar.poolakey.Payment
import ir.cafebazaar.poolakey.config.PaymentConfiguration
import ir.cafebazaar.poolakey.config.SecurityCheck
import ir.cafebazaar.poolakey.Connection
import ir.cafebazaar.poolakey.entity.PurchaseInfo
import ir.cafebazaar.poolakey.request.PurchaseRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object BazaarProducts {
    const val CUSTOM_TEXT = "shamscam_custom_text"
    const val CUSTOM_LOGO = "shamscam_custom_logo"
    const val PRO_BUNDLE = "shamscam_pro_bundle"
}

enum class BillingConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    UNAVAILABLE,
    ERROR,
}

data class BillingUiState(
    val connectionState: BillingConnectionState = BillingConnectionState.IDLE,
    val isConfigured: Boolean = false,
    val isPurchasing: Boolean = false,
    val activeSku: String? = null,
    val isRestoring: Boolean = false,
    val statusMessage: String? = null,
)

/**
 * Cafe Bazaar in-app billing manager powered by Poolakey 2.3.0.
 * Verifies purchases locally with the developer RSA public key supplied via BuildConfig.CAFEBAZAAR_RSA_KEY.
 */
class BazaarBillingManager(
    private val context: Context,
    private val onEntitlementsUnlocked: (unlockText: Boolean, unlockLogo: Boolean) -> Unit,
    private val onToast: (String) -> Unit,
) {
    companion object {
        private const val TAG = "BazaarBilling"
    }

    private val rsaPublicKey: String = runCatching { BuildConfig.CAFEBAZAAR_RSA_KEY.trim() }.getOrDefault("")
    private val isConfigured: Boolean = rsaPublicKey.isNotEmpty() && rsaPublicKey != "YOUR_CAFEBAZAAR_RSA_KEY"

    private val _state = MutableStateFlow(BillingUiState(isConfigured = isConfigured))
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private var payment: Payment? = null
    private var connection: Connection? = null
    private var pendingPurchaseAction: (() -> Unit)? = null

    fun connect(onReady: (() -> Unit)? = null) {
        if (!isConfigured) {
            _state.update {
                it.copy(
                    connectionState = BillingConnectionState.UNAVAILABLE,
                    statusMessage = "کلید پرداخت کافه‌بازار هنوز در تنظیمات نسخه تنظیم نشده است.",
                )
            }
            return
        }
        if (_state.value.connectionState == BillingConnectionState.CONNECTED) {
            onReady?.invoke()
            return
        }
        if (onReady != null) {
            pendingPurchaseAction = onReady
        }
        if (_state.value.connectionState == BillingConnectionState.CONNECTING) {
            return
        }

        _state.update {
            it.copy(
                connectionState = BillingConnectionState.CONNECTING,
                statusMessage = null,
            )
        }

        runCatching {
            val instance = payment ?: Payment(
                context = context.applicationContext,
                config = PaymentConfiguration(
                    localSecurityCheck = SecurityCheck.Enable(rsaPublicKey = rsaPublicKey),
                ),
            ).also { payment = it }

            connection?.disconnect()
            connection = instance.connect {
                connectionSucceed {
                    _state.update {
                        it.copy(
                            connectionState = BillingConnectionState.CONNECTED,
                            statusMessage = null,
                        )
                    }
                    syncPurchasedProducts(silent = true)
                    val action = pendingPurchaseAction
                    pendingPurchaseAction = null
                    action?.invoke()
                }
                connectionFailed { throwable ->
                    Log.w(TAG, "Cafe Bazaar connection failed", throwable)
                    pendingPurchaseAction = null
                    _state.update {
                        it.copy(
                            connectionState = BillingConnectionState.UNAVAILABLE,
                            isPurchasing = false,
                            activeSku = null,
                            statusMessage = "اتصال به کافه‌بازار برقرار نشد. لطفاً از نصب و به‌روز بودن اپلیکیشن بازار مطمئن شوید.",
                        )
                    }
                }
                disconnected {
                    _state.update {
                        it.copy(connectionState = BillingConnectionState.IDLE)
                    }
                }
            }
        }.onFailure { throwable ->
            Log.e(TAG, "Failed to initialize Poolakey", throwable)
            pendingPurchaseAction = null
            _state.update {
                it.copy(
                    connectionState = BillingConnectionState.ERROR,
                    statusMessage = "امکان راه‌اندازی سرویس پرداخت کافه‌بازار روی این دستگاه وجود ندارد.",
                )
            }
        }
    }

    fun purchase(
        registry: ActivityResultRegistry,
        productId: String,
    ) {
        if (!isConfigured) {
            val msg = "کلید RSA کافه‌بازار (CAFEBAZAAR_RSA_KEY) تنظیم نشده است."
            _state.update { it.copy(statusMessage = msg) }
            onToast(msg)
            return
        }

        if (_state.value.connectionState != BillingConnectionState.CONNECTED) {
            _state.update {
                it.copy(
                    isPurchasing = true,
                    activeSku = productId,
                    statusMessage = "در حال اتصال به کافه‌بازار…",
                )
            }
            connect {
                launchPurchaseFlow(registry, productId)
            }
            return
        }

        launchPurchaseFlow(registry, productId)
    }

    private fun launchPurchaseFlow(
        registry: ActivityResultRegistry,
        productId: String,
    ) {
        val instance = payment ?: return
        _state.update {
            it.copy(
                isPurchasing = true,
                activeSku = productId,
                statusMessage = null,
            )
        }

        runCatching {
            instance.purchaseProduct(
                registry = registry,
                request = PurchaseRequest(
                    productId = productId,
                    payload = "shamscam_$productId",
                ),
            ) {
                purchaseFlowBegan {
                    _state.update { it.copy(statusMessage = null) }
                }
                failedToBeginFlow { error ->
                    Log.w(TAG, "Failed to begin purchase flow", error)
                    _state.update {
                        it.copy(
                            isPurchasing = false,
                            activeSku = null,
                            statusMessage = "شروع صفحه پرداخت کافه‌بازار ممکن نشد.",
                        )
                    }
                    onToast("شروع پرداخت کافه‌بازار ممکن نشد")
                }
                purchaseSucceed { info ->
                    applyPurchasedItems(listOf(info), notifyUser = true)
                    _state.update {
                        it.copy(
                            isPurchasing = false,
                            activeSku = null,
                            statusMessage = null,
                        )
                    }
                }
                purchaseCanceled {
                    _state.update {
                        it.copy(
                            isPurchasing = false,
                            activeSku = null,
                            statusMessage = "پرداخت لغو شد.",
                        )
                    }
                }
                purchaseFailed { error ->
                    Log.w(TAG, "Purchase failed", error)
                    _state.update {
                        it.copy(
                            isPurchasing = false,
                            activeSku = null,
                            statusMessage = "پرداخت ناموفق بود. در صورت کسر وجه، با «بازگردانی خریدها» بررسی کنید.",
                        )
                    }
                    onToast("پرداخت انجام نشد")
                }
            }
        }.onFailure { error ->
            Log.e(TAG, "Error launching purchase flow", error)
            _state.update {
                it.copy(
                    isPurchasing = false,
                    activeSku = null,
                    statusMessage = "خطا در اجرای پرداخت درون‌برنامه‌ای.",
                )
            }
        }
    }

    fun restorePurchases() {
        if (!isConfigured) {
            val msg = "کلید پرداخت کافه‌بازار تنظیم نشده است."
            _state.update { it.copy(statusMessage = msg) }
            onToast(msg)
            return
        }
        _state.update { it.copy(isRestoring = true, statusMessage = "در حال بررسی خریدهای قبلی در کافه‌بازار…") }
        if (_state.value.connectionState != BillingConnectionState.CONNECTED) {
            connect {
                syncPurchasedProducts(silent = false)
            }
        } else {
            syncPurchasedProducts(silent = false)
        }
    }

    private fun syncPurchasedProducts(silent: Boolean) {
        val instance = payment ?: run {
            _state.update { it.copy(isRestoring = false) }
            return
        }
        runCatching {
            instance.getPurchasedProducts {
                querySucceed { purchases ->
                    val unlockedAny = applyPurchasedItems(purchases, notifyUser = false)
                    _state.update {
                        it.copy(
                            isRestoring = false,
                            statusMessage = if (!silent) {
                                if (unlockedAny) {
                                    "خریدهای قبلی شما با موفقیت فعال شد."
                                } else {
                                    "خرید فعالی برای این حساب کافه‌بازار یافت نشد."
                                }
                            } else {
                                null
                            },
                        )
                    }
                    if (!silent) {
                        onToast(
                            if (unlockedAny) "خریدهای قبلی بازیابی شد" else "خرید فعالی یافت نشد",
                        )
                    }
                }
                queryFailed { error ->
                    Log.w(TAG, "Failed to query purchases", error)
                    _state.update {
                        it.copy(
                            isRestoring = false,
                            statusMessage = if (!silent) "بررسی خریدهای قبلی ناموفق بود." else null,
                        )
                    }
                    if (!silent) {
                        onToast("خطا در استعلام خریدها از کافه‌بازار")
                    }
                }
            }
        }.onFailure { error ->
            Log.e(TAG, "Query purchases threw", error)
            _state.update {
                it.copy(
                    isRestoring = false,
                    statusMessage = if (!silent) "خطا در ارتباط با کافه‌بازار." else null,
                )
            }
        }
    }

    private fun applyPurchasedItems(items: List<PurchaseInfo>, notifyUser: Boolean): Boolean {
        var unlockText = false
        var unlockLogo = false
        for (item in items) {
            when (item.productId) {
                BazaarProducts.CUSTOM_TEXT -> unlockText = true
                BazaarProducts.CUSTOM_LOGO -> unlockLogo = true
                BazaarProducts.PRO_BUNDLE -> {
                    unlockText = true
                    unlockLogo = true
                }
            }
        }
        if (unlockText || unlockLogo) {
            onEntitlementsUnlocked(unlockText, unlockLogo)
            if (notifyUser) {
                val msg = when {
                    unlockText && unlockLogo -> "پکیج ویژه دوربین شمس با موفقیت فعال شد"
                    unlockText -> "قابلیت متن دلخواه روی واترمارک فعال شد"
                    else -> "قابلیت لوگوی اختصاصی روی واترمارک فعال شد"
                }
                onToast(msg)
            }
            return true
        }
        return false
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun disconnect() {
        pendingPurchaseAction = null
        runCatching { connection?.disconnect() }
        connection = null
    }
}
