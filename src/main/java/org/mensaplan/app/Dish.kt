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
    "fruit" to ending("(?:obst|frucht|früchte)(?:salat|bowl|teller|becher)|melone|bratapfel(?:kompott)?|apfelkompott|obstkompott"),
    "salad" to ending("salat(?:teller|bar|buffet|schale|bowl|e|platte)?|bowls?"),
    "cream_soup" to ending("(?:creme|rahm|kürbis+|kürbiskokos|tomaten|möhren|karotten|ingwer|spargel)suppen?|gazpacho"),
    "noodle_soup" to ending("""(?:nudel|hühner|tortellini|maultaschen|flädle|griessnockerl)(?:suppen?|suppentopf)|ramen|\bpho"""),
    "stew" to ending("eintöpfe|eintopf|suppentopf|süppchen|soljanka|minestrone|mulligatawny"),
    "gratin" to ending("aufläufe|auflauf|gratins?|quiches?|moussaka|tarte|ofenschlupfer"),
    "pizza" to ending("pizza|pizzen|pizzabrötchen|pizzaschnecken?|flammkuchen|pinsa|pide|lahmacun"),
    "wrap" to ending("wraps?|burritos?|dürüm|enchiladas?"),
    "gyros" to ending("""gyros(?:(?:reis)?pfanne)?|döner(?:pfanne|teller|box)|döner\s+art|schawarma"""),
    "falafel" to ending("falafeln?|falafel(?:bällchen|teller)|döner|kebab|kebap|pitas?"),
    "nuggets" to ending("nuggets?|crossies|chickentaler|hähnchentaler|putentaler"),
    "patties" to ending("frikadellen?|bratlinge?|bouletten?|buletten?|fleischpflanzerln?|fleischküchle|fleischküchla|fleischküchel|fleischlaberl|hacksteaks?|frikandellen?|bifteki|köfte|koftas?|hirtenrolle|medaillons?|(?:gemüse|käse)taler|polentaschnitten?"),
    "roast" to ending("""(?<!ge)braten|bratenscheiben?|bratenstücke?|schäufele|tafelspitz|backschinken|schweinebäckchen|pfefferpotthast|eisbein|pulled\s*pork|rouladen?"""),
    "leberkaese" to ending("leberkäse|fleischkäse|kass[e]?ler"),
    "baked_cheese" to ending("""(?:back|mini)?camemberts?|gebackene[rns]?\s+(?:käse|feta|schafskäse|halloumi|ziegenkäse|mozzarella)|backkäse|obatzda|handkäse"""),
    "skewer" to ending("(?:fleisch|grill|hähnchen|hühner|puten|rinder|schweine|schaschlik|souvlaki|piraten|holz)spiess(?:en?)?|schaschlik(?:pfanne)?|souvlaki"),
    "balls" to ending("hack(?:fleisch)?bällchen|fleischbällchen|klops(?:en?)?|köttbullar"),
    "fricassee" to ending("frikassee?"),
    "goulash" to ending("""go?ulasch(?:topf)?|(?:fleisch|rind|rinder|wild|hirsch|reh|lamm)ragout|rindfleischpfanne|boeuf\s*bourguignon"""),
    "cevapcici" to ending("cevapcici"),
    "germknoedel" to ending("germknödeln?|dampfnudeln?|hefekl(?:oss|össen?)|buchteln?|rohrnudeln?|topfenknödeln?|marillenknödeln?"),
    "lasagna" to ending("lasagn[ae]"),
    "gnocchi" to ending("gnocchi(?:pfanne)?"),
    "tortellini" to ending("tortell[io]ni|fagottini"),
    "maultaschen" to ending("maultaschen?|ravioli|schlutzkrapfen|teigtaschen?|dumplings?|pelmeni|pierogi|gyoza|börek|samosas?|frühlingsrollen?|krautkrapfen"),
    "spaetzle" to ending("spätzl[ei]|käs+patzen"),
    "bolognese" to ending("bologn(?:ese|aise)"),
    "mac_cheese" to ending("""mac\s*(?:&|and|und)\s*cheese|käsenudeln?|käsemakk?aroni|carbonara"""),
    "strips" to ending("geschnetzelte[srm]?|(?:brust|fleisch|hähnchen|puten|rücken|filet|soja)streifen|stroganoff"),
    "cutlet" to ending("""schnitzeln?|cordon\s*bleu"""),
    "sticks" to ending("fischstäbchen|fischsticks?|fischstäbe"),
    "fish_fillet" to ending("backfisch(?:brötchen)?|pannfisch|kibbeling|(?:fisch|lachs)ragout|(?:fisch|lachs|seelachs|schollen|forellen|pangasius|kabeljau|zander|tilapia|rotbarsch|hoki|matjes|dorsch|pollack)filets?|schlemmerfilets?"),
    "burger" to ending("(?:chees)?burgers?"),
    "chicken_breast" to ending("(?:hähnchen|hühner|puten|geflügel|enten)brust(?:filets?)?|(?:hähnchen|puten)filets?|putensteaks?"),
    "drumstick" to ending("""drumsticks?|(?:hähnchen|hühner|geflügel|enten|gänse|puten)(?:keulen?|schenkel)|chicken\s*wings|coq\s+(?:au|no)\s+vin"""),
    "sausage" to ending("curryw(?:urst|ürste|ürstchen)|ketwurst"),
    "hotdog" to ending("""hot\s*dogs?|würstchen\s+im\s+schlafrock"""),
    "bratwurst" to ending("(?:brat|bock|weiss|rinds|bregen|mett)w(?:urst|ürste|ürstchen)|bratwurstschnecken?|wienerle|saitenwürst(?:le|chen)"),
    "chili" to ending("chili"),
    "curry" to ending("""curry(?:s|gericht|pfanne|topf)?|dh?al|korma|tikka\s+masala"""),
    "stuffed_pepper" to ending("""gefüllte[rns]?\s+(?:paprika(?:schoten?)?|auberginen?|zucchini)"""),
    "baked_potato" to ending("(?:ofen|folien|back)kartoffeln?"),
    "fries" to ending("""pommes(?:\s*frites)?|potato\s*wedges|kartoffelecken|wedges|crispy\s*fries"""),
    "quarkkeulchen" to ending("""quark\s*(?:k[äe]ulchen|küchlein|bällchen)"""),
    "fried_potatoes" to ending("bratkartoffeln?|röstkartoffeln?|kartoffelgröstl|schwenkkartoffeln?"),
    "kaiserschmarrn" to ending("kaiserschmarre?n?"),
    "waffle" to ending("waffeln?"),
    "pancake" to ending("""pfannkuchen|eierkuchen|crepes?|pancakes?|plinsen?|palatschinken|arme\s+ritter|french\s+toast"""),
    "sandwich" to ending("""sandwich(?:es)?|panini|überbackene[rns]?\s+baguettes?|baguette(?:brötchen)?|belegte[rns]?\s+(?:brötchen|baguettes?)|(?<!french\s)toast"""),
    "rice_pudding" to ending("milchreis|griess?(?:brei|flammeri|pudding|schnitten?)|porridge|haferbrei|milchnudeln?"),
    "veggie_pan" to ending("""(?:gemüse|reis|asia|china|tofu|hirten|schupfnudel|bauern|couscous|bulgur|kokos|rahm|pilz|champignon|bären|nudel|glasnudel|mienudel)pfannen?|wok(?:gemüse|pfanne|station)?|ofen(?:herbst)?gemüse|ratatouille|gemüsepilaw|schupfnudeln?"""),
    "fritters" to ending("puffer|röstis?|reibekuchen|reiberdatschi|reiberdatsche|reibeplätzchen|rievkooche|reibeküchlein|baggers"),
    "dumplings" to ending("knödeln?|klössen?|kloss"),
    "mash" to ending("""kartoffelbrei|kartoffelpüree?|kartoffelstampf|stampfkartoffeln?|(?<!erbsen)stampf"""),
    "cake" to ending("strudel|kuchen|torten?|crumble|tiramisu"),
    "pudding" to ending("""pudding|flammeri|mousse|panna\s*cotta|trifle|rote\s+grütze|kaltschale|(?:stracciatella|vanille|mohn|dessert|pina\s*colada)\s*creme"""),
    "yogurt" to ending("jogh?urt(?:alternative)?|quarkspeise|quarkcreme|quarkdessert|(?:früchte|frucht|süss|apfel|vanille|erdbeer|kirsch|bananen)quark|skyr"),
)

