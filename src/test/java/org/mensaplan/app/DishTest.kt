package org.mensaplan.app

import org.junit.Assert.*
import org.junit.Test

class DishTest {
    @Test fun explicitMenuLabels() {
        val meal = Meal("", "", "Eintopf «R/S», dazu Brot <<G+F>> «R»", false)
        assertEquals(listOf(MenuLabel.BEEF, MenuLabel.PORK, MenuLabel.POULTRY, MenuLabel.FISH), meal.menuLabels)
        assertEquals("Eintopf,\ndazu Brot", meal.display)
        assertEquals(listOf(MenuLabel.VEGETARIAN), meal.copy(title = "Nudeln «V»").menuLabels)
        assertEquals(emptyList<MenuLabel>(), meal.copy(title = "Gemüsesuppe").menuLabels)
    }

    @Test fun meatOrFishOverridesVegetarianSidesRegardlessOfOrderOrGrouping() {
        val meal = Meal("", "", "Reis «V», mit Hähnchen «G»", false)
        assertEquals(listOf(MenuLabel.POULTRY), meal.menuLabels)
        assertEquals(listOf(MenuLabel.BEEF), meal.copy(title = "Rinderbraten «R», Kartoffeln <<V>>").menuLabels)
        assertEquals(listOf(MenuLabel.PORK), meal.copy(title = "Eintopf «V/S»").menuLabels)
        assertEquals(listOf(MenuLabel.FISH), meal.copy(title = "Salatteller «V». Topping: Thunfisch <<F+V>>").menuLabels)
        val mixed = meal.copy(title = "Eintopf «V, G, S», dazu Brot <<V+R>> «G/F»")
        assertEquals(listOf(MenuLabel.POULTRY, MenuLabel.PORK, MenuLabel.BEEF, MenuLabel.FISH), mixed.menuLabels)
        assertEquals(listOf(MenuLabel.VEGETARIAN), meal.copy(title = "Reis «V», Gemüse <<V>>").menuLabels)
        assertEquals(meal.copy(title = "Reis, mit Hähnchen «G»").key, meal.key)
    }

