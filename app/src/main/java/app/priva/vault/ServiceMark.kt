package app.priva.vault

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Keep resource references static so release shrinking retains the offline artwork.
internal val Service.artwork: Int? get() = when (id) {
    "github" -> R.drawable.service_github
    "apple" -> R.drawable.service_apple
    "facebook" -> R.drawable.service_facebook
    "whatsapp" -> R.drawable.service_whatsapp
    "telegram" -> R.drawable.service_telegram
    "discord" -> R.drawable.service_discord
    "instagram" -> R.drawable.service_instagram
    "tiktok" -> R.drawable.service_tiktok
    "x" -> R.drawable.service_x
    "messenger" -> R.drawable.service_messenger
    "reddit" -> R.drawable.service_reddit
    "gitlab" -> R.drawable.service_gitlab
    "spotify" -> R.drawable.service_spotify
    "netflix" -> R.drawable.service_netflix
    "shopee" -> R.drawable.service_shopee
    "brevo" -> R.drawable.service_brevo
    "supabase" -> R.drawable.service_supabase
    "vercel" -> R.drawable.service_vercel
    "render" -> R.drawable.service_render
    "railway" -> R.drawable.service_railway
    "stripe" -> R.drawable.service_stripe
    "leaflet" -> R.drawable.service_leaflet
    "cloudflare" -> R.drawable.service_cloudflare
    "firebase" -> R.drawable.service_firebase
    "tidb" -> R.drawable.service_tidb
    "google" -> R.drawable.service_google
    "microsoft" -> R.drawable.service_microsoft
    "gcash" -> R.drawable.service_gcash
    "meralco" -> R.drawable.service_meralco
    "geoapify" -> R.drawable.service_geoapify
    "lazada" -> R.drawable.service_lazada
    "primewater" -> R.drawable.service_primewater
    "pldt" -> R.drawable.service_pldt
    "globe" -> R.drawable.service_globe
    "landbank" -> R.drawable.service_landbank
    "converge" -> R.drawable.service_converge
    "linkedin" -> R.drawable.service_linkedin
    "yahoo" -> R.drawable.service_yahoo
    "gotyme" -> R.drawable.service_gotyme
    "unionbank" -> R.drawable.service_unionbank
    "bpi" -> R.drawable.service_bpi
    "bdo" -> R.drawable.service_bdo
    "maribank" -> R.drawable.service_maribank
    "cimb" -> R.drawable.service_cimb
    "billease" -> R.drawable.service_billease
    "maya" -> R.drawable.service_maya
    "aws" -> R.drawable.service_aws
    "google-auth" -> R.drawable.service_google
    else -> null
}

private val darkSymbols = setOf("github","apple","railway","x","tiktok","render","vercel")
private val monograms = listOf(0xff1553c4,0xff6734b5,0xff066753,0xff9b2e50,0xffa3430b,0xff145f80,0xff293955)

@Composable fun ServiceMark(service: Service, size: Dp = 40.dp) {
    val drawable = service.artwork
    if (drawable != null) {
        // Near-black silhouettes need a light backing on a dark surface.
        val inset = dark && service.id in darkSymbols
        val backing = if (inset) Modifier.background(Color.White,CircleShape).padding(size * .14f) else Modifier
        Image(painterResource(drawable),null,Modifier.size(size).then(backing))
        return
    }
    val name = service.name.trim().ifEmpty { "?" }
    val mark = name.take(Character.charCount(name.codePointAt(0))).uppercase()
    val bg = monograms[Math.floorMod(name.hashCode(),monograms.size)]
    val scale = if (mark.length == 1) .53f else .41f
    Box(Modifier.size(size).background(Color(bg),CircleShape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center) {
        Text(mark,color = Color.White,style = type.titleLarge.copy(fontSize = with(LocalDensity.current) { (size*scale).toSp() },
            lineHeight = with(LocalDensity.current) { (size*.7f).toSp() }),maxLines = 1)
    }
}

@Composable internal fun ServiceMedallion(service: Service, size: Dp) {
    Box(Modifier.size(size).raised(CircleShape,3).background(colors.surface,CircleShape),
        contentAlignment = Alignment.Center) {
        ServiceMark(service,size * .66f)
    }
}
