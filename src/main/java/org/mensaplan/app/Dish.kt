package org.mensaplan.app

import java.text.Normalizer

private val marker = Regex("""(?:«|<<)\s*([VGRSF](?:\s*[,/+]\s*[VGRSF])*)\s*(?:»|>>)""")
internal enum class MenuLabel(val code: Char, val title: String, val drawable: Int) {
    VEGETARIAN('V', "Vegetarisch", R.drawable.menu_sprout),
    POULTRY('G', "Geflügel", R.drawable.menu_chicken),
    BEEF('R', "Rind", R.drawable.menu_cow),
    PORK('S', "Schwein", R.drawable.menu_pig),
    FISH('F', "Fisch", R.drawable.menu_fish)
}

private val labels = MenuLabel.entries.associateBy { it.code }

internal val Meal.menuLabels: List<MenuLabel> get() {
    val codes = marker.findAll(title).flatMap { it.groupValues[1].asSequence() }.toMutableSet()
    // A vegetarian side does not make the entire meal vegetarian.
    if (codes.any { it in "GRSF" }) codes.remove('V')
    return codes.mapNotNull(labels::get)
}

private val Meal.originalDisplay get() = marker.replace(title, "").trim().replace(Regex(""" +,"""), ",").replace(Regex(""" {2,}"""), " ").replaceFirst(Regex(",\\s*"), ",\n")
private val toppingLabel = Regex("""(?i)\b(?:tages)?topping\b[\s,:;]*(?:heute\b[\s,:;]*)?""")
val Meal.display: String get() {
    val text = originalDisplay
    val label = toppingLabel.find(text) ?: return text
    val main = text.take(label.range.first).trimEnd { it.isWhitespace() || it in ",;:.-" }
    val extra = text.substring(label.range.last + 1).replace(",\n", ", ").trimStart('+', ' ')
    return when {
        main.isEmpty() -> extra.ifEmpty { text }
        extra.isEmpty() -> main
        else -> "$main\n+ $extra"
    }
}
val Meal.key get() = Normalizer.normalize(originalDisplay.substringBefore('\n').lowercase(), Normalizer.Form.NFC)
    .replace("ß", "ss").replace(Regex("[^\\p{L}\\p{N}_]+"), " ").trim()

// Match the end of German compounds (Fischburger), but not prefixes (Fischburgersalat).
private fun ending(pattern: String) = Regex("""(?:$pattern)\b""")