    @Test fun recognition() {
        val examples = mapOf(
            "Salatteller zur Wahl vom Buffet. Tagestopping heute: Hähnchenbruststreifen" to "salad",
            "Hähnchenbruststreifen in Paprikarahmsoße" to "strips",
            "Curry-Wurst mit Pommes" to "sausage",
            "Reibekuchen mit Apfelmus" to "fritters",
            "Kartoffel-Puffer «V»" to "fritters",
            "Semmelknödel in Pilzsoße" to "dumplings",
            "Thüringer Klöße" to "dumplings",
            "Gulasch mit Klößen" to "goulash",
            "Fisch Nuggets, Kartoffeln" to "nuggets",
            "Gemüse-Nuggets" to "nuggets",
            "Cevapcici, Gemüse" to "cevapcici",
            "Gnocchi-Pfanne mit Käse" to "gnocchi",
            "Vegetarische Hirtenpfanne mit Reis" to "veggie_pan",
            "Süsskartoffel-Würfel" to "🍠",
            "Hühnerfrikassee" to "fricassee",
            "Käsespätzle" to "spaetzle",
            "Vegetarische Lasagne" to "lasagna",
            "Gemüsebolognese" to "bolognese",
            "Spaghetti mit Bolognese" to "bolognese",
            "Penne mit Tomatensoße" to "pasta_tomato",
            "Spaghetti, mit Tomatensoße «V»" to "pasta_tomato",
            "Nudeln mit Käsesoße" to "mac_cheese",
            "Mac & Cheese" to "mac_cheese",
            "Tortellini mit Käsefüllung" to "tortellini",
            "Schwäbische Maultaschen mit Zwiebeln" to "maultaschen",
            "Gyros-Reis-Pfanne" to "gyros",
            "Gemüsefrikadelle" to "patties",
            "Frikadellen mit Kartoffelbrei" to "patties",
            "Kartoffelbrei mit Frikadelle" to "patties",
            "Kartoffelpüree, dazu Gemüsebratlinge" to "patties",
            "Kartoffelstampf und Buletten" to "patties",
            "Kartoffelbrei mit Gemüse, danach Joghurt" to "mash",
            "Spiegeleier mit Bratkartoffeln" to "fried_egg",
            "Fleischspieß mit Reis" to "skewer",
            "Gemüsespieß mit Reis" to "vegetables",
            "Schaschlik mit Pommes" to "skewer",
            "Zander gebraten mit Petersilienkartoffeln" to "fish_fillet",
            "Bunter Gemüseteller mit Kräuterdip" to "vegetables",
            "Fusilli mit Basilikumpesto" to "pesto",
            "Pasta mit Pesto Rosso" to "pasta_tomato",
            "Penne mit Tomatenpesto" to "pasta_tomato",
            "Gnocchi mit Pesto" to "gnocchi",
            "Joghurt mit Obst" to "yogurt",
            "Quarkkeulchen" to "quarkkeulchen",
            "Sächsische Quarkkeulchen mit Apfelmus" to "quarkkeulchen",
            "Sächsische Quark-Keulchen «V», mit Zimt und Zucker" to "quarkkeulchen",
            "Quark Keulchen mit Apfelmus" to "quarkkeulchen",
            "Quarkküchlein mit Beeren" to "quarkkeulchen",
            "Quarkkäulchen mit Apfelmus" to "quarkkeulchen",
            "Quarkbällchen" to "quarkkeulchen",
            "Quarkkuchen" to "cake",
            "Pellkartoffeln mit Kräuterquark" to "quark",
            "Kartoffeln, dazu Kräuter-Quark" to "quark",
            "Kräuterquark mit Leinöl und Pellkartoffeln" to "quark",
            "Pellkartoffeln mit Butter" to "potatoes",
            "Kartoffeln, dazu Quarkkeulchen" to "potatoes",
            "Backcamembert mit Preiselbeeren" to "baked_cheese",
            "Gebackener Feta mit Ofengemüse" to "baked_cheese",
            "Bayerischer Leberkäse mit Kartoffelsalat" to "leberkaese",
            "Kasseler mit Sauerkraut und Kartoffelpüree" to "leberkaese",
            "Überbackene Baguettes mit Tomate und Käse" to "sandwich",
            "Panini Caprese mit Salat" to "sandwich",
            "Käse-Sandwich mit Gurke" to "sandwich",
            "French Toast mit Apfelmus" to "pancake",
            "Ofenkartoffel mit Quark" to "baked_potato",
            "Knödelsuppe" to "stew",
            "Bunter Gemüseeintopf" to "stew",
            "Kürbiscremesuppe" to "cream_soup",
            "Nudelsuppe" to "noodle_soup",
            "Hühnersuppe mit Nudeln" to "noodle_soup",
            "Chili sin Carne" to "chili",
            "Kichererbsen-Curry mit Reis" to "curry",
            "Rostbratwurst mit Senf" to "bratwurst",
            "Hot Dog mit Röstzwiebeln" to "hotdog",
            "Backfisch mit Remoulade" to "fish_fillet",
            "Seelachsfilet gedünstet" to "fish_fillet",
            "Hähnchenbrustfilet in Kräutersoße" to "chicken_breast",
            "Hähnchenkeule mit Erbsen" to "drumstick",
            "Rahmspinat mit Spiegelei" to "spinach_egg",
            "Gefüllte Paprika mit Reis" to "stuffed_pepper",
            "Pfannkuchen mit Apfelmus" to "pancake",
            "Kaiserschmarrn" to "kaiserschmarrn",
            "Milchreis mit Zimt und Zucker" to "rice_pudding",
            "Germknödel mit Vanillesoße" to "germknoedel",
            "Kartoffelbrei" to "mash",
            "Gemüseauflauf" to "gratin",
            "Vegane Gemüsepfanne" to "veggie_pan",
            "Pizza Margherita" to "pizza",
            "Veggie-Burger mit Pommes" to "burger",
            "Gemüse-Wrap mit Kräuterdip" to "wrap",
            "Falafel im Fladenbrot" to "falafel",
            "Pommes frites mit Ketchup" to "fries",
            "Überraschungsmenü" to "plate",
            "Vegetarische Süßkartoffeln" to "🍠",
            "Reis" to "rice",
            "Pilzrisotto" to "rice",
            "Rührei mit Schnittlauch" to "egg",
            "Omelette" to "egg",
            "Vanillepudding" to "pudding",
            "Dessert" to "pudding",
            "Fruchtsalat" to "fruit",
            "Salatteller mit Melone" to "salad",
            "Frischer Obstsalat mit Joghurt" to "fruit",
            "Obstteller" to "fruit",
            "Erdbeerjoghurt" to "yogurt",
            "Früchtequark mit Kirschen" to "yogurt",
            "Haferbrei mit Obst" to "rice_pudding",
            "Apfelkuchen" to "cake",
            "Waffeln" to "waffle",
            "Apfelstrudel" to "cake",
            "Quiche" to "gratin",
            "Currywurstsalat" to "salad",
            "Hähnchenbrustfilet in Sahnesoße" to "chicken_breast",
            "Königsberger Klopse mit Kapernsoße" to "balls",
            "Vegane Hackbällchen in Tomatensoße" to "balls",
            "Schweineschnitzel mit Kartoffelsalat" to "cutlet",
            "Schnitzel und Kartoffelsalat" to "cutlet",
            "Wiener Schnitzel + Pommes" to "cutlet",
            "Mac und Cheese" to "mac_cheese",
            "Fischstäbchen, mit Kartoffelpüree «F»" to "sticks",
            "Cordon-Bleu mit Pommes" to "cutlet",
            "Würstchen im Schlafrock" to "hotdog",
            "Bratwürstchen mit Sauerkraut" to "bratwurst",
            "Hähnchen-Döner im Fladenbrot" to "falafel",
            "Falafel-Wrap mit Joghurt" to "wrap",
            "Hähnchenburger mit Salat" to "burger",
            "Hamburger Pannfisch mit Bratkartoffeln" to "fish_fillet",
            "Kürbis-Crèmesuppe mit Croutons" to "cream_soup",
            "Gulaschsuppe mit Brötchen" to "stew",
            "Tortellinisuppe mit Gemüse" to "noodle_soup",
            "Gnocchi-Auflauf mit Mozzarella" to "gratin",
            "Nudelgratin mit Spinat" to "gratin",
            "Brokkoli-Kartoffel-Auflauf «V»" to "gratin",
            "Spinat-Ricotta-Tortellini mit Tomatensauce" to "tortellini",
            "Spinatlasagne" to "lasagna",
            "Spinat mit Kartoffeln" to "vegetables",
            "Spiegelei mit Rahmspinat und Kartoffeln" to "spinach_egg",
            "Senfeier mit Kartoffelpüree" to "egg",
            "Paprikaschote mit Hackfleisch gefüllt" to "stuffed_pepper",
            "Rote Paprikaschoten" to "vegetables",
            "Bratkartoffeln mit Spiegelei" to "fried_potatoes",
            "Kartoffelrösti mit Apfelmus" to "fritters",
            "Kartoffelstampf mit Röstzwiebeln" to "mash",
            "Thüringer Klösse mit Soße" to "dumplings",
            "Hefeklöße mit Heidelbeeren" to "germknoedel",
            "Griesbrei mit Kirschen" to "rice_pudding",
            "Hähnchencurry mit Reis" to "curry",
            "Reis mit Kichererbsencurry" to "curry",
            "Gemüsechili mit Baguette" to "chili",
            "Gemüserisotto «V»" to "rice",
            "Reispfanne mit Geflügel «G»" to "veggie_pan",
            "Spaghetti Carbonara" to "mac_cheese",
            "Fusilli, mit Käse-Sahne-Soße" to "mac_cheese",
            "Vollkornnudeln mit Linsenbolognese" to "bolognese",
            "Spaghetti mit Tomatensosse" to "pasta_tomato",
            "Hähnchen mit Ofenkartoffel" to "drumstick",
            "Rinderbraten, Kartoffeln mit Kräuterquark" to "roast",
            "Lachs mit Blattspinat und Ei" to "fish_fillet",
            "Reis mit Gemüse, dazu Vanillepudding" to "rice",
            "Hähnchenbrust mit Nudeln und Bolognese" to "chicken_breast",
            "Fischfilet mit Chili-Soße" to "fish_fillet",
            "Kräftiger Eintopf mit Wiener Würstchen" to "stew",
            "Klöße mit Gulasch" to "dumplings",
            "Apfelkuchen mit Vanillepudding" to "cake",
            "Kaiserschmarrn mit Apfelmus" to "kaiserschmarrn",
            "Schokoladenpudding mit Obstsalat" to "pudding",
            "Salatbuffet. Topping heute: Obstsalat" to "salad",
            "Obstsalat mit Joghurt" to "fruit",
            "Bunte Salat-Bowl mit Hähnchenbrust" to "salad",
            "Buddha Bowl mit Reis und Gemüse" to "salad",
            "Obst-Bowl mit Beeren" to "fruit",
            "Suppe, Quarkkeulchen mit Zucker" to "quarkkeulchen",
            "Suppe mit Gemüse" to "stew",
            "Rindfleischsuppe mit Nudeln" to "noodle_soup",
            "Kürbiscremesuppe mit Nudeln" to "cream_soup",
            "Kartoffeln mit Kräuter-Gurken-Quark" to "quark",
            "Kartoffelpüree mit Fischstäbchen" to "sticks",
            "Stampfkartoffeln mit Bratwurst und Kraut" to "bratwurst",
            "Reis mit Hühnerfrikassee, Obstsalat" to "fricassee",
            "Basmatireis mit Lachsragout" to "fish_fillet",
            "Reis mit Gemüse, dazu Fischstäbchen" to "rice",
            "Gemüseboulette mit Salat" to "patties",
            "Fischboulette mit Reis" to "patties",
            "Hähnchenpfanne nach Döner Art" to "gyros",
            "Chinapfanne mit Tofu" to "veggie_pan",
            "Ofengemüse mit Kräuterdip" to "veggie_pan",
            "Gebratener Reis mit Gemüse" to "veggie_pan",
            "Erbsenpüree mit Karotten" to "vegetables",
            "Tomatensoße, Nudeln und Käse" to "pasta_tomato",
            "Penne mit Pilzrahmsoße" to "mac_cheese",
            "Paprikaschote mit Reisfüllung" to "stuffed_pepper",
        )
        val allPickerIcons = categories.values.flatten()
        for ((title, icon) in examples) {
            assertEquals(title, icon, Meal("", "", title, false).automatic)
            assertTrue("$title -> $icon", icon in allPickerIcons)
        }
        assertEquals("plate", Meal("", "", "Essen für Menülinie 1", true).automatic)
        assertEquals(67, illustrations.size)
        assertEquals(emptySet<String>(), illustrations.keys - examples.values.toSet())
        val customInPicker = categories.filterKeys { it != "Weitere Symbole" }.values.flatten()
        assertEquals(illustrations.size, customInPicker.size)
        assertEquals(illustrations.keys, customInPicker.toSet())
    }

