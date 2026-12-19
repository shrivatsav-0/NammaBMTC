package vasuki.nammabmtc.data.cache

import android.content.Context
import android.content.SharedPreferences
import com.google.android.gms.maps.model.LatLng
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class ChaloRouteMeta(
    val chaloRouteId: String,
    val routeName: String,
    val reverseRouteId: String? = null,
    val firstStopName: String? = null,
    val lastStopName: String? = null
)

data class ChaloStopMeta(
    val chaloStopId: String,
    val stopName: String,
    val lat: Double,
    val lon: Double
)

/**
 * Bidirectional registry mapping Chalo's alphanumeric string IDs to the Int IDs expected by
 * existing ViewModels, Saved presets, and snapshot stores.
 */
object OpenBmtcIdRegistry {
    private const val PREFS_NAME = "open_bmtc_id_registry"
    private const val KEY_ROUTES = "routes_map"
    private const val KEY_STOPS = "stops_map"
    private const val KEY_VEHICLES = "vehicles_map"
    private const val KEY_BUS_ACTIVE_ROUTE = "bus_active_route"

    private val gson = Gson()
    private val routeByInt = ConcurrentHashMap<Int, ChaloRouteMeta>()
    private val routesByName = ConcurrentHashMap<String, MutableList<ChaloRouteMeta>>()
    private val stopByInt = ConcurrentHashMap<Int, ChaloStopMeta>()
    private val vehicleByInt = ConcurrentHashMap<Int, String>()
    private val busActiveRoute = ConcurrentHashMap<String, String>()