// Dish names take precedence over individual ingredients. Check the finished dish
// before its filling or base, e.g. Tortellinisuppe, Gnocchi-Auflauf, Falafel-Wrap.
private val dishes = listOf(
    "fruit" to ending("(?:obst|frucht|früchte)(?:salat|bowl|teller|becher)|melone"),
    "salad" to ending("salat(?:teller|bar|buffet|schale|bowl|e|platte)?|bowls?"),
    "cream_soup" to ending("(?:creme|rahm|kürbis|kürbiskokos|tomaten)suppen?"),
    "noodle_soup" to ending("""(?:nudel|hühner|tortellini|maultaschen)(?:suppen?|suppentopf)|ramen|\bpho"""),
    "stew" to ending("eintöpfe|eintopf|suppentopf"),
    "gratin" to ending("aufläufe|auflauf|gratins?|quiches?|moussaka"),
    "pizza" to ending("pizza|pizzen|pizzabrötchen|pizzaschnecken?|flammkuchen"),
    "wrap" to ending("wraps?|burritos?|dürüm|enchiladas?"),
    "gyros" to ending("""gyros(?:(?:reis)?pfanne)?|dönerpfanne|döner\s+art"""),
    "falafel" to ending("falafeln?|döner|kebab|kebap|pitas?"),
    "nuggets" to ending("nuggets?"),
    "patties" to ending("frikadellen?|bratlinge?|bouletten?|buletten?|fleischpflanzerln?|fleischküchle|fleischküchla|fleischküchel|fleischlaberl|hacksteaks?|frikandellen?"),
    "roast" to ending("(?<!ge)braten|bratenscheiben?|bratenstücke?"),
    "skewer" to ending("(?:fleisch|grill|hähnchen|hühner|puten|rinder|schweine|schaschlik|souvlaki)spiess(?:en?)?|schaschlik|souvlaki"),
    "balls" to ending("hackbällchen|fleischbällchen|klops(?:en?)?|köttbullar"),
    "fricassee" to ending("frikassee?"),
    "goulash" to ending("go?ulasch(?:topf)?|fleischragout"),
    "cevapcici" to ending("[cćč]evap[cč]i[cć]i"),
    "germknoedel" to ending("germknödeln?|dampfnudeln?|hefekl(?:oss|össen?)"),
    "lasagna" to ending("lasagn[ae]"),
    "gnocchi" to ending("gnocchi(?:pfanne)?"),
    "tortellini" to ending("tortell[io]ni"),
    "maultaschen" to ending("maultaschen?|ravioli|schlutzkrapfen|teigtaschen?|dumplings?|pelmeni|pierogi|gyoza"),
    "spaetzle" to ending("spätzl[ei]|käs+patzen"),
    "bolognese" to ending("bolognese"),
    "mac_cheese" to ending("""mac\s*(?:&|and|und)\s*cheese|käsenudeln?|käsemakk?aroni|carbonara"""),
    "strips" to ending("geschnetzelte[srm]?|bruststreifen|fleischstreifen|hähnchenstreifen|putenstreifen|stroganoff"),
    "cutlet" to ending("""schnitzeln?|cordon\s*bleu"""),
    "sticks" to ending("fischstäbchen|fischsticks?|fischstäbe"),
    "fish_fillet" to ending("backfisch|pannfisch|(?:fisch|lachs)ragout|(?:fisch|lachs|schollen|forellen|pangasius|kabeljau|zander|tilapia|rotbarsch)filets?|schlemmerfilets?"),
    "burger" to ending("burgers?"),
    "chicken_breast" to ending("(?:hähnchen|hühner|puten|geflügel|enten)brust(?:filets?)?|(?:hähnchen|puten)filets?|putensteaks?"),
    "drumstick" to ending("""drumsticks?|(?:hähnchen|hühner|geflügel|enten|puten)(?:keulen?|schenkel)|chicken\s*wings"""),
    "sausage" to ending("curryw(?:urst|ürste|ürstchen)"),
    "hotdog" to ending("""hot\s*dogs?|würstchen\s+im\s+schlafrock"""),
    "bratwurst" to ending("(?:brat|bock)w(?:urst|ürste|ürstchen)|wienerle"),
    "chili" to ending("chili"),
    "curry" to ending("""curry(?:s|gericht|pfanne|topf)?|\bdh?al"""),
    "stuffed_pepper" to ending("""gefüllte[rns]?\s+(?:paprika(?:schoten?)?|auberginen?|zucchini)"""),
    "baked_potato" to ending("(?:ofen|folien|back)kartoffeln?"),
    "fries" to ending("""pommes(?:\s*frites)?|potato\s*wedges|kartoffelecken|wedges"""),
    "quarkkeulchen" to ending("""quark\s*(?:k[äe]ulchen|küchlein|bällchen)"""),
    "fried_potatoes" to ending("bratkartoffeln?|röstkartoffeln?|kartoffelgröstl"),
    "kaiserschmarrn" to ending("kaiserschmarrn?"),
    "waffle" to ending("waffeln?"),
    "pancake" to ending("pfannkuchen|eierkuchen|crepes?|pancakes?|plinsen?|palatschinken"),
    "rice_pudding" to ending("milchreis|griess?(?:brei|flammeri|pudding)|porridge|haferbrei"),
    "veggie_pan" to ending("""(?:gemüse|reis|asia|china|tofu|hirten|schupfnudel|bauern)pfannen?|\bwok|wokgemüse|ofengemüse|ratatouille"""),
    "fritters" to ending("puffer|röstis?|reibekuchen|reiberdatschi|reiberdatsche|reibeplätzchen|rievkooche|reibeküchlein|baggers"),
    "dumplings" to ending("knödeln?|klössen?|kloss"),
    "mash" to ending("""kartoffelbrei|kartoffelpüree|kartoffelstampf|stampfkartoffeln?"""),
    "cake" to ending("strudel|kuchen|torten?|tarte"),
    "pudding" to ending("pudding|flammeri"),
    "yogurt" to ending("jogh?urt|quarkspeise|quarkcreme|früchtequark|fruchtquark|süssquark|skyr"),
)