    @Test fun regionalDishNames() {
        val fixtures = requireNotNull(javaClass.getResourceAsStream("/regional-dishes.tsv"))
        fixtures.bufferedReader().useLines { lines ->
            for (line in lines) {
                if (line.isBlank() || line.startsWith("#")) continue
                val (icon, title) = line.split('\t', limit = 2)
                assertTrue(title, icon in illustrations)
                assertEquals(title, icon, Meal("", "", title, false).automatic)
            }
        }
    }

    @Test fun pickerNamesIdentifyTheirOwnDishEvenWithSidesOrToppings() {
        for ((key, artwork) in illustrations) {
            for (extra in listOf("", " «V», dazu Ofenkartoffeln", " mit Salat", ". Tagestopping heute: Bolognese")) {
                val title = artwork.second + extra
                assertEquals(title, key, Meal("", "", title, false).automatic)
            }
        }
    }

    @Test fun scoringProvidesHelpfulSecondaryCandidatesAndConfidence() {
        val fried = Meal("", "", "Bratkartoffeln mit Spiegelei", false).dishMatch
        assertEquals("fried_potatoes", fried.icon)
        assertEquals(MatchConfidence.HIGH, fried.confidence)
        assertTrue("fried_egg" in fried.candidates.map { it.icon })

        val dumplings = Meal("", "", "Klöße mit Gulasch", false).dishMatch
        assertEquals("dumplings", dumplings.icon)
        assertTrue("goulash" in dumplings.candidates.map { it.icon })

        val fallback = Meal("", "", "Überraschungsmenü", false).dishMatch
        assertEquals("plate", fallback.icon)
        assertEquals(MatchConfidence.FALLBACK, fallback.confidence)
    }

