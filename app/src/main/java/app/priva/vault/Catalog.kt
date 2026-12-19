package app.priva.vault

import app.priva.vault.ServiceCategory.*

enum class ServiceCategory(val title: String) {
    Work("Accounts & work"),
    Banking("Banking, wallets & credit"),
    Social("Social & messaging"),
    Utilities("Utilities & internet"),
    Shopping("Shopping & entertainment"),
    Education("Education"),
    Productivity("Productivity & development"),
    Food("Fast food & restaurants"),
    Government("Government & public services"),
    Games("Games"),
    Tools("Developer tools"),
    Custom("Custom")
}

// Public metadata is never copied into a saved website or used to authorize a fill.
data class Service(
    val id: String, val name: String, val category: ServiceCategory, val aliases: List<String>,
    val artwork: Int? = null, val website: String? = null
) {
    private val host = website?.substringAfter("://")?.substringBefore('/')
    val search = (listOfNotNull(name,website) + aliases).joinToString(" ").lowercase()

    fun named(query: String) = name.equals(query,true) || host.equals(query,true) || website.equals(query,true) ||
        aliases.any { it.equals(query,true) }
}

object Catalog {
    // Static resource references keep every mark in the shrunken offline APK.
    private fun service(id: String, name: String, category: ServiceCategory, artwork: Int,
                        vararg aliases: String, site: String? = null) =
        Service(id,name,category,aliases.toList(),artwork,site)

    val accounts = listOf(
        service("google","Google",Work,R.drawable.service_google,"Gmail"),
        service("microsoft","Microsoft account",Work,R.drawable.service_microsoft,"Outlook","Hotmail","Microsoft"),
        service("github","GitHub",Work,R.drawable.service_github),
        service("apple","Apple",Work,R.drawable.service_apple,"iCloud"),
        service("yahoo","Yahoo",Work,R.drawable.service_yahoo),
        service("linkedin","LinkedIn",Work,R.drawable.service_linkedin),
        service("gitlab","GitLab",Work,R.drawable.service_gitlab),

        service("facebook","Facebook",Social,R.drawable.service_facebook),
        service("reddit","Reddit",Social,R.drawable.service_reddit),
        service("x","X",Social,R.drawable.service_x,"Twitter"),
        service("tiktok","TikTok",Social,R.drawable.service_tiktok),
        service("instagram","Instagram",Social,R.drawable.service_instagram),
        service("telegram","Telegram",Social,R.drawable.service_telegram),
        service("whatsapp","WhatsApp",Social,R.drawable.service_whatsapp),
        service("messenger","Messenger",Social,R.drawable.service_messenger),
        service("discord","Discord",Social,R.drawable.service_discord),

        service("meralco","Meralco",Utilities,R.drawable.service_meralco,"My Meralco"),
        service("primewater","PrimeWater",Utilities,R.drawable.service_primewater,"Prime Water","Hiraya Water"),
        service("converge","Converge",Utilities,R.drawable.service_converge,"GoFiber"),
        service("pldt","PLDT",Utilities,R.drawable.service_pldt,"PLDT Home"),
        service("globe","Globe",Utilities,R.drawable.service_globe,"GlobeOne"),

        service("maribank","MariBank",Banking,R.drawable.service_maribank,"SeaBank"),
        service("gotyme","GoTyme Bank",Banking,R.drawable.service_gotyme,"Go Tyme"),
        service("gcash","GCash",Banking,R.drawable.service_gcash,"G Cash"),
        service("cimb","CIMB Bank PH",Banking,R.drawable.service_cimb,"CIMB Bank Philippines"),
        service("landbank","LANDBANK",Banking,R.drawable.service_landbank,"Land Bank"),
        service("billease","BillEase",Banking,R.drawable.service_billease),
        service("maya","Maya",Banking,R.drawable.service_maya,"PayMaya"),
        service("bpi","BPI",Banking,R.drawable.service_bpi,"Bank of the Philippine Islands"),
        service("bdo","BDO",Banking,R.drawable.service_bdo,"BDO Online"),
        service("unionbank","UnionBank",Banking,R.drawable.service_unionbank,"Union Bank","UnionBank Online"),

        service("shopee","Shopee",Shopping,R.drawable.service_shopee),
        service("lazada","Lazada",Shopping,R.drawable.service_lazada),
        service("netflix","Netflix",Shopping,R.drawable.service_netflix),
        service("spotify","Spotify",Shopping,R.drawable.service_spotify),

        service("classroom","Google Classroom",Education,R.drawable.service_classroom,
            "Classroom",site = "https://classroom.google.com"),
        service("pup-sis","PUP SIS",Education,R.drawable.service_pup_sis,
            "PUPSIS","Polytechnic University of the Philippines","Student Information System",
            site = "https://sis1.pup.edu.ph/student/"),
        service("teams","Microsoft Teams",Education,R.drawable.service_teams,
            "MS Teams","Teams",site = "https://teams.microsoft.com"),

        service("zoom","Zoom",Productivity,R.drawable.service_zoom,
            "Zoom Workplace","Zoom Meetings",site = "https://zoom.us/signin"),
        service("expo","Expo",Productivity,R.drawable.service_expo,
            "Expo Go","EAS",site = "https://expo.dev/login"),
        service("figma","Figma",Productivity,R.drawable.service_figma,site = "https://www.figma.com/login/"),
        service("netlify","Netlify",Productivity,R.drawable.service_netlify,site = "https://app.netlify.com/login"),
        service("docker","Docker",Productivity,R.drawable.service_docker,
            "Docker Hub","Docker Desktop",site = "https://hub.docker.com"),

        service("mcdonalds","McDonald's",Food,R.drawable.service_mcdonalds,
            "McDo","McDonalds","McDonald’s","McDelivery","McDelivery PH",site = "https://www.mcdonalds.com.ph"),
        service("jollibee","Jollibee",Food,R.drawable.service_jollibee,
            "Jollibee Philippines",site = "https://www.jollibee.com.ph"),

        service("iskolar","Iskolar ng Laguna",Government,R.drawable.service_iskolar,
            "Laguna scholarship",site = "https://iskolar.laguna.gov.ph/login"),
        service("nbi","National Bureau of Investigation",Government,R.drawable.service_nbi,
            "NBI","NBI Clearance","National Bureau of Investigation (NBI)",site = "https://clearance.nbi.gov.ph"),

        service("genshin","Genshin Impact",Games,R.drawable.service_genshin,
            site = "https://genshin.hoyoverse.com"),
        service("wuthering","Wuthering Waves",Games,R.drawable.service_wuthering,
            "WuWa",site = "https://wutheringwaves.kurogames.com"),
        service("clash","Clash of Clans",Games,R.drawable.service_clash,
            "CoC",site = "https://supercell.com/en/games/clashofclans/"),
        service("cod","Call of Duty",Games,R.drawable.service_cod,
            "COD","CODM","COD Mobile","Call of Duty: Mobile","Call of Duty: Mobile - Garena",site = "https://www.callofduty.com"),
        service("roblox","Roblox",Games,R.drawable.service_roblox,site = "https://www.roblox.com/login"),
        service("ely","Ely.by",Games,R.drawable.service_ely,"Elyby","Minecraft skins",site = "https://account.ely.by")
    )