private val pasta = ending("nudeln?|nudel(?:pfanne|gericht)|pasta|spaghetti|spagetti|makk?aroni|tagliatelle|penne|fuss?ill?i|farfalle|rigatoni|linguine|cannelloni|hörnchen|spirelli")
private val creamSauce = ending("(?:käse|sahne|rahm)(?:sosse|sauce)|käsesahne|carbonara")
private val pesto = ending("pesto|pestosauce|pestososse|pestonudeln?|pestopasta")
private val redPesto = ending("""tomatenpesto|rotes?\s+pesto|pesto\s+rosso""")
private val tomatoSauce = ending("tomaten(?:sosse|sauce)")
private val bolognese = ending("bolognese")
private val potato = ending("""\b(?:pell|salz)?kartoffeln?""")
private val quark = ending("""\b(?:kräuter(?:gurken)?|gurken|schnittlauch|frühlings)?quark""")
private val spinach = ending("spinat")
private val egg = ending("""\bei(?:er)?|spiegelei(?:er)?|rührei(?:er)?""")
private val pepper = ending("paprika(?:schoten?)?")
private val filled = ending("gefüllt|füllung")
private val rice = ending("""\breis|langkornreis|basmatireis|naturreis|vollkornreis|wildreis|jasminreis""")
private val friedRice = ending("""gebratene[rns]?\s+reis""")
private val soup = ending("suppen?")
private val noodles = ending("nudeln")

// Only look beyond the main dish for combinations that describe a specific illustration.
private fun combination(main: String, name: String): String? = when {
    pasta.containsMatchIn(main) -> when {
        bolognese.containsMatchIn(name) -> "bolognese"
        pesto.containsMatchIn(name) && !redPesto.containsMatchIn(name) -> "pesto"
        creamSauce.containsMatchIn(name) -> "mac_cheese"
        else -> "pasta_tomato"
    }
    pesto.containsMatchIn(main) && !redPesto.containsMatchIn(main) -> "pesto"
    tomatoSauce.containsMatchIn(main) && pasta.containsMatchIn(name) -> "pasta_tomato"
    soup.containsMatchIn(main) && noodles.containsMatchIn(name) -> "noodle_soup"
    potato.containsMatchIn(main) && quark.containsMatchIn(name) ||
        quark.containsMatchIn(main) && potato.containsMatchIn(name) -> "quark"
    spinach.containsMatchIn(main) && egg.containsMatchIn(name) ||
        egg.containsMatchIn(main) && spinach.containsMatchIn(name) -> "spinach_egg"
    pepper.containsMatchIn(main) && filled.containsMatchIn(name) -> "stuffed_pepper"
    friedRice.containsMatchIn(main) -> "veggie_pan"
    else -> null
}