private val pasta = ending("nudeln?|nudel(?:pfanne|gericht)|pasta|spaghetti|spagetti|makk?aroni|maccaroni|tagliatelle|penne|fuss?ill?i|fusiloni|farfalle|rigatoni|linguine|cannelloni|hörnchen|spirelli|krautnudeln?")
private val creamSauce = ending("""(?:käse|sahne|rahm|bechamel|käsebechamel|paprikacreme|champignonrahm|pilzrahm)(?:sosse|sauce)|käsesahne|carbonara|alla\s+panna""")
private val pesto = ending("pesto|pestosauce|pestososse|pestonudeln?|pestopasta")
private val redPesto = ending("""tomatenpesto|rotes?\s+pesto|pesto\s+rosso""")
private val tomatoSauce = ending("""tomaten(?:sosse|sauce)|al\s+pomodoro""")
private val bolognese = ending("bologn(?:ese|aise)")
private val currySauce = ending("curry(?:kokos|sahne|rahm)?(?:sosse|sauce)|thai(?:curry)")
private val potato = ending("""\b(?:pell|salz|mini|petersilien|dill|herzogin)?kartoffeln?""")
private val quark = ending("""\b(?:kräuter(?:gurken)?|gurken|schnittlauch|frühlings)?quark""")
private val spinach = ending("spinat")
private val egg = ending("""\bei(?:er)?|spiegelei(?:er)?|rührei(?:er)?""")
private val pepper = ending("paprika(?:schoten?)?")
private val filled = ending("gefüllt|füllung")
private val rice = ending("""\breis|(?:langkorn|basmati|natur|vollkorn|wild|jasmin|tomaten|sesam|gewürz|curry|kräuter|djuvec|mandel)reis""")
private val friedRice = ending("""gebratene[rns]?\s+(?:[a-zäöü]*reis)|reis\s+gebraten""")
private val friedNoodles = ending("""gebratene\s+nudeln""")
private val broth = ending("(?:kraft)?brühen?")
private val soup = ending("suppen?|(?:kraft)?brühen?")
private val noodles = ending("nudeln")
private val bratwurstBase = ending("(?:brat|rinds|bock)w(?:urst|ürste|ürstchen)")
private val veggieHint = Regex("""\b(?:plantbased|pflanzlich\w*|tofu\w*|soja\w*|vegan\w*|vegetarisch\w*|veggie\w*)""")

