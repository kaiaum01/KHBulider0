package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.data.model.CatalogItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class CatalogRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    @Volatile
    private var cachedItems: List<CatalogItem>? = null

    @Volatile
    private var cachedMap: Map<String, CatalogItem>? = null

    private val iconCache = object : LruCache<String, Bitmap>(160) {}

    suspend fun getAllItems(): List<CatalogItem> = mutex.withLock {
        cachedItems?.let { return@withLock it }
        withContext(Dispatchers.IO) {
            val raw = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString<List<CatalogItem>>(raw)
                .sortedWith(compareBy({ categorySortOrder(it.categoryPt) }, { it.namePt }))
            cachedItems = parsed
            cachedMap = parsed.associateBy { it.id }
            parsed
        }
    }

    suspend fun getItemById(id: String): CatalogItem? {
        if (cachedMap == null) getAllItems()
        return cachedMap?.get(id)
    }

    fun getItemByIdSync(id: String): CatalogItem? = cachedMap?.get(id)

    suspend fun loadIconBitmap(iconPath: String): Bitmap? {
        if (iconPath.isEmpty()) return null
        iconCache.get(iconPath)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(iconPath).use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()?.also { bmp ->
                iconCache.put(iconPath, bmp)
            }
        }
    }

    fun getCategories(items: List<CatalogItem>): List<Pair<String, Int>> {
        return items.groupingBy { it.categoryPt }.eachCount()
            .entries
            .sortedBy { categorySortOrder(it.key) }
            .map { it.key to it.value }
    }

    private fun categorySortOrder(cat: String): Int = when (cat) {
        "Sala de estar" -> 0
        "Quarto" -> 1
        "Cozinha" -> 2
        "Banheiro" -> 3
        "Escritório" -> 4
        "Iluminação" -> 5
        "Exterior" -> 6
        "Veículos" -> 7
        "Personagens" -> 8
        else -> 9
    }
}