private val foods = listOf(
    "🍠" to ending("süsskartoffel(?:n|würfel)?"),
    "🌮" to ending("tacos?|quesadillas?"),
    "🥪" to ending("sandwich(?:es)?|baguettes?|toast|panini"),
    "🥨" to ending("breze(?:l|ln|n)?|laugenstangen?"),
    "🥐" to ending("croissants?"),
    "🍣" to ending("sushi|maki"),
    "stew" to ending("ragout|suppen?"),
    "rice" to ending("risotto|paella|reisgericht"),
    "yogurt" to ending("quark"),
    "pudding" to ending("dessert"),
    "fried_egg" to ending("spiegelei(?:er)?|setzei(?:er)?"),
    "rice_pudding" to ending("müsli"),
    "egg" to ending("""rührei|omelett[e]?|bauernfrühstück|frittata|\bei|eier|senfei|solei|shakshuka"""),
    "🍄" to ending("champignons?|pilzpfanne"),
    "bratwurst" to ending("wurst|würstchen|würste|wiener"),
    "🍤" to ending("garnelen?|shrimps?|scampi"),
    "fish_fillet" to ending("fisch|lachs|forelle|scholle|pangasius|kabeljau|matjes|hering|zander|thunfisch"),
    "🥩" to ending("rind|beef|steaks?|hackfleisch|fleischkäse|leberkäse|kass[e]?ler|koteletts?|rippchen|rouladen?|speck|bacon"),
    "🥔" to ending("""kartoffeln?|kroketten?|\bpüree"""),
    "rice" to rice,
    "🧀" to ending("käse|mozzarella|feta|halloumi|camembert"),
    "vegetables" to ending("""gemüseteller|gemüsespiess(?:en?)?|gemüseplatte|spinat|brokkoli|broccoli|blumenkohl|gemüse|grünkohl|wirsing|rotkohl|sauerkraut|erbsen(?:püree)?|maiskolben|\bmais|auberginen?|paprika(?:schoten?)?|peperoni|linsen|bohnen|tomaten?"""),
    "🥕" to ending("möhren?|karotten?"),
    "🥯" to ending("bagels?"),
    "🥖" to ending("fladenbrot|naan(?:brot)?|brot|brötchen"),
    "drumstick" to Regex("""hähnchen|hühnchen|huhn|hühner|geflügel|\bpute|chicken"""),
    "🥩" to Regex("schwein|fleisch|hackbraten"),
    "🥔" to Regex("kartoffel"),
    "🥦" to ending("""\b(?:vegetarisch|vegan)(?:e[rsnm]?)?"""),
)