    @Test fun normalizationHandlesAccentsAllergensAndKitchenPrefixes() {
        assertEquals("pasta_tomato", Meal("", "", "Menü 1: Bio-Spaghetti (a, g) mit Tomatensoße", false).automatic)
        assertEquals("curry", Meal("", "", "Aktionsgericht: Kichererbsen-Curry mit Basmatireis", false).automatic)
        assertEquals("fricassee", Meal("", "", "Hühnerfrikassée mit Reis", false).automatic)
        assertEquals("goulash", Meal("", "", "Veganes Bœuf Bourguignon", false).automatic)
        assertEquals("veggie_pan", Meal("", "", "Tagesessen: Gebratene Nudeln mit Rindfleisch", false).automatic)
        assertEquals("🍦", Meal("", "", "Spaghetti-Eis als Dessert", false).automatic)
        assertEquals("🥯", Meal("", "", "Gemüse Knusperbagel mit brauner Soße", false).automatic)
        assertEquals("plate", Meal("", "", "Gemüsebrühe", false).automatic)
        assertEquals("plate", Meal("", "", "Gemüsekraftbrühe", false).automatic)
        assertEquals("plate", Meal("", "", "Hühnerbrühe", false).automatic)
        assertEquals("plate", Meal("", "", "Klare Rindfleischbrühe", false).automatic)
        assertEquals("noodle_soup", Meal("", "", "Rinderbrühe mit Nudeln", false).automatic)
        assertEquals("maultaschen", Meal("", "", "Schwäbische Maultaschen in Brühe", false).automatic)
        val wiener = Meal("", "", "Hähnchenschnitzel „Wiener Art“ mit Pommes", false).dishMatch
        assertEquals("cutlet", wiener.icon)
        assertFalse("bratwurst" in wiener.candidates.map { it.icon })
    }