private val sweetHint = Regex("""\b(?:süss\w*|mohn|apfelmus|zimt|zucker|vanilleso[sß]e|vanillesauce)\b""")
private val schupfnudel = ending("schupfnudeln?")

// Only look beyond the main dish for combinations that describe a specific illustration.
private fun combination(main: String, name: String): Pair<String, String>? = when {
    schupfnudel.containsMatchIn(main) && sweetHint.containsMatchIn(name) -> "kaiserschmarrn" to "combo:sweet_schupfnudel"
    friedRice.containsMatchIn(main) || friedNoodles.containsMatchIn(main) -> "veggie_pan" to "combo:fried_starch"
    pasta.containsMatchIn(main) -> when {
        bolognese.containsMatchIn(name) -> "bolognese" to "combo:pasta+bolognese"
        pesto.containsMatchIn(name) && !redPesto.containsMatchIn(name) -> "pesto" to "combo:pasta+pesto"
        creamSauce.containsMatchIn(name) -> "mac_cheese" to "combo:pasta+cream"
        else -> "pasta_tomato" to "combo:pasta"
    }
    pesto.containsMatchIn(main) && !redPesto.containsMatchIn(main) -> "pesto" to "combo:pesto"
    tomatoSauce.containsMatchIn(main) && pasta.containsMatchIn(name) -> "pasta_tomato" to "combo:tomato+pasta"
    soup.containsMatchIn(main) && noodles.containsMatchIn(name) -> "noodle_soup" to "combo:soup+noodles"
    potato.containsMatchIn(main) && quark.containsMatchIn(name) ||
        quark.containsMatchIn(main) && potato.containsMatchIn(name) -> "quark" to "combo:potato+quark"
    spinach.containsMatchIn(main) && egg.containsMatchIn(name) ||
        egg.containsMatchIn(main) && spinach.containsMatchIn(name) -> "spinach_egg" to "combo:spinach+egg"
    pepper.containsMatchIn(main) && filled.containsMatchIn(name) -> "stuffed_pepper" to "combo:pepper+filled"
    bratwurstBase.containsMatchIn(main) && currySauce.containsMatchIn(name) -> "sausage" to "combo:wurst+curry"
    else -> null
}