val illustrations = mapOf(
    "cutlet" to (R.drawable.dish_cutlet to "Schnitzel"),
    "nuggets" to (R.drawable.dish_nuggets to "Nuggets"),
    "chicken_breast" to (R.drawable.dish_chicken_breast to "Hähnchenbrust"),
    "drumstick" to (R.drawable.dish_drumstick to "Hähnchenkeule"),
    "roast" to (R.drawable.dish_roast to "Braten"),
    "strips" to (R.drawable.dish_strips to "Geschnetzeltes"),
    "fricassee" to (R.drawable.dish_fricassee to "Frikassee"),
    "goulash" to (R.drawable.dish_goulash to "Gulasch"),
    "patties" to (R.drawable.dish_patties to "Frikadelle"),
    "balls" to (R.drawable.dish_balls to "Klopse"),
    "cevapcici" to (R.drawable.dish_cevapcici to "Ćevapčići"),
    "skewer" to (R.drawable.dish_skewer to "Fleischspieß"),
    "gyros" to (R.drawable.dish_gyros to "Gyros"),
    "bratwurst" to (R.drawable.dish_bratwurst to "Bratwurst"),
    "sticks" to (R.drawable.dish_sticks to "Fischstäbchen"),
    "fish_fillet" to (R.drawable.dish_fish_fillet to "Backfisch"),
    "pasta_tomato" to (R.drawable.dish_pasta_tomato to "Tomatenpasta"),
    "bolognese" to (R.drawable.dish_bolognese to "Bolognese"),
    "pesto" to (R.drawable.dish_pesto to "Pasta mit grünem Pesto"),
    "mac_cheese" to (R.drawable.dish_mac_cheese to "Käsenudeln"),
    "spaetzle" to (R.drawable.dish_spaetzle to "Spätzle"),
    "gnocchi" to (R.drawable.dish_gnocchi to "Gnocchi"),
    "tortellini" to (R.drawable.dish_tortellini to "Tortellini"),
    "maultaschen" to (R.drawable.dish_maultaschen to "Maultaschen"),
    "lasagna" to (R.drawable.dish_lasagna to "Lasagne"),
    "gratin" to (R.drawable.dish_gratin to "Auflauf"),
    "veggie_pan" to (R.drawable.dish_veggie_pan to "Gemüsepfanne"),
    "stuffed_pepper" to (R.drawable.dish_stuffed_pepper to "Gefüllte Paprika"),
    "salad" to (R.drawable.dish_salad to "Salat-Bowl"),
    "vegetables" to (R.drawable.dish_vegetables to "Gemüseteller"),
    "spinach_egg" to (R.drawable.dish_spinach_egg to "Spinat mit Ei"),
    "egg" to (R.drawable.dish_egg to "Rührei"),
    "fried_egg" to (R.drawable.dish_fried_egg to "Spiegelei"),
    "stew" to (R.drawable.dish_stew to "Eintopf"),
    "cream_soup" to (R.drawable.dish_cream_soup to "Cremesuppe"),
    "noodle_soup" to (R.drawable.dish_noodle_soup to "Nudelsuppe"),
    "chili" to (R.drawable.dish_chili to "Chili"),
    "rice" to (R.drawable.dish_rice to "Reis"),
    "curry" to (R.drawable.dish_curry to "Curry"),
    "fried_potatoes" to (R.drawable.dish_fried_potatoes to "Bratkartoffeln"),
    "fries" to (R.drawable.dish_fries to "Pommes"),
    "fritters" to (R.drawable.dish_fritters to "Puffer"),
    "mash" to (R.drawable.dish_mash to "Kartoffelbrei"),
    "quark" to (R.drawable.dish_quark to "Pellkartoffeln mit Quark"),
    "baked_potato" to (R.drawable.dish_baked_potato to "Ofenkartoffel"),
    "dumplings" to (R.drawable.dish_dumplings to "Klöße"),
    "plate" to (R.drawable.dish_plate to "Mittagessen"),
    "pizza" to (R.drawable.dish_pizza to "Pizza"),
    "burger" to (R.drawable.dish_burger to "Burger"),
    "hotdog" to (R.drawable.dish_hotdog to "Hot Dog"),
    "sausage" to (R.drawable.dish_sausage to "Currywurst"),
    "falafel" to (R.drawable.dish_falafel to "Falafel"),
    "wrap" to (R.drawable.dish_wrap to "Wrap"),
    "pancake" to (R.drawable.dish_pancake to "Pfannkuchen"),
    "kaiserschmarrn" to (R.drawable.dish_kaiserschmarrn to "Kaiserschmarrn"),
    "quarkkeulchen" to (R.drawable.dish_quarkkeulchen to "Quarkkeulchen"),
    "waffle" to (R.drawable.dish_waffle to "Waffel"),
    "rice_pudding" to (R.drawable.dish_rice_pudding to "Milchreis"),
    "germknoedel" to (R.drawable.dish_germknoedel to "Germknödel"),
    "cake" to (R.drawable.dish_cake to "Kuchen"),
    "pudding" to (R.drawable.dish_pudding to "Pudding"),
    "yogurt" to (R.drawable.dish_yogurt to "Joghurt"),
    "fruit" to (R.drawable.dish_fruit to "Obstsalat"),
)

