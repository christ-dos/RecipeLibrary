package com.example.recipelibrary

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.recipelibrary.data.AppDatabase
import com.example.recipelibrary.data.MIGRATION_1_2
import com.example.recipelibrary.data.MIGRATION_2_3
import com.example.recipelibrary.data.MIGRATION_3_4
import com.example.recipelibrary.data.MIGRATION_4_5
import com.example.recipelibrary.data.MIGRATION_5_6
import com.example.recipelibrary.data.MIGRATION_6_7
import com.example.recipelibrary.data.MIGRATION_7_8
import com.example.recipelibrary.data.MIGRATION_8_9
import com.example.recipelibrary.data.MIGRATION_9_10
import com.example.recipelibrary.data.IngredientWeight
import com.example.recipelibrary.data.PendingImport
import com.example.recipelibrary.data.Recipe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tests de non-régression base de données.
 *
 * Ces tests vérifient que :
 * 1. La DB s'ouvre sans erreur au schéma v4
 * 2. Une recette insérée survit à la fermeture/réouverture (pas de wipe silencieux)
 * 3. Tous les champs sont conservés fidèlement (converters, nullables)
 *
 * Pour des tests de migration pas-à-pas (v1→v2→v3→v4), ajouter dans build.gradle.kts :
 *   ksp { arg("room.schemaLocation", "$projectDir/schemas") }
 * puis utiliser MigrationTestHelper après le premier build qui génère les JSON de schéma.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {

    private lateinit var db: AppDatabase

    @Before
    fun createDb() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDb() = db.close()

    // ── 1. Le schéma v4 s'ouvre et accepte une recette complète ──────────────

    @Test
    fun schema_v4_insertsAndReadsFullRecipe() = runBlocking {
        val recipe = Recipe(
            id          = "test-001",
            title       = "Tarte aux pommes",
            sourceUrl   = "https://youtu.be/abc",
            description = "Classique",
            ingredients = listOf("3 pommes", "200g farine"),
            steps       = listOf("Éplucher", "Cuire 30 min"),
            category    = "Desserts",
            tags        = listOf("fruits", "facile"),
            notes       = "Servir tiède",
            imageUrl    = "https://example.com/img.jpg",
            createdAt   = 1000L,
            updatedAt   = 2000L
        )
        db.recipeDao().upsert(recipe)

        val loaded = db.recipeDao().getById("test-001")
        assertNotNull("La recette doit exister après insertion", loaded)
        assertEquals("Tarte aux pommes",        loaded!!.title)
        assertEquals("https://youtu.be/abc",    loaded.sourceUrl)
        assertEquals("Classique",               loaded.description)
        assertEquals(listOf("3 pommes", "200g farine"), loaded.ingredients)
        assertEquals(listOf("Éplucher", "Cuire 30 min"), loaded.steps)
        assertEquals("Desserts",                loaded.category)
        assertEquals(listOf("fruits", "facile"), loaded.tags)
        assertEquals("Servir tiède",            loaded.notes)
        assertEquals("https://example.com/img.jpg", loaded.imageUrl)
        assertEquals(1000L,                     loaded.createdAt)
    }

    // ── 2. Les listes vides sont conservées (pas null après Converters) ───────

    @Test
    fun schema_v4_emptyListsRoundtrip() = runBlocking {
        val recipe = Recipe(
            id          = "test-002",
            title       = "Vide",
            ingredients = emptyList(),
            steps       = emptyList(),
            tags        = emptyList()
        )
        db.recipeDao().upsert(recipe)

        val loaded = db.recipeDao().getById("test-002")
        assertNotNull(loaded)
        assertEquals(emptyList<String>(), loaded!!.ingredients)
        assertEquals(emptyList<String>(), loaded.steps)
        assertEquals(emptyList<String>(), loaded.tags)
    }

    // ── 3. Les champs nullable retournent null (pas une chaîne vide) ──────────

    @Test
    fun schema_v4_nullableFieldsAreNull() = runBlocking {
        val recipe = Recipe(id = "test-003", title = "Minimal")
        db.recipeDao().upsert(recipe)

        val loaded = db.recipeDao().getById("test-003")
        assertNotNull(loaded)
        assertEquals(null, loaded!!.sourceUrl)
        assertEquals(null, loaded.description)
        assertEquals(null, loaded.category)
        assertEquals(null, loaded.notes)
        assertEquals(null, loaded.imageUrl)
    }

    // ── 4. Plusieurs recettes — getAll retourne toutes (flux) ────────────────

    @Test
    fun schema_v4_getAll_returnsAllRecipes() = runBlocking {
        db.recipeDao().upsert(Recipe(id = "r1", title = "Recette 1"))
        db.recipeDao().upsert(Recipe(id = "r2", title = "Recette 2"))
        db.recipeDao().upsert(Recipe(id = "r3", title = "Recette 3"))

        val all = db.recipeDao().getAll().first()
        assertEquals(3, all.size)
    }

    // ── 5. Suppression — deleteById retire la recette ────────────────────────

    @Test
    fun schema_v4_delete_removesRecipe() = runBlocking {
        db.recipeDao().upsert(Recipe(id = "r-del", title = "À supprimer"))
        db.recipeDao().deleteById("r-del")

        assertEquals(null, db.recipeDao().getById("r-del"))
    }

    // ── 7. Migration 4 → 5 : les recettes existantes survivent, la file d'attente apparaît ──

    @Test
    fun migration_4_to_5_keepsRecipes_andCreatesQueueTable() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test-v4.db"
        ctx.deleteDatabase(name)

        // Base au format v4, telle que Room la créait avant la file d'attente
        ctx.openOrCreateDatabase(name, android.content.Context.MODE_PRIVATE, null).use { raw ->
            raw.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `source_url` TEXT, `description` TEXT, `ingredients` TEXT NOT NULL, `steps` TEXT NOT NULL, `category` TEXT, `tags` TEXT NOT NULL, `notes` TEXT, `image_url` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL(
                "INSERT INTO recipes (id, title, ingredients, steps, category, tags, created_at, updated_at) " +
                    "VALUES ('keep-1', 'Quiche lorraine', '[\"3 oeufs\"]', '[\"Cuire\"]', 'Tartes et quiches', '[]', 1000, 2000)"
            )
            raw.version = 4
        }

        val migrated = Room.databaseBuilder(ctx, AppDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
            .allowMainThreadQueries()
            .build()
        try {
            val kept = migrated.recipeDao().getById("keep-1")
            assertNotNull("La recette existante doit survivre à la migration", kept)
            assertEquals("Quiche lorraine", kept!!.title)
            assertEquals(listOf("3 oeufs"), kept.ingredients)
            assertEquals("Tartes et quiches", kept.category)

            val dao = migrated.pendingImportDao()
            val id = dao.insert(PendingImport(url = "https://insta/reel/1"))
            assertEquals(1, dao.countWaiting())
            assertEquals("https://insta/reel/1", dao.nextWaiting()?.url)
            dao.update(dao.nextWaiting()!!.copy(status = PendingImport.READY, recipeJson = "{}"))
            assertEquals(0, dao.countWaiting())
            dao.deleteById(id)
            assertEquals(null, dao.findByUrl("https://insta/reel/1"))
        } finally {
            migrated.close()
            ctx.deleteDatabase(name)
        }
    }

    // ── 8. Migration 5 → 6 : recettes relues à l'identique, nouvelles colonnes vides ──

    @Test
    fun migration_5_to_6_keepsRecipesIdentical_newColumnsEmpty() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test-v5.db"
        ctx.deleteDatabase(name)

        // Base au format v5, telle que Room la créait avant les calories
        ctx.openOrCreateDatabase(name, android.content.Context.MODE_PRIVATE, null).use { raw ->
            raw.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `source_url` TEXT, `description` TEXT, `ingredients` TEXT NOT NULL, `steps` TEXT NOT NULL, `category` TEXT, `tags` TEXT NOT NULL, `notes` TEXT, `image_url` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `pending_imports` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `url` TEXT NOT NULL, `status` TEXT NOT NULL, `recipe_json` TEXT, `error` TEXT, `created_at` INTEGER NOT NULL)")
            raw.execSQL(
                "INSERT INTO recipes VALUES ('v5-full', 'Tarte aux pommes', 'https://youtu.be/abc', 'Classique', " +
                    "'[\"3 pommes\",\"200 g de farine\"]', '[\"Éplucher\",\"Cuire 30 min\"]', 'Desserts', " +
                    "'[\"fruits\",\"facile\"]', 'Servir tiède', 'https://example.com/img.jpg', 1000, 2000)"
            )
            raw.execSQL(
                "INSERT INTO recipes (id, title, ingredients, steps, tags, created_at, updated_at) " +
                    "VALUES ('v5-min', 'Minimal', '[]', '[]', '[]', 3000, 4000)"
            )
            raw.execSQL("INSERT INTO pending_imports (url, status, created_at) VALUES ('https://insta/reel/2', 'WAITING', 5000)")
            raw.version = 5
        }

        val migrated = Room.databaseBuilder(ctx, AppDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
            .allowMainThreadQueries()
            .build()
        try {
            val full = migrated.recipeDao().getById("v5-full")
            assertEquals(
                Recipe(
                    id = "v5-full", title = "Tarte aux pommes", sourceUrl = "https://youtu.be/abc",
                    description = "Classique", ingredients = listOf("3 pommes", "200 g de farine"),
                    steps = listOf("Éplucher", "Cuire 30 min"), category = "Desserts",
                    tags = listOf("fruits", "facile"), notes = "Servir tiède",
                    imageUrl = "https://example.com/img.jpg", createdAt = 1000L, updatedAt = 2000L,
                    servings = null, servingsSource = null, ingredientWeights = emptyMap()
                ),
                full
            )
            val min = migrated.recipeDao().getById("v5-min")
            assertNotNull(min)
            assertEquals("Minimal", min!!.title)
            assertEquals(3000L, min.createdAt)
            assertEquals(null, min.servings)
            assertEquals(emptyMap<String, IngredientWeight>(), min.ingredientWeights)
            assertEquals(2, migrated.recipeDao().getAll().first().size)
            assertEquals("https://insta/reel/2", migrated.pendingImportDao().nextWaiting()?.url)
        } finally {
            migrated.close()
            ctx.deleteDatabase(name)
        }
    }

    // ── 9. Parts et poids : écrits puis relus à l'identique ─────────────────

    @Test
    fun schema_v6_servingsAndWeightsRoundtrip() = runBlocking {
        val weights = mapOf(
            "1 noix de beurre" to IngredientWeight(10.0, IngredientWeight.USER),
            "2 pommes" to IngredientWeight(300.0, IngredientWeight.PC),
            "1 pincée de safran" to IngredientWeight(null, IngredientWeight.PC)
        )
        db.recipeDao().upsert(
            Recipe(id = "w1", title = "Avec poids", servings = 6, servingsSource = Recipe.SERVINGS_SOURCE, ingredientWeights = weights)
        )
        val loaded = db.recipeDao().getById("w1")!!
        assertEquals(6, loaded.servings)
        assertEquals(Recipe.SERVINGS_SOURCE, loaded.servingsSource)
        assertEquals(weights, loaded.ingredientWeights)
    }

    // ── 6. Upsert (REPLACE) — mise à jour préserve l'id ─────────────────────

    @Test
    fun schema_v4_upsert_updatesExistingRecipe() = runBlocking {
        db.recipeDao().upsert(Recipe(id = "r-upd", title = "Avant"))
        db.recipeDao().upsert(Recipe(id = "r-upd", title = "Après", notes = "modifié"))

        val loaded = db.recipeDao().getById("r-upd")
        assertEquals("Après",   loaded!!.title)
        assertEquals("modifié", loaded.notes)
    }

    // ── 10. Migration 6 → 7 : recettes identiques, tables du menu créées et vides ──

    @Test
    fun migration_6_to_7_keepsRecipesIdentical_menuTablesEmpty() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test-v6.db"
        ctx.deleteDatabase(name)

        // Base au format v6, telle que Room la créait avant les menus
        ctx.openOrCreateDatabase(name, android.content.Context.MODE_PRIVATE, null).use { raw ->
            raw.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `source_url` TEXT, `description` TEXT, `ingredients` TEXT NOT NULL, `steps` TEXT NOT NULL, `category` TEXT, `tags` TEXT NOT NULL, `notes` TEXT, `image_url` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN servings INTEGER")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN servings_source TEXT")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN ingredient_weights TEXT NOT NULL DEFAULT '{}'")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `pending_imports` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `url` TEXT NOT NULL, `status` TEXT NOT NULL, `recipe_json` TEXT, `error` TEXT, `created_at` INTEGER NOT NULL)")
            raw.execSQL(
                "INSERT INTO recipes VALUES ('v6-full', 'Tarte aux pommes', 'https://youtu.be/abc', 'Classique', " +
                    "'[\"3 pommes\",\"200 g de farine\"]', '[\"Éplucher\",\"Cuire 30 min\"]', 'Desserts', " +
                    "'[\"fruits\"]', 'Servir tiède', 'https://example.com/img.jpg', 1000, 2000, 6, 'USER', " +
                    "'{\"3 pommes\":{\"g\":450.0,\"src\":\"USER\"}}')"
            )
            raw.execSQL(
                "INSERT INTO recipes (id, title, ingredients, steps, tags, created_at, updated_at) " +
                    "VALUES ('v6-min', 'Minimal', '[]', '[]', '[]', 3000, 4000)"
            )
            raw.execSQL("INSERT INTO pending_imports (url, status, created_at) VALUES ('https://insta/reel/3', 'WAITING', 5000)")
            raw.version = 6
        }

        val migrated = Room.databaseBuilder(ctx, AppDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(
                Recipe(
                    id = "v6-full", title = "Tarte aux pommes", sourceUrl = "https://youtu.be/abc",
                    description = "Classique", ingredients = listOf("3 pommes", "200 g de farine"),
                    steps = listOf("Éplucher", "Cuire 30 min"), category = "Desserts",
                    tags = listOf("fruits"), notes = "Servir tiède",
                    imageUrl = "https://example.com/img.jpg", createdAt = 1000L, updatedAt = 2000L,
                    servings = 6, servingsSource = Recipe.SERVINGS_USER,
                    ingredientWeights = mapOf("3 pommes" to IngredientWeight(450.0, IngredientWeight.USER))
                ),
                migrated.recipeDao().getById("v6-full")
            )
            val min = migrated.recipeDao().getById("v6-min")!!
            assertEquals("Minimal", min.title)
            assertEquals(4000L, min.updatedAt)
            assertEquals(2, migrated.recipeDao().getAll().first().size)
            assertEquals("https://insta/reel/3", migrated.pendingImportDao().nextWaiting()?.url)
            val menu = migrated.menuDao()
            assertEquals(0, menu.entries().size)
            assertEquals(0, menu.observeCheckedKeys().first().size)
            assertEquals(0, menu.observeExtras().first().size)
            // Les nouvelles tables sont utilisables
            menu.appendEntry(com.example.recipelibrary.data.menu.MenuEntry(recipeId = "v6-full", servings = 4))
            assertEquals(1, menu.countForRecipe("v6-full"))
        } finally {
            migrated.close()
            ctx.deleteDatabase(name)
        }
    }

    // ── 11. Migration 7 → 8 : tout est conservé, table des aliments de remplacement créée et vide ──

    @Test
    fun migration_7_to_8_keepsEverything_substitutionTableEmpty() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test-v7.db"
        ctx.deleteDatabase(name)

        // Base au format v7, telle que Room la créait avant les aliments de remplacement
        ctx.openOrCreateDatabase(name, android.content.Context.MODE_PRIVATE, null).use { raw ->
            raw.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `source_url` TEXT, `description` TEXT, `ingredients` TEXT NOT NULL, `steps` TEXT NOT NULL, `category` TEXT, `tags` TEXT NOT NULL, `notes` TEXT, `image_url` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN servings INTEGER")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN servings_source TEXT")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN ingredient_weights TEXT NOT NULL DEFAULT '{}'")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `pending_imports` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `url` TEXT NOT NULL, `status` TEXT NOT NULL, `recipe_json` TEXT, `error` TEXT, `created_at` INTEGER NOT NULL)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `menu_entries` (`id` TEXT NOT NULL, `recipe_id` TEXT NOT NULL, `servings` INTEGER, `times` INTEGER NOT NULL DEFAULT 1, `day` INTEGER, `position` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_menu_entries_recipe_id` ON `menu_entries` (`recipe_id`)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `shopping_checks` (`item_key` TEXT NOT NULL, `checked_at` INTEGER NOT NULL, PRIMARY KEY(`item_key`))")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `shopping_extras` (`id` TEXT NOT NULL, `text` TEXT NOT NULL, `checked` INTEGER NOT NULL DEFAULT 0, `position` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL(
                "INSERT INTO recipes VALUES ('v7-full', 'Bowl skyr', NULL, 'Petit-déjeuner', " +
                    "'[\"150 g de skyr\",\"40 g de flocons d''avoine\"]', '[\"Mélanger\"]', 'Desserts', " +
                    "'[\"rapide\"]', NULL, NULL, 1000, 2000, 2, 'USER', " +
                    "'{\"150 g de skyr\":{\"g\":150.0,\"src\":\"USER\"}}')"
            )
            raw.execSQL("INSERT INTO pending_imports (url, status, created_at) VALUES ('https://insta/reel/4', 'WAITING', 5000)")
            raw.execSQL("INSERT INTO menu_entries (id, recipe_id, servings, times, day, position, created_at) VALUES ('m1', 'v7-full', 4, 1, 2, 0, 6000)")
            raw.execSQL("INSERT INTO shopping_checks (item_key, checked_at) VALUES ('txt:skyr', 7000)")
            raw.execSQL("INSERT INTO shopping_extras (id, text, checked, position, created_at) VALUES ('x1', 'Café', 0, 0, 8000)")
            raw.version = 7
        }

        val migrated = Room.databaseBuilder(ctx, AppDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(
                Recipe(
                    id = "v7-full", title = "Bowl skyr", description = "Petit-déjeuner",
                    ingredients = listOf("150 g de skyr", "40 g de flocons d'avoine"),
                    steps = listOf("Mélanger"), category = "Desserts", tags = listOf("rapide"),
                    createdAt = 1000L, updatedAt = 2000L, servings = 2, servingsSource = Recipe.SERVINGS_USER,
                    ingredientWeights = mapOf("150 g de skyr" to IngredientWeight(150.0, IngredientWeight.USER))
                ),
                migrated.recipeDao().getById("v7-full")
            )
            assertEquals("https://insta/reel/4", migrated.pendingImportDao().nextWaiting()?.url)
            val menu = migrated.menuDao()
            val entry = menu.entries().single()
            assertEquals("m1", entry.id)
            assertEquals(4, entry.servings)
            assertEquals(2, entry.day)
            assertEquals(listOf("txt:skyr"), menu.observeCheckedKeys().first())
            assertEquals(listOf("Café"), menu.observeExtras().first().map { it.text })

            val subs = migrated.foodSubstitutionDao()
            assertEquals(0, subs.getAll().size)
            // La nouvelle table est utilisable
            subs.upsert(com.example.recipelibrary.data.FoodSubstitution("skyr", "19590"))
            assertEquals("19590", subs.getAll().single().foodCode)
        } finally {
            migrated.close()
            ctx.deleteDatabase(name)
        }
    }

    // ── 12. Migration 8 → 9 : tout est conservé, tables Chronodrive créées et vides (spec 003) ──

    @Test
    fun migration_8_to_9_keepsEverything_chronodriveTablesEmpty() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test-v8.db"
        ctx.deleteDatabase(name)

        // Base au format v8, telle que Room la créait avant Chronodrive
        ctx.openOrCreateDatabase(name, android.content.Context.MODE_PRIVATE, null).use { raw ->
            raw.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `source_url` TEXT, `description` TEXT, `ingredients` TEXT NOT NULL, `steps` TEXT NOT NULL, `category` TEXT, `tags` TEXT NOT NULL, `notes` TEXT, `image_url` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN servings INTEGER")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN servings_source TEXT")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN ingredient_weights TEXT NOT NULL DEFAULT '{}'")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `pending_imports` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `url` TEXT NOT NULL, `status` TEXT NOT NULL, `recipe_json` TEXT, `error` TEXT, `created_at` INTEGER NOT NULL)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `menu_entries` (`id` TEXT NOT NULL, `recipe_id` TEXT NOT NULL, `servings` INTEGER, `times` INTEGER NOT NULL DEFAULT 1, `day` INTEGER, `position` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_menu_entries_recipe_id` ON `menu_entries` (`recipe_id`)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `shopping_checks` (`item_key` TEXT NOT NULL, `checked_at` INTEGER NOT NULL, PRIMARY KEY(`item_key`))")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `shopping_extras` (`id` TEXT NOT NULL, `text` TEXT NOT NULL, `checked` INTEGER NOT NULL DEFAULT 0, `position` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `food_substitutions` (`text_key` TEXT NOT NULL, `food_code` TEXT NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`text_key`))")
            raw.execSQL(
                "INSERT INTO recipes VALUES ('v8-full', 'Bananes rôties', NULL, 'Dessert', " +
                    "'[\"4 bananes\",\"20 g de beurre\"]', '[\"Rôtir\"]', 'Desserts', " +
                    "'[\"rapide\"]', NULL, NULL, 1000, 2000, 4, 'USER', " +
                    "'{\"4 bananes\":{\"g\":480.0,\"src\":\"USER\"}}')"
            )
            raw.execSQL("INSERT INTO pending_imports (url, status, created_at) VALUES ('https://insta/reel/5', 'WAITING', 5000)")
            raw.execSQL("INSERT INTO menu_entries (id, recipe_id, servings, times, day, position, created_at) VALUES ('m1', 'v8-full', 4, 1, 3, 0, 6000)")
            raw.execSQL("INSERT INTO shopping_checks (item_key, checked_at) VALUES ('txt:farine', 7000)")
            raw.execSQL("INSERT INTO shopping_extras (id, text, checked, position, created_at) VALUES ('x1', 'Papier toilette', 0, 0, 8000)")
            raw.execSQL("INSERT INTO food_substitutions (text_key, food_code, created_at) VALUES ('skyr', '19590', 9000)")
            raw.version = 8
        }

        // Room vérifie à l'ouverture que les tables créées par la migration ont exactement le schéma attendu
        val migrated = Room.databaseBuilder(ctx, AppDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(
                Recipe(
                    id = "v8-full", title = "Bananes rôties", description = "Dessert",
                    ingredients = listOf("4 bananes", "20 g de beurre"), steps = listOf("Rôtir"),
                    category = "Desserts", tags = listOf("rapide"), createdAt = 1000L, updatedAt = 2000L,
                    servings = 4, servingsSource = Recipe.SERVINGS_USER,
                    ingredientWeights = mapOf("4 bananes" to IngredientWeight(480.0, IngredientWeight.USER))
                ),
                migrated.recipeDao().getById("v8-full")
            )
            assertEquals("https://insta/reel/5", migrated.pendingImportDao().nextWaiting()?.url)
            val menu = migrated.menuDao()
            assertEquals(3, menu.entries().single().day)
            assertEquals(listOf("txt:farine"), menu.observeCheckedKeys().first())
            assertEquals(listOf("Papier toilette"), menu.observeExtras().first().map { it.text })
            assertEquals("19590", migrated.foodSubstitutionDao().getAll().single().foodCode)

            val chrono = migrated.chronodriveDao()
            assertEquals(0, chrono.products().size)
            assertEquals(0, chrono.observeChoices().first().size)
            // L'index des choix existe
            migrated.openHelper.readableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_product_choices_product_id'"
            ).use { assertEquals(1, it.count) }
            // Les nouvelles tables sont utilisables
            chrono.upsertProducts(listOf(com.example.recipelibrary.data.chronodrive.ChronodriveProduct(365920, "banane", null, "Fruits", true, 1)))
            chrono.setChoice(com.example.recipelibrary.data.chronodrive.ProductChoice("food:13005", 365920, 2))
            assertEquals(365920L, chrono.getChoice("food:13005")?.productId)
            assertEquals(true, chrono.getById(365920)?.stillFavorite)
        } finally {
            migrated.close()
            ctx.deleteDatabase(name)
        }
    }

    // ── 13. Migration 9 → 10 : entrées de menu conservées, repas vide (spec 004) ──

    @Test
    fun migration_9_to_10_keepsMenuEntries_mealNull() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-test-v9.db"
        ctx.deleteDatabase(name)

        // Base au format v9, telle que Room la créait avant le planning
        ctx.openOrCreateDatabase(name, android.content.Context.MODE_PRIVATE, null).use { raw ->
            raw.execSQL("CREATE TABLE IF NOT EXISTS `recipes` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `source_url` TEXT, `description` TEXT, `ingredients` TEXT NOT NULL, `steps` TEXT NOT NULL, `category` TEXT, `tags` TEXT NOT NULL, `notes` TEXT, `image_url` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN servings INTEGER")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN servings_source TEXT")
            raw.execSQL("ALTER TABLE recipes ADD COLUMN ingredient_weights TEXT NOT NULL DEFAULT '{}'")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `pending_imports` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `url` TEXT NOT NULL, `status` TEXT NOT NULL, `recipe_json` TEXT, `error` TEXT, `created_at` INTEGER NOT NULL)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `menu_entries` (`id` TEXT NOT NULL, `recipe_id` TEXT NOT NULL, `servings` INTEGER, `times` INTEGER NOT NULL DEFAULT 1, `day` INTEGER, `position` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_menu_entries_recipe_id` ON `menu_entries` (`recipe_id`)")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `shopping_checks` (`item_key` TEXT NOT NULL, `checked_at` INTEGER NOT NULL, PRIMARY KEY(`item_key`))")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `shopping_extras` (`id` TEXT NOT NULL, `text` TEXT NOT NULL, `checked` INTEGER NOT NULL DEFAULT 0, `position` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `food_substitutions` (`text_key` TEXT NOT NULL, `food_code` TEXT NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`text_key`))")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `chronodrive_products` (`product_id` INTEGER NOT NULL, `name` TEXT NOT NULL, `brand` TEXT, `aisle` TEXT NOT NULL, `still_favorite` INTEGER NOT NULL DEFAULT 1, `imported_at` INTEGER NOT NULL, PRIMARY KEY(`product_id`))")
            raw.execSQL("CREATE TABLE IF NOT EXISTS `product_choices` (`item_key` TEXT NOT NULL, `product_id` INTEGER NOT NULL, `chosen_at` INTEGER NOT NULL, PRIMARY KEY(`item_key`))")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_product_choices_product_id` ON `product_choices` (`product_id`)")
            raw.execSQL(
                "INSERT INTO recipes VALUES ('r-crepes', 'Crêpes', NULL, 'Dessert', " +
                    "'[\"250 g de farine\",\"4 œufs\"]', '[\"Mélanger\"]', 'Desserts', '[\"rapide\"]', NULL, NULL, 1000, 2000, 4, 'USER', '{}')"
            )
            raw.execSQL(
                "INSERT INTO recipes VALUES ('r-quiche', 'Quiche', NULL, NULL, " +
                    "'[\"3 œufs\"]', '[]', 'Plats', '[]', NULL, NULL, 1100, 2100, NULL, NULL, '{}')"
            )
            // une avec parts + jour, une avec « fois » sans jour, la même recette en double
            raw.execSQL("INSERT INTO menu_entries (id, recipe_id, servings, times, day, position, created_at) VALUES ('m1', 'r-crepes', 6, 1, 3, 0, 6000)")
            raw.execSQL("INSERT INTO menu_entries (id, recipe_id, servings, times, day, position, created_at) VALUES ('m2', 'r-quiche', NULL, 2, NULL, 1, 6100)")
            raw.execSQL("INSERT INTO menu_entries (id, recipe_id, servings, times, day, position, created_at) VALUES ('m3', 'r-crepes', 4, 1, NULL, 2, 6200)")
            raw.execSQL("INSERT INTO shopping_checks (item_key, checked_at) VALUES ('txt:farine', 7000)")
            raw.execSQL("INSERT INTO shopping_checks (item_key, checked_at) VALUES ('food:22000', 7100)")
            raw.execSQL("INSERT INTO shopping_extras (id, text, checked, position, created_at) VALUES ('x1', 'Papier toilette', 0, 0, 8000)")
            raw.execSQL("INSERT INTO shopping_extras (id, text, checked, position, created_at) VALUES ('x2', 'Piles', 1, 1, 8100)")
            raw.version = 9
        }

        val migrated = Room.databaseBuilder(ctx, AppDatabase::class.java, name)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
            .allowMainThreadQueries()
            .build()
        try {
            val crepes = migrated.recipeDao().getById("r-crepes")!!
            assertEquals(
                Recipe(
                    id = "r-crepes", title = "Crêpes", description = "Dessert",
                    ingredients = listOf("250 g de farine", "4 œufs"), steps = listOf("Mélanger"),
                    category = "Desserts", tags = listOf("rapide"), createdAt = 1000L, updatedAt = 2000L,
                    servings = 4, servingsSource = Recipe.SERVINGS_USER
                ),
                crepes
            )
            assertEquals("Quiche", migrated.recipeDao().getById("r-quiche")?.title)

            val menu = migrated.menuDao()
            val e = menu.entries()
            assertEquals(listOf("m1", "m2", "m3"), e.map { it.id })
            assertEquals(listOf<Int?>(6, null, 4), e.map { it.servings })
            assertEquals(listOf(1, 2, 1), e.map { it.times })
            assertEquals(listOf<Int?>(3, null, null), e.map { it.day })
            assertEquals(listOf(0, 1, 2), e.map { it.position })
            assertEquals(listOf(6000L, 6100L, 6200L), e.map { it.createdAt })
            assertEquals(listOf<Int?>(null, null, null), e.map { it.meal })

            assertEquals(listOf("food:22000", "txt:farine"), menu.observeCheckedKeys().first().sorted())
            val extras = menu.observeExtras().first()
            assertEquals(listOf("Papier toilette", "Piles"), extras.map { it.text })
            assertEquals(listOf(false, true), extras.map { it.checked })

            // La colonne est utilisable : on place une entrée puis on relit
            menu.setPlacement("m2", 4, 3)
            val placed = menu.entries().first { it.id == "m2" }
            assertEquals(4 to 3, placed.day to placed.meal)
            assertEquals(listOf(2, 1, 1).sorted(), menu.entries().map { it.times }.sorted())
            // La table Chronodrive de la v9 est intacte
            migrated.openHelper.readableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_product_choices_product_id'"
            ).use { assertEquals(1, it.count) }
        } finally {
            migrated.close()
            ctx.deleteDatabase(name)
        }
    }
}
