package com.aero.musicplayer.data.addons

import com.aero.musicplayer.data.config.RemoteSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Public owner-curated catalog. URLs are hidden in UI, not confidential network credentials.
 * Read once a day, or when Refresh is tapped (see [AddonRefresh]), so a source the owner turns
 * off stops being asked within a day on every phone.
 */
object CommunityAddons {
    private val mutex = Mutex()
    private var lastCheck = 0L
    private const val EVERY_MS = 10 * 60_000L
    suspend fun refresh(force: Boolean = false): Boolean = mutex.withLock {
        val now = android.os.SystemClock.elapsedRealtime()
        if (!force && now - lastCheck < EVERY_MS && lastCheck != 0L) return@withLock true
        withContext(Dispatchers.IO) {
            try {
                com.aero.musicplayer.data.config.RemoteConfig.refresh(force)
                refreshFromSources(com.aero.musicplayer.data.config.RemoteConfig.current.sources, now)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { false } // Offline never clears the last working catalog.
        }
    }

    internal suspend fun refreshFromSources(managed: List<RemoteSource>?, now: Long = android.os.SystemClock.elapsedRealtime()): Boolean {
        if (managed == null) return false
        return try {
            val sources = org.json.JSONArray().apply {
                managed.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url).put("enabled", it.enabled)) }
            }
            require(sources.length() <= 20)
            val incoming = mutableListOf<AudioAddon>()
            for (i in 0 until sources.length()) {
                val item = sources.getJSONObject(i)
                val id = item.getString("id"); require(id.matches(Regex("[A-Za-z0-9_-]{1,64}")))
                val name = item.getString("name").take(80)
                val url = AddonProtocol.normalize(item.getString("url"))
                val off = !item.optBoolean("enabled", true)
                val existing = AddonStore.addons.value.firstOrNull { it.key == "admin:$id" && it.base == url }
                val manifest = existing?.manifest ?: if (off) AddonManifest("admin:$id", name, "") else try { AddonClient.forBase(url).manifest() }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { AddonManifest("admin:$id", name, "") }
                incoming += AudioAddon("admin:$id", url, manifest.copy(name = name), admin = true, ownerOff = off)
            }
            require(incoming.map { it.key }.distinct().size == incoming.size)
            AddonStore.syncCommunity(incoming)
            lastCheck = now
            true
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { false }
    }
}