val categories = mapOf(
    "Fleisch, Geflügel & Fisch" to listOf(
        "cutlet", "nuggets", "chicken_breast", "drumstick", "roast", "strips", "fricassee", "goulash",
        "patties", "balls", "cevapcici", "skewer", "gyros", "bratwurst", "sticks", "fish_fillet"
    ),
    "Pasta, Aufläufe & Pfannen" to listOf(
        "pasta_tomato", "bolognese", "pesto", "mac_cheese", "spaetzle", "gnocchi", "tortellini", "maultaschen",
        "lasagna", "gratin", "veggie_pan", "stuffed_pepper"
    ),
    "Gemüse, Salat & Ei" to listOf(
        "salad", "vegetables", "spinach_egg", "egg", "fried_egg"
    ),
    "Suppen & Reisgerichte" to listOf(
        "stew", "cream_soup", "noodle_soup", "chili", "rice", "curry"
    ),
    "Kartoffeln & Beilagen" to listOf(
        "fried_potatoes", "fries", "fritters", "mash", "quark", "baked_potato", "dumplings", "plate"
    ),
    "Streetfood" to listOf(
        "pizza", "burger", "hotdog", "sausage", "falafel", "wrap"
    ),
    "Süßspeisen & Desserts" to listOf(
        "pancake", "kaiserschmarrn", "quarkkeulchen", "waffle", "rice_pudding", "germknoedel", "cake", "pudding",
        "yogurt", "fruit"
    ),
    "Weitere Symbole" to "🍠 🥪 🌮 🥨 🥐 🥯 🥖 🍣 🍤 🧀 🥩 🥔 🥦 🍄 🥕 🍎 🍌 🍓 🍦 🍩 🥛".split(" "),
)

private fun List<Pair<String, Regex>>.match(text: String) = firstOrNull { it.second.containsMatchIn(text) }?.first
private val splitMain = Regex("""[,;\n+]|\s+(?:mit|dazu|an|auf|in|zu|und(?!\s+cheese\b))\s+""")
private val sideFirst = Regex("""^(?:[,;+]\s*(?:(?:mit|dazu)\s+)?|\s+(?:mit|und|dazu)\s+)""")
private val starter = Regex("""^(?:vorsuppe|suppe)[\s,;+]+(?!(?:mit|dazu|aus|und)\b)""")
private val hyphen = Regex("""(?<=[\p{L}\d])[‐‑–-](?=[\p{L}\d])""")
private val otherMarker = Regex("«[^»]*»")
private val Meal.normalized get() = Normalizer.normalize(originalDisplay.lowercase(), Normalizer.Form.NFC)
    .replace("ê", "e").replace("è", "e").replace("ß", "ss").replace(otherMarker, "").trim().replace(hyphen, "")

// Some kitchens list a starch first ("Reis mit Hühnerfrikassee"). Consider only
// the next component, so a later salad, sauce or dessert cannot win.
private val mainCourses = setOf(
    "cutlet", "nuggets", "chicken_breast", "drumstick", "patties", "balls", "strips",
    "fricassee", "goulash", "cevapcici", "gyros", "sausage", "bratwurst", "sticks",
    "fish_fillet", "stuffed_pepper", "curry", "chili", "roast", "skewer"
)

private fun String.beforeSide() = take(splitMain.find(this)?.range?.first ?: length)

val Meal.automatic get(): String {
    if (placeholder) return "plate"
    val title = normalized
    val name = title.take(toppingLabel.find(title)?.range?.first ?: title.length).replaceFirst(starter, "")
    val main = name.beforeSide()
    val dish = dishes.match(main)
    if (dish == "mash" || dish == "fries" ||
        dish == null && (rice.containsMatchIn(main) || potato.containsMatchIn(main))) {
        val rest = name.substring(main.length)
        val prefix = sideFirst.find(rest)
        if (prefix != null) {
            val next = rest.substring(prefix.range.last + 1).beforeSide()
            val course = dishes.match(next)
            if (course != null && course in mainCourses) return course
        }
    }
    return dish ?: combination(main, name) ?: foods.match(main) ?: "plate"
}
