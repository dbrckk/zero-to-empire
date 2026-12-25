package com.zerotoempire.game

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

internal const val PRIVACY_POLICY_VERSION = "2026-09-18"

internal val PRIVACY_POLICY_SECTIONS: List<Pair<String, String>> = listOf(
    "Overview" to
        "ZERO → EMPIRE stores game progress and preferences on your device. The game does not require a developer account and does not send gameplay telemetry to a developer analytics server.",
    "Advertising and consent" to
        "The game uses Google User Messaging Platform to request and manage advertising consent where required. Google Mobile Ads may process device, advertising, diagnostic and interaction data according to Google's terms and your consent choices. Ad requests are disabled until the consent system reports that ads may be requested. Rewarded ads are optional. Interstitial ads, when enabled, are limited to natural progression breaks and can be disabled by the lifetime remove-ads purchase.",
    "Purchases" to
        "In-app purchases are processed by Google Play Billing. ZERO → EMPIRE receives purchase product identifiers and transaction tokens needed to deliver and restore entitlements. The game does not receive your full payment card details.",
    "Local game data" to
        "Progress, settings, purchase-delivery markers and limited local growth milestones are stored on-device. Android backup or device-transfer services may copy eligible local save data according to your Android and Google account settings.",
    "Diagnostics" to
        "The current build uses local Android logging and local preferences for development and gameplay diagnostics. It does not include a third-party developer analytics SDK.",
    "Your choices" to
        "You can use the in-game privacy options when Google requires an advertising privacy choice. You can also clear the app's local data through Android settings. Removing the app may remove local data, although platform backups can persist according to your Android backup settings.",
    "Third-party services" to
        "Google Play Billing, Google Mobile Ads and Google User Messaging Platform are Google services and may process data under Google's own privacy terms. Their behavior can vary by region, consent state and service configuration.",
    "Contact and updates" to
        "This policy applies to the current ZERO → EMPIRE Android release candidate. Material changes to data handling should be reflected here before a new production release. Privacy questions can be raised through the public ZERO → EMPIRE GitHub repository issue tracker."
)

internal val PRIVACY_POLICY_SECTIONS_FR: List<Pair<String, String>> = listOf(
    "Présentation" to
        "ZERO → EMPIRE conserve la progression et les préférences sur votre appareil. Le jeu ne demande pas de compte développeur et n'envoie pas de télémétrie de partie vers un serveur d'analyse du développeur.",
    "Publicité et consentement" to
        "Le jeu utilise Google User Messaging Platform pour demander et gérer le consentement publicitaire lorsque c'est requis. Google Mobile Ads peut traiter des données d'appareil, de publicité, de diagnostic et d'interaction selon les conditions de Google et vos choix de consentement. Les demandes de publicité restent désactivées tant que le système de consentement n'indique pas que les pubs peuvent être demandées. Les pubs récompensées sont facultatives. Les interstitiels, lorsqu'ils sont activés, sont limités aux pauses naturelles de progression et peuvent être désactivés par l'achat à vie de suppression des pubs.",
    "Achats" to
        "Les achats intégrés sont traités par Google Play Billing. ZERO → EMPIRE reçoit les identifiants de produit et les jetons de transaction nécessaires pour livrer et restaurer les droits. Le jeu ne reçoit pas les détails complets de votre carte de paiement.",
    "Données locales" to
        "La progression, les réglages, les marqueurs de livraison d'achat et quelques jalons locaux sont stockés sur l'appareil. La sauvegarde Android ou le transfert d'appareil peuvent copier les données de sauvegarde locales éligibles selon vos réglages Android et Google.",
    "Diagnostics" to
        "La version actuelle utilise la journalisation Android locale et des préférences locales pour le développement et le diagnostic de jeu. Elle n'inclut pas de SDK d'analyse tiers du développeur.",
    "Vos choix" to
        "Vous pouvez utiliser les options de confidentialité du jeu lorsque Google exige un choix publicitaire. Vous pouvez aussi effacer les données locales de l'application dans les réglages Android. La suppression de l'application peut effacer les données locales, tandis que les sauvegardes de la plateforme peuvent persister selon vos réglages de sauvegarde Android.",
    "Services tiers" to
        "Google Play Billing, Google Mobile Ads et Google User Messaging Platform sont des services Google et peuvent traiter des données selon leurs propres conditions de confidentialité. Leur comportement peut varier selon la région, l'état du consentement et la configuration du service.",
    "Contact et mises à jour" to
        "Cette politique s'applique à la version candidate Android actuelle de ZERO → EMPIRE. Les changements importants de traitement des données doivent y figurer avant une nouvelle version de production. Les questions de confidentialité peuvent être posées via le suivi des tickets du dépôt GitHub public ZERO → EMPIRE."
)

@Composable
internal fun PrivacyPolicyDialog(onDismiss: () -> Unit, onDiagnostics: (() -> Unit)? = null) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.privacy_policy)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(stringResource(R.string.privacy_version, PRIVACY_POLICY_VERSION))
                val sections = if (LocalConfiguration.current.locales[0].language == "fr") {
                    PRIVACY_POLICY_SECTIONS_FR
                } else {
                    PRIVACY_POLICY_SECTIONS
                }
                sections.forEach { (heading, body) ->
                    Text("\n$heading\n$body")
                }
                if (onDiagnostics != null) {
                    TextButton(onClick = onDiagnostics) {
                        Text(stringResource(R.string.billing_diagnostics))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}
