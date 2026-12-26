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
            "Quarkkeulchen" to "quark",
            "Pellkartoffeln mit Kräuterquark" to "quark",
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
            "Kaiserschmarrn" to "pancake",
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
            "Erdbeerjoghurt" to "fruit",
            "Apfelkuchen" to "cake",
            "Waffeln" to "cake",
            "Apfelstrudel" to "cake",
            "Quiche" to "cake",
            "Currywurstsalat" to "salad",
        )
        val allPickerIcons = categories.values.flatten()
        for ((title, icon) in examples) {
            assertEquals(title, icon, Meal("", "", title, false).automatic)
            assertTrue("$title -> $icon", icon in allPickerIcons)
        }
        assertEquals("plate", Meal("", "", "Essen für Menülinie 1", true).automatic)
        assertEquals(53, illustrations.size)
        val customInPicker = categories.filterKeys { it != "Weitere Symbole" }.values.flatten()
        assertEquals(illustrations.size, customInPicker.size)
        assertEquals(illustrations.keys, customInPicker.toSet())
    }
}