private val foods = listOf(
    "🍠" to ending("süsskartoffel(?:n|würfel|schnitte)?"),
    "🌮" to ending("tacos?|quesadillas?"),
    "🥨" to ending("breze(?:l|ln|n)?|laugenstangen?"),
    "🥐" to ending("croissants?"),
    "🍣" to Regex("""\bsushi\b|\bmaki\b|sushimix"""),
    "stew" to ending("ragout|suppen?|topf"),
    "rice" to ending("risotto|paella|reisgericht|ebly"),
    "yogurt" to ending("quark"),
    "🍦" to ending("""spaghettieis|speiseeis|vanilleeis|schokoladeneis|fruchteis|sorbet"""),
    "pudding" to ending("dessert"),
    "fried_egg" to ending("spiegelei(?:er)?|setzei(?:er)?"),
    "rice_pudding" to ending("müsli"),
    "egg" to ending("""rührei|omelett[e]?|bauernfrühstück|frittata|\bei|eier|senfei|solei|shakshuka"""),
    "🍄" to ending("champignons?|pilzpfanne|pilze"),
    "bratwurst" to ending("""wurst|würstchen|würste|wiener(?!\s+(?:art|schnitzel))"""),
    "🍤" to Regex("""garnelen|shrimps?|scampi"""),
    "fish_fillet" to ending("fisch|lachs|forelle|scholle|pangasius|kabeljau|matjes|hering|zander|thunfisch|seelachs|hoki"),
    "🥩" to ending("rind|beef|steaks?|hackfleisch|hackfleischgericht|koteletts?|rippchen|speck|bacon"),
    "potatoes" to ending("""kartoffeln?|kroketten?|\bpüree?"""),
    "rice" to rice,
    "🧀" to ending("käse|mozzarella|feta|halloumi|camembert|gouda|obatzda"),
    "🥯" to ending("bagels?"),
    "🥖" to ending("fladenbrot|naan(?:brot)?|brot|brötchen"),
    "vegetables" to ending("""gemüseteller|gemüsespiess(?:en?)?|gemüseplatte|spinat|brokkoli|broccoli|blumenkohl|gemüse|grünkohl|rosenkohl|schichtkohl|kohlrabi|wirsing|rotkohl|sauerkraut|spargel|stangenspargel|kürbis|hokkaido|schmorgurken|pak\s*choi|leipziger\s+allerlei|erbsen(?:püree)?|maiskolben|\bmais|auberginen?|paprika(?:schoten?)?|peperoni|linsen|bohnen|tomaten?|couscous"""),
    "🥕" to ending("möhren?|karotten?"),
    "drumstick" to Regex("""hähnchen|hühnchen|huhn|hühner|geflügel|\bpute|chicken"""),
    "🥩" to Regex("schwein|fleisch|rindfleischpfanne"),
    "potatoes" to Regex("kartoffel"),
    "🥦" to ending("""\b(?:vegetarisch|vegan)(?:e[rsnm]?)?"""),
)