    @Test fun menuLabelsHelpFallbackAndPreventVeggieMeatFallbacks() {
        val fishMystery = Meal("", "", "Tagesgericht nach Wahl «F»", false).dishMatch
        assertEquals("fish_fillet", fishMystery.icon)
        assertEquals(MatchConfidence.LOW, fishMystery.confidence)
        assertFalse(fishMystery.labelConflict)

        val tofuSteak = Meal("", "", "Tofusteak in Haselnusspanade «V»", false).dishMatch
        assertEquals("patties", tofuSteak.icon)
        assertFalse(tofuSteak.labelConflict)

        val plantChicken = Meal("", "", "Plant-Based Filet Chicken Style «V»", false).dishMatch
        assertNotEquals("drumstick", plantChicken.icon)
        assertFalse(plantChicken.labelConflict)
    }

    @Test fun pickerSearchAndLabelsCoverAllIcons() {
        for (icon in categories.values.flatten()) {
            assertTrue(icon, iconLabel(icon).isNotBlank())
        }
        val fishResults = searchIcons("Fisch")
        assertTrue("fish_fillet" in fishResults)
        assertTrue("sticks" in fishResults)
        assertEquals("sticks", fishResults.first())
        assertFalse("cutlet" in fishResults)
        val eggResults = searchIcons("Ei")
        assertTrue("egg" in eggResults)
        assertTrue("fried_egg" in eggResults)
        assertTrue("spinach_egg" in eggResults)
        assertFalse("cutlet" in eggResults)
        assertFalse("rice" in eggResults)
        assertTrue("patties" in searchIcons("Bulette"))
        assertTrue("baked_cheese" in searchIcons("Camembert"))
        assertTrue("leberkaese" in searchIcons("Kasseler"))
        assertTrue("potatoes" in searchIcons("Salzkartoffeln"))
        assertTrue("sandwich" in searchIcons("Panini"))
        assertTrue("pasta_tomato" in searchIcons("Nudeln"))
        assertTrue("kaiserschmarrn" in searchIcons("süß"))
        assertTrue(searchIcons("   ").isEmpty())
    }

    @Test fun baseKeySupportsVariantOverridesWithoutHijackingGenericStarches() {
        val dish = Meal("", "", "Kaiserschmarrn mit Apfelmus", false)
        val variant = Meal("", "", "Kaiserschmarrn mit Zwetschgenröster", false)
        assertEquals("kaiserschmarrn", dish.baseKey)
        assertEquals(dish.baseKey, variant.baseKey)
        assertEquals("pancake", variant.resolveIcon { if (it == "icon:base:kaiserschmarrn") "pancake" else "" })
        assertEquals("waffle", dish.resolveIcon {
            when (it) {
                "icon:${dish.key}" -> "waffle"
                "icon:base:kaiserschmarrn" -> "pancake"
                else -> ""
            }
        })
        assertEquals("", Meal("", "", "Reis mit Gemüse", false).baseKey)
        assertEquals("", Meal("", "", "Nudeln mit Tomatensoße", false).baseKey)
        assertEquals("", Meal("", "", "Kartoffeln mit Butter", false).baseKey)
    }
}