    val developer = listOf(
        service("brevo","Brevo",Tools,R.drawable.service_brevo,"Sendinblue"),
        service("google-auth","Google Auth",Tools,R.drawable.service_google,"Google OAuth"),
        service("geoapify","Geoapify",Tools,R.drawable.service_geoapify),
        service("leaflet","Leaflet",Tools,R.drawable.service_leaflet),
        service("supabase","Supabase",Tools,R.drawable.service_supabase),
        service("render","Render",Tools,R.drawable.service_render),
        service("vercel","Vercel",Tools,R.drawable.service_vercel),
        service("tidb","TiDB Cloud",Tools,R.drawable.service_tidb),
        service("railway","Railway",Tools,R.drawable.service_railway),
        service("firebase","Firebase",Tools,R.drawable.service_firebase),
        service("cloudflare","Cloudflare",Tools,R.drawable.service_cloudflare),
        service("cloudinary","Cloudinary",Tools,R.drawable.service_cloudinary,
            "Cloudinary Console","cloudinary.com",site = "https://console.cloudinary.com/users/login"),
        service("aws","AWS",Tools,R.drawable.service_aws,"Amazon Web Services"),
        service("stripe","Stripe",Tools,R.drawable.service_stripe)
    )
    val all = (accounts + developer).associateBy { it.id }
    val providers = listOf("google","github","apple","microsoft","facebook","discord","gitlab","x").map(all::getValue)
    fun custom(name: String) = Service("custom", name, Custom, emptyList())
}