val illustrations = mapOf(
    "cutlet" to (R.drawable.dish_cutlet to "Schnitzel"),
    "nuggets" to (R.drawable.dish_nuggets to "Nuggets"),
    "chicken_breast" to (R.drawable.dish_chicken_breast to "Hähnchenbrust"),
    "drumstick" to (R.drawable.dish_drumstick to "Hähnchenkeule"),
    "roast" to (R.drawable.dish_roast to "Braten"),
    "leberkaese" to (R.drawable.dish_leberkaese to "Leberkäse"),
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
    "baked_cheese" to (R.drawable.dish_baked_cheese to "Gebackener Käse"),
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
    "potatoes" to (R.drawable.dish_potatoes to "Kartoffeln"),
    "dumplings" to (R.drawable.dish_dumplings to "Klöße"),
    "plate" to (R.drawable.dish_plate to "Mittagessen"),
    "pizza" to (R.drawable.dish_pizza to "Pizza"),
    "burger" to (R.drawable.dish_burger to "Burger"),
    "hotdog" to (R.drawable.dish_hotdog to "Hot Dog"),
    "sausage" to (R.drawable.dish_sausage to "Currywurst"),
    "falafel" to (R.drawable.dish_falafel to "Falafel"),
    "wrap" to (R.drawable.dish_wrap to "Wrap"),
    "sandwich" to (R.drawable.dish_sandwich to "Sandwich"),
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

private val emojiLabels = mapOf(
    "🍠" to "Süßkartoffel",
    "🥪" to "Sandwich",
    "🌮" to "Taco",
    "🥨" to "Brezel",
    "🥐" to "Croissant",
    "🥯" to "Bagel",
    "🥖" to "Baguette",
    "🍣" to "Sushi",
    "🍤" to "Garnelen",
    "🧀" to "Käse",
    "🥩" to "Fleisch",
    "🥔" to "Kartoffeln",
    "🥦" to "Brokkoli",
    "🍄" to "Pilze",
    "🥕" to "Möhren",
    "🍎" to "Apfel",
    "🍌" to "Banane",
    "🍓" to "Erdbeere",
    "🍦" to "Eis",
    "🍩" to "Donut",
    "🥛" to "Milch",
)

private val searchKeywords = mapOf(
    "cutlet" to "cordon bleu paniertes fleisch",
    "nuggets" to "crossies hähnchen chicken taler",
    "chicken_breast" to "geflügel pute huhn filet",
    "drumstick" to "hähnchenkeule geflügel ente gans schenkel",
    "roast" to "rinderbraten schweinsbraten sauerbraten roulade schäufele fleisch",
    "leberkaese" to "fleischkäse kasseler kassler scheibe fleisch bayrisch",
    "strips" to "streifen stroganoff fleisch rahm",
    "fricassee" to "hühnerfrikassee reis geflügel",
    "goulash" to "rind schwein ragout fleisch",
    "patties" to "bulette boulette bratling fleischpflanzerl bifteki köfte",
    "balls" to "hackbällchen fleischbällchen königsberger köttbullar",
    "cevapcici" to "hackröllchen grill balkan",
    "skewer" to "schaschlik souvlaki grillspieß",
    "gyros" to "döner schawarma pfanne griechisch",
    "bratwurst" to "bockwurst würstchen wiener weißwurst",
    "sticks" to "fisch paniert stäbchen",
    "fish_fillet" to "fisch lachs seelachs scholle zander kibbeling matjes",
    "pasta_tomato" to "nudeln spaghetti penne fusilli tomatensoße",
    "bolognese" to "nudeln spaghetti hackfleischsoße linsenbolognese",
    "pesto" to "nudeln pasta grün basilikum",
    "mac_cheese" to "nudeln pasta sahnesoße rahmsoße carbonara käsesoße",
    "spaetzle" to "käsespätzle kässpatzen nudeln schwäbisch",
    "gnocchi" to "nudeln kartoffel italienisch",
    "tortellini" to "nudeln pasta gefüllt fagottini",
    "maultaschen" to "ravioli teigtaschen börek schwäbisch",
    "lasagna" to "auflauf nudeln überbacken",
    "gratin" to "überbacken quiche tarte kartoffelauflauf",
    "veggie_pan" to "pfanne wok ofengemüse schupfnudeln couscous bulgur ratatouille",
    "stuffed_pepper" to "paprikaschote zucchini aubergine gefüllt",
    "salad" to "salatteller bowl buffet gemüse grün",
    "vegetables" to "gemüse brokkoli blumenkohl spargel spinat vegetarisch vegan",
    "baked_cheese" to "camembert backcamembert feta halloumi obatzda handkäse käse preiselbeeren",
    "spinach_egg" to "rahmspinat spiegelei ei vegetarisch",
    "egg" to "ei rührei omelett bauernfrühstück senfeier shakshuka",
    "fried_egg" to "setzei ei pfanne",
    "stew" to "suppe gemüsesuppe eintopf soljanka linsensuppe",
    "cream_soup" to "kürbissuppe tomatensuppe kartoffelsuppe spargelsuppe suppe",
    "noodle_soup" to "hühnersuppe ramen flädlesuppe brühe suppe",
    "chili" to "con carne sin carne bohnen eintopf",
    "rice" to "risotto paella basmati gemüsereis",
    "curry" to "dal korma tikka indisch thai reis",
    "fried_potatoes" to "röstkartoffeln schwenkkartoffeln kartoffelgröstl",
    "fries" to "wedges kartoffelecken frites",
    "fritters" to "reibekuchen kartoffelpuffer rösti reiberdatschi baggers",
    "mash" to "kartoffelpüree stampf brei",
    "quark" to "kräuterquark pellkartoffeln leinöl",
    "baked_potato" to "folienkartoffel backkartoffel quark",
    "potatoes" to "salzkartoffeln pellkartoffeln petersilienkartoffeln minikartoffeln kroketten herzoginkartoffeln",
    "dumplings" to "knödel semmelknödel kartoffelklöße thüringer",
    "plate" to "neutral standard überraschung",
    "pizza" to "flammkuchen pinsa pide lahmacun pizzabrötchen",
    "burger" to "cheeseburger veggie halloumi",
    "hotdog" to "würstchen schlafrock brötchen",
    "sausage" to "currywurst pommes ketwurst",
    "falafel" to "döner pita fladenbrot kebab",
    "wrap" to "burrito dürüm enchilada",
    "sandwich" to "baguette panini toast brötchen belegt überbacken",
    "pancake" to "eierkuchen crepe plinsen palatschinken süß",
    "kaiserschmarrn" to "schmarren süß apfelmus",
    "quarkkeulchen" to "quarkküchlein quarkbällchen sächsisch süß",
    "waffle" to "waffeln süß kirschen",
    "rice_pudding" to "grießbrei porridge haferbrei müsli milchnudeln süß",
    "germknoedel" to "dampfnudel hefekloß buchtel rohrnudel süß",
    "cake" to "strudel torte crumble tiramisu süß nachtisch",
    "pudding" to "dessert mousse panna cotta rote grütze kaltschale süß",
    "yogurt" to "quark früchtequark skyr nachtisch süß",
    "fruit" to "obst teller melone bratapfel kompott süß",
    "🍣" to "fisch sushi maki",
    "🍤" to "fisch meeresfrüchte garnelen scampi",
    "🧀" to "käse camembert feta mozzarella",
    "🥩" to "fleisch steak leberkäse kasseler",
    "🥔" to "kartoffeln kroketten salzkartoffeln",
    "🥪" to "sandwich baguette toast panini",
    "🥖" to "brot brötchen baguette fladenbrot",
    "🥨" to "brezel laugenstange gebäck",
    "🍦" to "eis dessert süß",
    "🍩" to "donut gebäck süß",
)

val categories = mapOf(
    "Fleisch, Geflügel & Fisch" to listOf(
        "cutlet", "nuggets", "chicken_breast", "drumstick", "roast", "leberkaese", "strips", "fricassee", "goulash",
        "patties", "balls", "cevapcici", "skewer", "gyros", "bratwurst", "sticks", "fish_fillet"
    ),
    "Pasta, Aufläufe & Pfannen" to listOf(
        "pasta_tomato", "bolognese", "pesto", "mac_cheese", "spaetzle", "gnocchi", "tortellini", "maultaschen",
        "lasagna", "gratin", "veggie_pan", "stuffed_pepper"
    ),
    "Gemüse, Salat & Ei" to listOf(
        "salad", "vegetables", "baked_cheese", "spinach_egg", "egg", "fried_egg"
    ),
    "Suppen & Reisgerichte" to listOf(
        "stew", "cream_soup", "noodle_soup", "chili", "rice", "curry"
    ),
    "Kartoffeln & Beilagen" to listOf(
        "fried_potatoes", "fries", "fritters", "mash", "quark", "baked_potato", "potatoes", "dumplings", "plate"
    ),
    "Streetfood" to listOf(
        "pizza", "burger", "hotdog", "sausage", "falafel", "wrap", "sandwich"
    ),
    "Süßspeisen & Desserts" to listOf(
        "pancake", "kaiserschmarrn", "quarkkeulchen", "waffle", "rice_pudding", "germknoedel", "cake", "pudding",
        "yogurt", "fruit"
    ),
    "Weitere Symbole" to "🍠 🌮 🥨 🥐 🥯 🥖 🍣 🍤 🧀 🥩 🥦 🍄 🥕 🍎 🍌 🍓 🍦 🍩 🥛".split(" "),
)

internal fun iconLabel(icon: String): String = illustrations[icon]?.second ?: emojiLabels[icon] ?: icon

internal fun searchIcons(query: String): List<String> {
    val tokens = normalizeDishText(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()

    fun tokenScore(token: String, label: String, words: List<String>): Int {
        if (label.startsWith(token)) return 4
        if (words.any { it == token || it.startsWith(token) }) return 3
        if (token.length >= 3 && token in label) return 2
        if (token.length >= 3 && words.any { token in it }) return 1
        return 0
    }

    return categories.values.flatten().mapNotNull { icon ->
        val label = normalizeDishText(iconLabel(icon))
        val kw = normalizeDishText(searchKeywords[icon].orEmpty())
        val words = (label.split(Regex("[^\\p{L}\\p{N}]+")) + kw.split(Regex("[^\\p{L}\\p{N}]+")))
            .filter { it.isNotEmpty() }
        var total = 0
        for (token in tokens) {
            val s = tokenScore(token, label, words)
            if (s == 0) return@mapNotNull null
            total += s
        }
        icon to total
    }.sortedByDescending { it.second }.map { it.first }
}

private val splitMain = Regex("""[,;\n+]|\s+(?:mit|dazu|an|auf|in|zu|und(?!\s+cheese\b))\s+""")
private val sideFirst = Regex("""^(?:[,;+]\s*(?:(?:mit|dazu)\s+)?|\s+(?:mit|und|dazu)\s+)""")
private val sauceLink = Regex("""^(?:[,;+]\s*|\s+(?:in|an|auf|mit|und|dazu)\s+)""")
private val starter = Regex("""^(?:vorsuppe|suppe)[\s,;+]+(?:danach\s+)?(?!(?:mit|dazu|aus|und)\b)""")
private val kitchenPrefix = Regex("""^(?:menü\s*\d+|aktionsgericht|aktionstheke|wunschmenü|tagesessen|tagesgericht|heute|später|mensavital|vegan|vegetarisch|bio)\s*[:–-]\s*""")
private val leadingQuotesLabel = Regex("""^[„"']rein\s+pflanzlich[“"']\s+""")
private val allergenParens = Regex("""\s*\([0-9a-zäöü,.\s;/+-]{1,40}\)""")
private val hyphen = Regex("""(?<=[\p{L}\d])[‐‑–-](?=[\p{L}\d])""")
private val otherMarker = Regex("«[^»]*»")
private val combiningMarks = Regex("\\p{Mn}+")

internal fun normalizeDishText(raw: String): String {
    val lowered = raw.lowercase()
        .replace("œ", "oe")
        .replace("æ", "ae")
        .replace("ß", "ss")
    val folded = buildString(lowered.length) {
        for (ch in lowered) {
            if (ch in "äöü") append(ch)
            else append(combiningMarks.replace(Normalizer.normalize(ch.toString(), Normalizer.Form.NFD), ""))
        }
    }
    return folded
        .replace(otherMarker, "")
        .replace(allergenParens, " ")
        .trim()
        .replace(kitchenPrefix, "")
        .replace(leadingQuotesLabel, "")
        .replace(hyphen, "")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private val Meal.normalized get() = normalizeDishText(originalDisplay)

// Some kitchens list a starch first ("Reis mit Hühnerfrikassee"). Consider only
// the next component, so a later salad, sauce or dessert cannot win.
private val mainCourses = setOf(
    "cutlet", "nuggets", "chicken_breast", "drumstick", "patties", "balls", "strips",
    "fricassee", "goulash", "cevapcici", "gyros", "sausage", "bratwurst", "sticks",
    "fish_fillet", "stuffed_pepper", "curry", "chili", "roast", "leberkaese", "baked_cheese", "skewer"
)

// Dish sauces that determine the meal illustration when main only names a protein/base
// ("Hähnchen in Currysoße", "Tofu in rotem Thai-Curry").
private val sauceCourses = setOf("curry", "bolognese", "fricassee", "goulash")

private val genericBaseKeys = setOf(
    "menü", "tagesgericht", "tagesessen", "überraschungsmenü", "mittagessen",
    "reis", "nudeln", "pasta", "kartoffeln", "salzkartoffeln", "pellkartoffeln",
    "kartoffelbrei", "kartoffelpüree", "pommes", "salat", "suppe", "gemüse", "dessert"
)

internal val Meal.baseKey: String get() {
    if (placeholder) return ""
    val title = normalized
    val name = title.take(toppingLabel.find(title)?.range?.first ?: title.length).replaceFirst(starter, "")
    val base = name.beforeSide().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    return if (base.length >= 4 && base !in genericBaseKeys) base else ""
}

internal fun Meal.resolveIcon(preference: (String) -> String): String {
    preference("icon:$key").ifEmpty {
        val base = baseKey
        if (base.isNotEmpty() && base != key) preference("icon:base:$base") else ""
    }.ifEmpty { automatic }.let { return it }
}

private fun String.beforeSide() = take(splitMain.find(this)?.range?.first ?: length)

private fun List<Pair<String, Regex>>.matches(text: String) =
    filter { it.second.containsMatchIn(text) }.map { it.first }

internal enum class MatchConfidence { HIGH, MEDIUM, LOW, FALLBACK }

internal data class DishCandidate(val icon: String, val score: Int, val source: String)

internal data class DishMatch(
    val icon: String,
    val confidence: MatchConfidence,
    val candidates: List<DishCandidate>,
    val labelConflict: Boolean
)

private val animalFallbackIcons = setOf("🥩", "drumstick")
private val conflictAnimalIcons = setOf(
    "roast", "leberkaese", "skewer", "drumstick", "chicken_breast", "fish_fillet",
    "sticks", "fricassee", "cevapcici", "bratwurst", "hotdog", "🥩", "🍤", "🍣"
)

internal val Meal.dishMatch: DishMatch get() {
    if (placeholder) {
        return DishMatch("plate", MatchConfidence.FALLBACK, listOf(DishCandidate("plate", 0, "placeholder")), false)
    }

    val title = normalized
    val name = title.take(toppingLabel.find(title)?.range?.first ?: title.length).replaceFirst(starter, "")
    val main = name.beforeSide()
    val rest = name.substring(main.length)
    val codes = menuLabels
    val vegetarian = MenuLabel.VEGETARIAN in codes
    val plantBased = vegetarian || veggieHint.containsMatchIn(name)

    val scored = LinkedHashMap<String, DishCandidate>()
    fun offer(icon: String, score: Int, source: String) {
        val prev = scored[icon]
        if (prev == null || score > prev.score) scored[icon] = DishCandidate(icon, score, source)
    }

    val mainDishes = dishes.matches(main)
    val primaryDish = mainDishes.firstOrNull()
    val sideDish = primaryDish == "mash" || primaryDish == "fries"
    mainDishes.forEachIndexed { index, icon ->
        val baseScore = when {
            index == 0 && sideDish -> 92
            index == 0 -> 100
            else -> 82 - index.coerceAtMost(8)
        }
        offer(icon, baseScore, if (index == 0) "dish:main" else "dish:main-alt")
    }

    val combo = combination(main, name)
    if (combo != null && (primaryDish == null || (primaryDish == "bratwurst" && combo.first == "sausage") ||
            (primaryDish == "veggie_pan" && combo.first == "kaiserschmarrn"))) {
        offer(combo.first, 108, combo.second)
    }

    // "Reis mit Hühnerfrikassee", "Kartoffelbrei mit Frikadelle", etc.
    val sidePrefix = sideFirst.find(rest)
    val nextAfterSide = sidePrefix?.let { rest.substring(it.range.last + 1).beforeSide() }
    if (nextAfterSide != null) {
        val nextDishes = dishes.matches(nextAfterSide)
        val firstNext = nextDishes.firstOrNull()
        val starchFirst = sideDish || (primaryDish == null && (rice.containsMatchIn(main) || potato.containsMatchIn(main)))
        if (starchFirst && firstNext != null && firstNext in mainCourses) {
            offer(firstNext, 96, "dish:side-first")
        } else if (firstNext != null) {
            offer(firstNext, 42, "dish:next-hint")
        }
        nextDishes.drop(1).forEach { offer(it, 36, "dish:next-alt") }
    }

    // Sauce/dish phrases after "in/an/auf/mit" when main only names a protein or generic base.
    val saucePrefix = sauceLink.find(rest)
    if (saucePrefix != null) {
        val nextSegment = rest.substring(saucePrefix.range.last + 1).beforeSide()
        if (primaryDish == null && combo == null) {
            val sauceHit = dishes.matches(nextSegment).firstOrNull { it in sauceCourses }
            if (sauceHit != null) {
                offer(sauceHit, 88, "dish:sauce-next")
            } else if (currySauce.containsMatchIn(nextSegment)) {
                offer("curry", 88, "sauce:curry")
            }
        } else if (currySauce.containsMatchIn(nextSegment) && primaryDish != "sausage") {
            offer("curry", 44, "sauce:curry-hint")
        }
    }

    // Ingredient/food matches in main (preserve rule specificity order).
    // Plain clear broth ("Gemüsebrühe", "Hühnerbrühe") without garnish should stay on "plate"
    // rather than falling back to chunky stew or meat/poultry ingredients.
    val plainBroth = primaryDish == null && combo == null && broth.containsMatchIn(main)
    val mainFoods = if (plainBroth) emptyList() else foods.matches(main)
    mainFoods.forEachIndexed { index, icon ->
        if (plantBased && icon in animalFallbackIcons) {
            if (icon == "🥩" && main.contains("steak")) offer("patties", 68, "food:veggie-steak")
            else offer("vegetables", 52, "food:veggie-fallback")
            return@forEachIndexed
        }
        val baseScore = when {
            index == 0 && icon in illustrations -> 74
            index == 0 -> 68
            else -> (62 - index * 3).coerceAtLeast(48)
        }
        offer(icon, baseScore, if (index == 0) "food:main" else "food:main-alt")
    }

    // Secondary food hints in next segment (only picker candidates, never override main).
    if (nextAfterSide != null) {
        foods.matches(nextAfterSide).firstOrNull()?.let { icon ->
            if (!(plantBased && icon in animalFallbackIcons)) {
                offer(icon, 36, "food:next-hint")
            }
        }
    }

    // MenuLabel fallback only when text gave no concrete dish or food match.
    val hasConcrete = scored.values.any { it.score >= 52 }
    if (!hasConcrete) {
        if (MenuLabel.FISH in codes) offer("fish_fillet", 46, "label:fish")
    }

    val ranked = scored.values.sortedByDescending { it.score }
    val winner = ranked.firstOrNull()?.takeIf { it.score >= 46 } ?: DishCandidate("plate", 0, "fallback")
    val runnerUp = ranked.firstOrNull { it.icon != winner.icon && it.score >= 35 }
    val closeMargin = runnerUp != null && runnerUp.score >= 50 && (winner.score - runnerUp.score) <= 14

    val confidence = when {
        winner.icon == "plate" -> MatchConfidence.FALLBACK
        winner.icon !in illustrations || winner.score < 60 -> MatchConfidence.LOW
        winner.score >= 90 && !closeMargin -> MatchConfidence.HIGH
        else -> MatchConfidence.MEDIUM
    }

    val candidates = buildList {
        if (winner.icon != "plate") add(winner)
        for (item in ranked) {
            if (size >= 5) break
            if (item.icon != winner.icon && item.icon != "plate" && item.score >= 35) add(item)
        }
        if (isEmpty()) add(winner)
    }

    val labelConflict = (vegetarian && winner.icon in conflictAnimalIcons && !veggieHint.containsMatchIn(name)) ||
        (MenuLabel.FISH in codes && winner.icon == "plate")

    return DishMatch(winner.icon, confidence, candidates, labelConflict)
}

val Meal.automatic get(): String = dishMatch.icon
