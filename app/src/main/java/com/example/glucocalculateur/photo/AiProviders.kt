package com.example.glucocalculateur.photo

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.glucocalculateur.BuildConfig
import com.example.glucocalculateur.R

/**
 * Fiches des services proposés, dans l'ordre d'affichage. Ajouter un service revient à ajouter une fiche :
 * tous acceptent le format « chat completions » d'OpenAI, sauf Claude (voir [AiClient]) et Gemini Nano (voir [GeminiNano]).
 *
 * Les noms servent de clés d'enregistrement : ne pas les modifier.
 * Les informations ont été relues le [CHECKED_ON] dans la documentation de chaque service.
 */
enum class AiProvider(
    val label: String?,
    @StringRes val country: Int?,
    val group: Group,
    val level: Level = Level.ADVANCED,
    val baseUrl: String = "",
    /** Vide si aucun modèle lisant les images n'est confirmé : l'application le cherche alors dans la liste du service. */
    val defaultModel: String = "",
    @StringRes val cost: Int = R.string.ai_cost_paid,
    @StringRes val privacy: Int = R.string.ai_privacy_custom,
    /** Page sur les données envoyées par l'API, de préférence à la politique générale du site. */
    val privacyUrl: String? = null,
    /** Page où l'utilisateur gère son compte, ses crédits et ses clés. */
    val accountUrl: String? = null,
    val steps: List<AiGuideStep> = emptyList()
) {
    /** Essai sans clé : la requête part sans en-tête d'autorisation. */
    OVHCLOUD_FREE(
        "OVHcloud", R.string.ai_country_france, Group.TRIAL, Level.EASY,
        "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1", "Qwen3.5-397B-A17B",
        R.string.ai_cost_ovh_free, R.string.ai_privacy_ovh,
        "https://www.ovhcloud.com/fr/terms-and-conditions/privacy-policy/"
    ),
    MISTRAL(
        "Mistral AI", R.string.ai_country_france, Group.GUIDED, Level.MEDIUM,
        "https://api.mistral.ai/v1", "mistral-large-4-0",
        R.string.ai_cost_mistral, R.string.ai_privacy_mistral,
        "https://legal.mistral.ai/terms/privacy-policy", MISTRAL_BILLING_URL,
        listOf(
            AiGuideStep(R.string.ai_step_account_title, R.string.ai_step_mistral_account, MISTRAL_BILLING_URL),
            AiGuideStep(
                R.string.ai_step_protect_title, R.string.ai_step_mistral_privacy,
                "https://help.mistral.ai/en/articles/455207-can-i-opt-out-of-my-input-or-output-data-being-used-for-training"
            ),
            AiGuideStep(
                R.string.ai_step_key_title, R.string.ai_step_mistral_key,
                "https://console.mistral.ai/home?profile_dialog=api-keys"
            )
        )
    ),
    BERGET(
        "Berget AI", R.string.ai_country_sweden, Group.GUIDED, Level.EASY,
        "https://api.berget.ai/v1", "google/gemma-4-31B-it",
        R.string.ai_cost_berget, R.string.ai_privacy_berget,
        "https://berget.ai/en/privacy", "https://console.berget.ai/",
        listOf(
            AiGuideStep(R.string.ai_step_account_title, R.string.ai_step_berget_account, "https://berget.ai/signup"),
            AiGuideStep(R.string.ai_step_key_title, R.string.ai_step_berget_key, "https://console.berget.ai/")
        )
    ),
    INFOMANIAK(
        "Infomaniak", R.string.ai_country_switzerland, Group.GUIDED, Level.MEDIUM,
        "https://api.infomaniak.com/2/ai/$PRODUCT_ID/openai/v1", "mistralai/Mistral-Small-4-119B-2603",
        R.string.ai_cost_infomaniak, R.string.ai_privacy_infomaniak,
        "https://infomaniak.com/fr/cgv/politique-de-confidentialite", INFOMANIAK_PRODUCT_URL,
        listOf(
            AiGuideStep(
                R.string.ai_step_account_title, R.string.ai_step_infomaniak_account,
                "https://shop.infomaniak.com/order2/ai-tools"
            ),
            AiGuideStep(
                R.string.ai_step_key_title, R.string.ai_step_infomaniak_key,
                "https://manager.infomaniak.com/v3/ng/profile/user/token/list"
            )
        )
    ),
    LUMO(
        "Lumo (Proton)", R.string.ai_country_switzerland_eu, Group.GUIDED, Level.MEDIUM,
        "https://lumo-api.proton.me/v1", "lumo-lite",
        R.string.ai_cost_lumo, R.string.ai_privacy_lumo,
        "https://proton.me/lumo/privacy-policy", LUMO_API_URL,
        listOf(AiGuideStep(R.string.ai_step_key_title, R.string.ai_step_lumo_key, LUMO_API_URL))
    ),
    SCALEWAY(
        "Scaleway", R.string.ai_country_france, Group.ADVANCED, Level.ADVANCED,
        "https://api.scaleway.ai/v1", "mistral-small-3.2-24b-instruct-2506",
        R.string.ai_cost_scaleway, R.string.ai_privacy_scaleway,
        "https://www.scaleway.com/en/docs/generative-apis/reference-content/data-privacy/", "https://console.scaleway.com/",
        listOf(AiGuideStep(R.string.ai_step_key_title, R.string.ai_step_scaleway_key, "https://console.scaleway.com/"))
    ),
    OVHCLOUD(
        "OVHcloud", R.string.ai_country_france, Group.ADVANCED, Level.ADVANCED,
        "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1", "Qwen3.5-397B-A17B",
        R.string.ai_cost_ovh, R.string.ai_privacy_ovh,
        "https://www.ovhcloud.com/fr/terms-and-conditions/privacy-policy/", "https://console.eu.ovhcloud.com/",
        listOf(AiGuideStep(R.string.ai_step_key_title, R.string.ai_step_ovh_key, "https://console.eu.ovhcloud.com/"))
    ),
    IONOS(
        "IONOS", R.string.ai_country_germany, Group.ADVANCED, Level.ADVANCED,
        "https://openai.inference.de-txl.ionos.com/v1", "mistralai/Mistral-Small-24B-Instruct",
        R.string.ai_cost_usage, R.string.ai_privacy_ionos,
        "https://docs.ionos.com/cloud/ai/ai-model-hub/governance-and-compliance/data-handling", IONOS_GUIDE_URL,
        listOf(AiGuideStep(R.string.ai_step_key_title, R.string.ai_step_ionos_key, IONOS_GUIDE_URL))
    ),

    /** Adresse saisie par l'utilisateur : IA autohébergée ou autre service compatible. */
    CUSTOM(null, null, Group.ADVANCED),

    /** Proposé uniquement si le téléphone possède le service système d'Android. */
    GEMINI_NANO("Gemini Nano", null, Group.ON_DEVICE, cost = R.string.ai_cost_free, privacy = R.string.ai_privacy_nano),
    GEMINI(
        "Google Gemini", R.string.ai_country_usa, Group.OUTSIDE_EUROPE, Level.ADVANCED,
        "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-3.1-flash-lite",
        R.string.ai_cost_gemini, R.string.ai_privacy_gemini,
        "https://ai.google.dev/gemini-api/terms", "https://aistudio.google.com/billing",
        listOf(
            AiGuideStep(R.string.ai_step_key_title, R.string.ai_step_gemini_key, "https://aistudio.google.com/apikey"),
            AiGuideStep(R.string.ai_step_credit_title, R.string.ai_step_gemini_credit, "https://aistudio.google.com/billing")
        )
    ),
    OPENAI(
        "OpenAI", R.string.ai_country_usa, Group.OUTSIDE_EUROPE, Level.ADVANCED,
        "https://api.openai.com/v1", "gpt-5.4-mini",
        R.string.ai_cost_openai, R.string.ai_privacy_openai,
        "https://developers.openai.com/api/docs/guides/your-data", "https://platform.openai.com/api-keys",
        listOf(AiGuideStep(R.string.ai_step_key_title, R.string.ai_step_openai_key, "https://platform.openai.com/api-keys"))
    ),
    CLAUDE(
        "Claude", R.string.ai_country_usa, Group.OUTSIDE_EUROPE, Level.ADVANCED,
        "https://api.anthropic.com/v1", "claude-opus-5-6",
        R.string.ai_cost_claude, R.string.ai_privacy_claude,
        "https://privacy.claude.com/en/articles/7996868-is-my-data-used-for-model-training", CLAUDE_BILLING_URL,
        listOf(
            AiGuideStep(R.string.ai_step_credit_title, R.string.ai_step_claude_credit, CLAUDE_BILLING_URL),
            AiGuideStep(R.string.ai_step_key_title, R.string.ai_step_claude_key, "https://platform.claude.com/keys/api-keys")
        )
    );

    enum class Group { TRIAL, GUIDED, ADVANCED, ON_DEVICE, OUTSIDE_EUROPE }

    enum class Level(@StringRes val label: Int) {
        EASY(R.string.ai_level_easy), MEDIUM(R.string.ai_level_medium), ADVANCED(R.string.ai_level_advanced)
    }

    /** Faux pour un service retiré à la compilation (options `ovhSansCle` et `lumo` de `gradle.properties`). */
    val enabled: Boolean
        get() = when (this) {
            OVHCLOUD_FREE -> BuildConfig.OVH_SANS_CLE
            LUMO -> BuildConfig.LUMO
            else -> true
        }

    val needsKey: Boolean get() = this != OVHCLOUD_FREE && this != CUSTOM && this != GEMINI_NANO

    /** L'adresse du service contient un numéro propre à l'utilisateur. */
    val needsProductId: Boolean get() = PRODUCT_ID in baseUrl

    /** Adresse complète, ou `null` si [productId] n'est pas un numéro. */
    fun urlFor(productId: String): String? =
        productId.trim().takeIf { id -> id.isNotEmpty() && id.all { it in '0'..'9' } }?.let { baseUrl.replace(PRODUCT_ID, it) }

    companion object {
        const val CHECKED_ON = "2026-12-26"

        fun inGroup(group: Group): List<AiProvider> = entries.filter { it.group == group && it.enabled }
    }
}

/** Étape d'aide avant de coller la clé. [capture] : illustration à ajouter (voir `docs/captures-ia.md`). */
data class AiGuideStep(
    @StringRes val title: Int,
    @StringRes val text: Int,
    val url: String,
    @DrawableRes val capture: Int? = null
)

private const val PRODUCT_ID = "{product_id}"
private const val MISTRAL_BILLING_URL = "https://admin.mistral.ai/organization/billing"
private const val CLAUDE_BILLING_URL = "https://platform.claude.com/spending/billing"
private const val LUMO_API_URL = "https://lumo.proton.me/docs/api"
private const val INFOMANIAK_PRODUCT_URL = "https://manager.infomaniak.com/v3/ng/products/cloud/ai-tools"
private const val IONOS_GUIDE_URL = "https://docs.ionos.com/cloud/ai/ai-model-hub/dcd-how-tos/get-started"