    @Volatile
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        loadPersisted(p)
    }

    private fun loadPersisted(p: SharedPreferences) {
        runCatching {
            val routeJson = p.getString(KEY_ROUTES, null)
            if (!routeJson.isNullOrBlank()) {
                val type = object : TypeToken<Map<Int, ChaloRouteMeta>>() {}.type
                val loaded: Map<Int, ChaloRouteMeta>? = gson.fromJson(routeJson, type)
                loaded?.forEach { (id, meta) ->
                    routeByInt[id] = meta
                    indexRouteName(meta)
                }
            }
        }
        runCatching {
            val stopJson = p.getString(KEY_STOPS, null)
            if (!stopJson.isNullOrBlank()) {
                val type = object : TypeToken<Map<Int, ChaloStopMeta>>() {}.type
                val loaded: Map<Int, ChaloStopMeta>? = gson.fromJson(stopJson, type)
                loaded?.let { stopByInt.putAll(it) }
            }
        }
        runCatching {
            val vehJson = p.getString(KEY_VEHICLES, null)
            if (!vehJson.isNullOrBlank()) {
                val type = object : TypeToken<Map<Int, String>>() {}.type
                val loaded: Map<Int, String>? = gson.fromJson(vehJson, type)
                loaded?.let { vehicleByInt.putAll(it) }
            }
        }
        runCatching {
            val activeJson = p.getString(KEY_BUS_ACTIVE_ROUTE, null)
            if (!activeJson.isNullOrBlank()) {
                val type = object : TypeToken<Map<String, String>>() {}.type
                val loaded: Map<String, String>? = gson.fromJson(activeJson, type)
                loaded?.let { busActiveRoute.putAll(it) }
            }
        }
    }

    private fun persistRoutes() {
        val p = prefs ?: return
        runCatching {
            val snapshot = routeByInt.entries.take(400).associate { it.key to it.value }
            p.edit().putString(KEY_ROUTES, gson.toJson(snapshot)).apply()
        }
    }

    private fun persistStops() {
        val p = prefs ?: return
        runCatching {
            val snapshot = stopByInt.entries.take(400).associate { it.key to it.value }
            p.edit().putString(KEY_STOPS, gson.toJson(snapshot)).apply()
        }
    }

    private fun persistVehicles() {
        val p = prefs ?: return
        runCatching {
            val snapshot = vehicleByInt.entries.take(400).associate { it.key to it.value }
            p.edit().putString(KEY_VEHICLES, gson.toJson(snapshot)).apply()
        }
    }

    private fun persistBusActiveRoute() {
        val p = prefs ?: return
        runCatching {
            val snapshot = busActiveRoute.entries.take(200).associate { it.key to it.value }
            p.edit().putString(KEY_BUS_ACTIVE_ROUTE, gson.toJson(snapshot)).apply()
        }
    }

    fun syntheticIntId(key: String): Int {
        val hash = key.hashCode() and 0x7FFFFFFF
        return if (hash == 0) 1 else hash
    }

    fun registerRoute(
        chaloRouteId: String,
        routeName: String,
        reverseRouteId: String? = null,
        firstStopName: String? = null,
        lastStopName: String? = null
    ): Int {
        val cleanId = chaloRouteId.trim()
        val id = syntheticIntId("R:$cleanId")
        val existing = routeByInt[id]
        val meta = ChaloRouteMeta(
            chaloRouteId = cleanId,
            routeName = routeName.ifBlank { existing?.routeName.orEmpty() },
            reverseRouteId = reverseRouteId?.takeIf { it.isNotBlank() } ?: existing?.reverseRouteId,
            firstStopName = firstStopName?.takeIf { it.isNotBlank() } ?: existing?.firstStopName,
            lastStopName = lastStopName?.takeIf { it.isNotBlank() } ?: existing?.lastStopName
        )
        routeByInt[id] = meta
        indexRouteName(meta)
        persistRoutes()
        return id
    }

    private fun indexRouteName(meta: ChaloRouteMeta) {
        val key = normalizeName(meta.routeName)
        if (key.isEmpty()) return
        val list = routesByName.computeIfAbsent(key) { mutableListOf() }
        synchronized(list) {
            list.removeAll { it.chaloRouteId == meta.chaloRouteId }
            list.add(meta)
        }
    }

    fun getRouteMeta(routeIntId: Int): ChaloRouteMeta? = routeByInt[routeIntId]

    fun findReverseRoute(meta: ChaloRouteMeta): ChaloRouteMeta? {
        meta.reverseRouteId?.takeIf { it.isNotBlank() }?.let { revId ->
            return routeByInt[syntheticIntId("R:$revId")] ?: ChaloRouteMeta(
                chaloRouteId = revId,
                routeName = meta.routeName
            )
        }
        val candidates = routesByName[normalizeName(meta.routeName)]?.let { synchronized(it) { it.toList() } }.orEmpty()
        return candidates.firstOrNull { candidate ->
            candidate.chaloRouteId != meta.chaloRouteId && (
                (meta.firstStopName != null && candidate.lastStopName != null &&
                    candidate.lastStopName.equals(meta.firstStopName, ignoreCase = true)) ||
                    (meta.lastStopName != null && candidate.firstStopName != null &&
                        candidate.firstStopName.equals(meta.lastStopName, ignoreCase = true)) ||
                    candidates.size == 2
                )
        }
    }

    fun registerStop(
        chaloStopId: String,
        stopName: String,
        lat: Double,
        lon: Double
    ): Int {
        val cleanId = chaloStopId.trim()
        val id = syntheticIntId("S:$cleanId")
        stopByInt[id] = ChaloStopMeta(
            chaloStopId = cleanId,
            stopName = stopName,
            lat = lat,
            lon = lon
        )
        persistStops()
        return id
    }

    fun getStopMeta(stopIntId: Int): ChaloStopMeta? = stopByInt[stopIntId]

    fun registerVehicle(vehicleId: Int?, regNo: String): Int {
        val normalized = normalizeRegNo(regNo)
        val id = vehicleId?.takeIf { it > 0 } ?: syntheticIntId("V:$normalized")
        if (normalized.isNotEmpty()) {
            vehicleByInt[id] = normalized
            persistVehicles()
        }
        return id
    }

    fun getVehicleRegNo(vehicleId: Int): String? = vehicleByInt[vehicleId]

    fun rememberBusActiveRoute(regNo: String, chaloRouteId: String) {
        val key = normalizeRegNo(regNo)
        if (key.isNotEmpty() && chaloRouteId.isNotBlank()) {
            busActiveRoute[key] = chaloRouteId
            persistBusActiveRoute()
        }
    }

    fun getRememberedBusRoute(regNo: String): String? = busActiveRoute[normalizeRegNo(regNo)]

    fun normalizeRegNo(value: String): String =
        value.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    private fun normalizeName(value: String): String =
        value.trim().uppercase(Locale.ROOT)

    fun decodeGooglePolyline(encoded: String): List<LatLng> {
        if (encoded.isBlank()) return emptyList()
        val points = mutableListOf<LatLng>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                if (index >= len) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lat += dLat

            shift = 0
            result = 0
            do {
                if (index >= len) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lng += dLng

            points.add(LatLng(lat / 1E5, lng / 1E5))
        }
        return points
    }
}
