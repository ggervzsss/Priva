package app.priva.vault

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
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

private val darkSymbols = setOf("github","apple","railway","x","render","vercel","geoapify","nbi")
// Round only full-bleed app tiles. Never mask the corners of an unframed logo.
private val tiles = setOf("google","google-auth","yahoo","linkedin","reddit","instagram","tiktok","netflix",
    "lazada","gcash","bdo","billease","bpi","cimb","maya","unionbank","globe","primewater",
    "converge","cloudinary","aws","meralco","landbank","stripe","supabase","teams","zoom","figma","netlify","docker",
    "mcdonalds","jollibee","genshin","wuthering","clash","cod","roblox","ely")
private val tileShape = RoundedCornerShape(22)
private val monograms = listOf(0xff1553c4,0xff6734b5,0xff066753,0xff9b2e50,0xffa3430b,0xff145f80,0xff293955)

@Composable fun ServiceMark(service: Service, size: Dp = 40.dp) {
    val drawable = service.artwork
    if (drawable != null) {
        // Near-black silhouettes need a light backing on a dark surface.
        val backing = when {
            dark && service.id in darkSymbols -> Modifier.background(Color.White,CircleShape).padding(size * .14f)
            service.id in tiles -> Modifier.clip(tileShape)
            else -> Modifier
        }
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
