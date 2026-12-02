package com.example.core.activation

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

/**
 * Configuration centralisée des coordonnées du propriétaire / développeur unique
 * pour TANGARY GESTION.PRO.
 */
object OwnerContactConfig {
    const val APP_DISPLAY_NAME = "TANGARY GESTION.PRO"
    const val DEVELOPER_NAME = "HERILANTO TIANA RAKOTONDRAY"
    const val MOBILE_DISPLAY = "0341922397"
    const val WHATSAPP_E164_DIGITS = "261341922397"
    const val WHATSAPP_E164_DISPLAY = "+261341922397"
    const val EMAIL_ADDRESS = "rakotondrazayherilanto@gmail.com"
    const val FACEBOOK_DISPLAY_NAME = "Herilanto Tiana Rakotondrazay"
    const val FACEBOOK_SEARCH_URL =
        "https://www.facebook.com/search/top?q=Herilanto%20Tiana%20Rakotondrazay"

    fun buildActivationRequestMessage(
        installId: String,
        deviceFingerprint: String,
        appId: String
    ): String {
        return buildString {
            appendLine("Demande d'activation - $APP_DISPLAY_NAME")
            appendLine("Application : $appId")
            appendLine("ID d'installation : $installId")
            appendLine("Empreinte téléphone : $deviceFingerprint")
            append("Merci de me transmettre ma clé d'activation permanente.")
        }
    }

    fun buildWhatsAppIntent(prefilledMessage: String? = null): Intent {
        val url = if (prefilledMessage.isNullOrBlank()) {
            "https://wa.me/$WHATSAPP_E164_DIGITS"
        } else {
            val encoded = URLEncoder.encode(prefilledMessage, "UTF-8")
            "https://wa.me/$WHATSAPP_E164_DIGITS?text=$encoded"
        }
        return Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }

    fun buildSmsIntent(message: String): Intent {
        return Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$MOBILE_DISPLAY")).apply {
            putExtra("sms_body", message)
        }
    }

    fun buildDialIntent(): Intent {
        return Intent(Intent.ACTION_DIAL, Uri.parse("tel:$MOBILE_DISPLAY"))
    }

    fun buildEmailIntent(subject: String, body: String = ""): Intent {
        return Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$EMAIL_ADDRESS")).apply {
            putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, body)
            }
        }
    }

    fun buildFacebookSearchIntent(): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse(FACEBOOK_SEARCH_URL))
    }

    fun buildShareTextIntent(context: Context, text: String, chooserTitle: String): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "$APP_DISPLAY_NAME - Activation")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return Intent.createChooser(sendIntent, chooserTitle)
    }
}
