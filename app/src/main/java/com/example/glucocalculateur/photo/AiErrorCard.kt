package com.example.glucocalculateur.photo

import android.os.Parcelable
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.example.glucocalculateur.R
import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import com.example.glucocalculateur.ui.theme.Dimens
import kotlinx.coroutines.delay
import kotlinx.parcelize.Parcelize

/** Échec d'un appel, conservé lors d'une rotation de l'écran. */
@Parcelize
data class AiFailure(val reason: Reason, val detail: String?, val retryAtMillis: Long?) : Parcelable {
    constructor(e: PlateAnalysisException, now: Long = System.currentTimeMillis()) :
        this(e.reason, e.message, e.retryAfterSeconds?.let { now + it * 1_000L })
}

/** Solution proposée par le bouton principal d'une erreur. */
enum class AiFix(@StringRes val label: Int) {
    RETRY(R.string.photo_retry),
    PASTE_KEY(R.string.ai_fix_paste_key),
    OPEN_ACCOUNT(R.string.ai_fix_open_account),
    SEE_HELP(R.string.ai_fix_see_help),
    CHOOSE_MODEL(R.string.ai_fix_choose_model)
}

/** [provider] n'a pas forcément de clé, de compte ou d'aide : il reste alors à réessayer. */
fun fixFor(reason: Reason, provider: AiProvider): AiFix = when (reason) {
    Reason.INVALID_KEY -> if (provider.needsKey || provider == AiProvider.CUSTOM) AiFix.PASTE_KEY else AiFix.RETRY
    Reason.PAYMENT -> if (provider.accountUrl != null) AiFix.OPEN_ACCOUNT else AiFix.RETRY
    Reason.FORBIDDEN -> if (provider.steps.isNotEmpty()) AiFix.SEE_HELP else AiFix.RETRY
    Reason.MODEL_NOT_FOUND, Reason.REJECTED -> if (provider == AiProvider.GEMINI_NANO) AiFix.RETRY else AiFix.CHOOSE_MODEL
    else -> AiFix.RETRY
}

@StringRes
fun titleOf(reason: Reason): Int = when (reason) {
    Reason.INVALID_KEY -> R.string.ai_error_key
    Reason.PAYMENT -> R.string.ai_error_payment
    Reason.FORBIDDEN -> R.string.ai_error_forbidden
    Reason.MODEL_NOT_FOUND -> R.string.ai_error_model
    Reason.RATE_LIMIT -> R.string.ai_error_rate
    Reason.SERVICE_DOWN, Reason.BUSY -> R.string.ai_error_down
    Reason.OFFLINE -> R.string.ai_error_offline
    Reason.NETWORK -> R.string.ai_error_network
    Reason.REJECTED -> R.string.ai_error_rejected
    Reason.STORAGE -> R.string.ai_error_storage
    Reason.UPDATE_NEEDED -> R.string.ai_error_update
    Reason.NO_CONSENT -> R.string.ai_error_consent
    Reason.OTHER -> R.string.ai_error_other
}

@StringRes
private fun explanationOf(reason: Reason): Int = when (reason) {
    Reason.INVALID_KEY -> R.string.ai_error_key_info
    Reason.PAYMENT -> R.string.ai_error_payment_info
    Reason.FORBIDDEN -> R.string.ai_error_forbidden_info
    Reason.MODEL_NOT_FOUND -> R.string.ai_error_model_info
    Reason.RATE_LIMIT -> R.string.ai_error_rate_info
    Reason.SERVICE_DOWN, Reason.BUSY -> R.string.ai_error_down_info
    Reason.OFFLINE -> R.string.ai_error_offline_info
    Reason.NETWORK -> R.string.ai_error_network_info
    Reason.REJECTED -> R.string.ai_error_rejected_info
    Reason.STORAGE -> R.string.ai_error_storage_info
    Reason.UPDATE_NEEDED -> R.string.ai_error_update_info
    Reason.NO_CONSENT -> R.string.ai_error_consent_info
    Reason.OTHER -> R.string.ai_error_other_info
}

/** Dit ce qui se passe et propose une solution. Le détail technique du service ne vient qu'en complément. */
@Composable
fun AiErrorCard(failure: AiFailure, provider: AiProvider, onFix: (AiFix) -> Unit, modifier: Modifier = Modifier) {
    val fix = fixFor(failure.reason, provider)
    var now by remember(failure) { mutableLongStateOf(System.currentTimeMillis()) }
    val wait = failure.retryAtMillis?.let { ((it - now + 999) / 1_000).coerceAtLeast(0) } ?: 0
    LaunchedEffect(failure) {
        while (failure.retryAtMillis != null && now < failure.retryAtMillis) {
            delay(500)
            now = System.currentTimeMillis()
        }
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(Dimens.spaceL), verticalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
            Text(
                stringResource(titleOf(failure.reason)),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            Text(stringResource(explanationOf(failure.reason)), style = MaterialTheme.typography.bodyMedium)
            failure.detail?.let {
                val technical = failure.reason == Reason.NETWORK || failure.reason == Reason.OFFLINE
                val label = if (technical) R.string.ai_error_technical else R.string.ai_error_detail
                Text(stringResource(label, it), style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { onFix(fix) }, enabled = wait == 0L) {
                Text(if (wait > 0) stringResource(R.string.ai_retry_in, wait) else stringResource(fix.label))
            }
            if (fix != AiFix.RETRY) {
                TextButton(onClick = { onFix(AiFix.RETRY) }) { Text(stringResource(AiFix.RETRY.label)) }
            }
        }
    }
}
