package app.priva.vault

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.priva.vault.icons.Key

// Suggestions only. Destination.accepts never consults this table.
internal val loginSuggestions = mapOf(
    "google" to "https://accounts.google.com",
    "microsoft" to "https://login.live.com",
    "github" to "https://github.com/login",
    "gitlab" to "https://gitlab.com/users/sign_in",
    "facebook" to "https://www.facebook.com/login/",
    "discord" to "https://discord.com/login",
    "reddit" to "https://www.reddit.com/login/",
    "netflix" to "https://www.netflix.com/login",
    "spotify" to "https://accounts.spotify.com/en/login",
    "render" to "https://dashboard.render.com/login",
    "vercel" to "https://vercel.com/login",
    "supabase" to "https://supabase.com/dashboard/sign-in"
) + listOf("pup-sis","zoom","expo","figma","netlify","iskolar","nbi","roblox","ely","cloudinary").associateWith {
    requireNotNull(Catalog.all.getValue(it).website)
}

@Composable internal fun AccountDetails(
    draft: Record, check: Boolean, pickApp: () -> Unit, update: (Record) -> Unit
) {
    val password = draft.signIn == SignIn.Password
    Heading(if (password) "Autofill" else "Additional details")
    Field("Website (optional)",draft.website.orEmpty(),placeholder = "https://example.com",
        issue = if (check && draft.website?.validText(512) == false) "Use up to 512 characters." else null) {
        update(draft.copy(website = it.ifEmpty { null }))
    }
    val suggestion = loginSuggestions[draft.serviceId]
    if (draft.website == null && (!password || suggestion == null)) {
        draft.service.website?.let { site ->
            Gap(6)
            Note("Service website · $site")
        }
    }
    if (password) {
        Gap(6)
        val origin = httpsOrigin(draft.website)
        when {
            origin != null -> Note("Priva can offer this password on any page at $origin in Chrome.")
            draft.website != null -> Note("For reference only. For Autofill, enter the full HTTPS sign-in address.")
            else -> {
                Note("For Chrome, enter the exact HTTPS address where you sign in.")
                if (suggestion != null) {
                    TextButton(onClick = { update(draft.copy(website = suggestion)) }) {
                        Text("Use $suggestion")
                    }
                }
            }
        }
        Gap()
        if (draft.appPin == null) Panel {
            Option(Icons.Outlined.Key,"Link an app","Choose an installed app for Autofill",pickApp)
        } else LinkedApp(draft.appPin) { update(draft.copy(appPin = null)) }
        Heading("Additional details")
    } else {
        Gap(6)
        Note("This website is for reference only. Autofill requires a saved password.")
        Gap(12)
    }
    Field("Notes (optional)",draft.notes.orEmpty(),single = false,placeholder = "Details to remember",
        issue = if (check && draft.notes?.validText(2000) == false) "Use up to 2,000 characters." else null) {
        update(draft.copy(notes = it.ifEmpty { null }))
    }
    Gap(6)
    Note("Priva never fills in your notes.")
}
