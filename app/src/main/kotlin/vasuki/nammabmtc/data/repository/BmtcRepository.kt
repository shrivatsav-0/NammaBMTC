package vasuki.nammabmtc.data.repository

import android.util.LruCache
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import vasuki.nammabmtc.data.api.ApiClient
import vasuki.nammabmtc.data.api.BmtcApiException
import vasuki.nammabmtc.data.api.BmtcApiService
import vasuki.nammabmtc.data.api.CrtsLiveClient
import vasuki.nammabmtc.data.api.OpenBmtcApiService
import vasuki.nammabmtc.data.api.OpenBmtcClient
import vasuki.nammabmtc.data.cache.ChaloRouteMeta
import vasuki.nammabmtc.data.cache.OpenBmtcIdRegistry
import vasuki.nammabmtc.data.cache.VehicleFleetCache
import vasuki.nammabmtc.data.model.ActiveBusItem
import vasuki.nammabmtc.data.model.ChaloItineraryDto
import vasuki.nammabmtc.data.model.ChaloRouteDetailDto
import vasuki.nammabmtc.data.model.ChaloRouteSearchDto
import vasuki.nammabmtc.data.model.ChaloTripPlannerRequest
import vasuki.nammabmtc.data.model.ChaloVehicleLocationResponse
import vasuki.nammabmtc.data.model.CrtsLiveRecord
import vasuki.nammabmtc.data.model.LiveLocationItem
import vasuki.nammabmtc.data.model.RouteDetailsResponse
import vasuki.nammabmtc.data.model.RouteDirectionData
import vasuki.nammabmtc.data.model.RouteLegItem
import vasuki.nammabmtc.data.model.RouteSearchItem
import vasuki.nammabmtc.data.model.RouteStopDetail
import vasuki.nammabmtc.data.model.RouteStopItem
import vasuki.nammabmtc.data.model.StopSearchItem
import vasuki.nammabmtc.data.model.VehicleItem
import vasuki.nammabmtc.data.model.VehicleTripDetailsResponse
import vasuki.nammabmtc.domain.RouteGeometrySanitizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BmtcRepository(
    @Suppress("UNUSED_PARAMETER")
    private val api: BmtcApiService = ApiClient.service,
    private val openApi: OpenBmtcApiService = OpenBmtcClient.service
) {
    private val waypointsCache = LruCache<Int, List<LatLng>>(80)
    private val routeDetailsCache = LruCache<String, ChaloRouteDetailDto>(80)
    private val stopRoutesCache = LruCache<String, List<String>>(50)
    private val allRoutesMutex = Mutex()

    @Volatile
    private var cachedAllRoutes: List<ChaloRouteSearchDto>? = null

    @Volatile
    private var cachedAllRoutesDay: String? = null

    suspend fun getRouteWaypoints(routeId: Int): Result<List<LatLng>> = apiResult {
        waypointsCache.get(routeId)?.let { return@apiResult it }

        val meta = OpenBmtcIdRegistry.getRouteMeta(routeId)
            ?: return@apiResult emptyList()
        val detail = fetchRouteDetailCached(meta.chaloRouteId)
            ?: return@apiResult emptyList()
        cachePolyline(routeId, detail.polyline)
    }

    suspend fun searchVehicle(regNo: String): Result<List<VehicleItem>> = apiResult {
        val cleanQuery = OpenBmtcIdRegistry.normalizeRegNo(regNo)
        if (cleanQuery.isEmpty()) return@apiResult emptyList()

        val localMatches = VehicleFleetCache.find(regNo)
        if (!localMatches.isNullOrEmpty()) {
            return@apiResult localMatches.map { item ->
                val resolvedId = OpenBmtcIdRegistry.registerVehicle(
                    item.vehicleId,
                    item.vehicleRegNo.orEmpty()
                )
                item.copy(vehicleId = resolvedId)
            }
        }

        if (PLATE_LOOKUP_REGEX.matches(cleanQuery)) {
            val location = fetchVehicleLocationOrNull(cleanQuery)
            if (location?.latestPoint?.latitude != null && location.latestPoint.longitude != null) {
                val id = OpenBmtcIdRegistry.registerVehicle(null, cleanQuery)
                return@apiResult listOf(
                    VehicleItem(
                        vehicleId = id,
                        vehicleRegNo = cleanQuery,
                        responseCode = 200
                    )
                )
            }
            return@apiResult emptyList()
        }

        if (localMatches != null) {
            return@apiResult emptyList()
        }

        throw BmtcApiException("Enter a full bus plate like KA57F0384 when fleet directory is offline.")
    }

    suspend fun getVehicleTripDetails(vehicleId: Int): Result<VehicleTripDetailsResponse> = apiResult {
        val regNo = OpenBmtcIdRegistry.getVehicleRegNo(vehicleId)
            ?: VehicleFleetCache.findById(vehicleId)?.vehicleRegNo
            ?: throw BmtcApiException("Vehicle registration number not found.")
        val cleanBusNo = OpenBmtcIdRegistry.normalizeRegNo(regNo)

        val loc = fetchVehicleLocationOrNull(cleanBusNo)
        val point = loc?.latestPoint
        if (point?.latitude == null || point.longitude == null) {
            throw BmtcApiException("Live GPS is not currently reporting for $cleanBusNo.")
        }

        val (activeRouteId, liveRecord) = resolveBusActiveRouteAndRecord(cleanBusNo, loc.nextStopId)
        val routeDetail = activeRouteId?.let { fetchRouteDetailCached(it) }

        val routeIntId = activeRouteId?.let { chaloId ->
            OpenBmtcIdRegistry.registerRoute(
                chaloRouteId = chaloId,
                routeName = routeDetail?.routeName ?: liveRecord?.routeName.orEmpty(),
                reverseRouteId = routeDetail?.reverseRouteId,
                firstStopName = routeDetail?.firstStop?.stopName,
                lastStopName = routeDetail?.lastStop?.stopName
            )
        }
        if (routeIntId != null) {
            cachePolyline(routeIntId, routeDetail?.polyline)
        }

        val stops = routeDetail?.stopSequenceWithDetails.orEmpty()
        val sourceName = routeDetail?.firstStop?.stopName
            ?: stops.firstOrNull()?.stopName
        val destName = liveRecord?.destination?.takeIf { it.isNotBlank() }
            ?: routeDetail?.lastStop?.stopName
            ?: stops.lastOrNull()?.stopName
        val routeNo = routeDetail?.routeName?.takeIf { it.isNotBlank() }
            ?: liveRecord?.routeName
            ?: ""

        val nextStopChaloId = liveRecord?.nextStopId ?: loc.nextStopId
        val prevStopChaloId = liveRecord?.previousStopId ?: liveRecord?.lastStopId
        val nextStopName = stops.firstOrNull { it.stopId == nextStopChaloId }?.stopName
            ?: liveRecord?.nextStopId
        val prevStopName = stops.firstOrNull { it.stopId == prevStopChaloId }?.stopName
        val etaSeconds = liveRecord?.etaSeconds
        val timestampMillis = liveRecord?.timestampMillis ?: point.timestampMillis ?: System.currentTimeMillis()
        val formattedRefresh = formatTimestamp(timestampMillis)
        val nextArrivalTime = if (etaSeconds != null && etaSeconds >= 0L) {
            formatTimeOfDayMillis(System.currentTimeMillis() + etaSeconds * 1000L)
        } else null

        val routeStops = stops.mapIndexed { index, stop ->
            val stopIdStr = stop.stopId.orEmpty()
            val stopIntId = if (stopIdStr.isNotEmpty() && stop.stopLat != null && stop.stopLon != null) {
                OpenBmtcIdRegistry.registerStop(stopIdStr, stop.stopName.orEmpty(), stop.stopLat, stop.stopLon)
            } else {
                stop.shortId
            }
            val isNextStop = nextStopChaloId != null && stopIdStr == nextStopChaloId
            RouteStopItem(
                rowId = index + 1,
                routeNo = routeNo,
                routeId = routeIntId,
                routeName = routeNo,
                busNo = cleanBusNo,
                sourceStation = sourceName,
                destinationStation = destName,
                serviceType = routeDetail?.serviceClasses?.firstOrNull(),
                lastUpdatedAt = formattedRefresh,
                stationName = stop.stopName,
                stationId = stopIntId,
                actualArrivalTime = if (isNextStop) nextArrivalTime else null,
                etaStatus = if (isNextStop && etaSeconds != null) formatEtaBadge(etaSeconds) else null,
                latitude = stop.stopLat,
                longitude = stop.stopLon,
                currentStop = prevStopName,
                lastStop = destName,
                nextStop = nextStopName
            )
        }

        val liveItem = LiveLocationItem(
            latitude = point.latitude,
            longitude = point.longitude,
            location = nextStopName,
            lastRefreshOn = formattedRefresh,
            nextStop = nextStopName,
            previousStop = prevStopName,
            vehicleId = vehicleId,
            vehicleNumber = cleanBusNo,
            routeNo = routeNo.takeIf { it.isNotBlank() },
            serviceType = routeDetail?.serviceClasses?.firstOrNull(),
            heading = loc.bearing ?: liveRecord?.bearing,
            tripStatus = point.speedKmh,
            lastReceivedDateTimeFlag = 0
        )

        VehicleTripDetailsResponse(
            routeDetails = routeStops,
            liveLocation = listOf(liveItem),
            message = "Success",
            isSuccess = true,
            responseCode = 200
        )
    }

    suspend fun searchRoute(query: String): Result<List<RouteSearchItem>> = apiResult {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@apiResult emptyList()

        val searchResp = openApi.search(
            query = cleanQuery,
            meta = OpenBmtcClient.metaJson,
            day = OpenBmtcClient.currentDayName()
        )
        var rawRoutes = searchResp.data?.routes.orEmpty()

        if (rawRoutes.isEmpty()) {
            rawRoutes = searchInAllRoutesDirectory(cleanQuery)
        }

        if (rawRoutes.isEmpty()) return@apiResult emptyList()

        val items = mutableListOf<RouteSearchItem>()
        val seenNames = HashSet<String>()
        for (dto in rawRoutes) {
            val routeId = dto.routeId?.takeIf { it.isNotBlank() } ?: continue
            val routeName = dto.routeName?.takeIf { it.isNotBlank() } ?: continue
            val parentIntId = OpenBmtcIdRegistry.registerRoute(
                chaloRouteId = routeId,
                routeName = routeName,
                firstStopName = dto.firstStopName,
                lastStopName = dto.lastStopName
            )
            val normName = routeName.trim().uppercase(Locale.ROOT)
            if (seenNames.add(normName)) {
                items.add(RouteSearchItem(routeNo = routeName, routeParentId = parentIntId))
            }
        }
        items
    }

    suspend fun getRouteDetails(routeParentId: Int): Result<RouteDetailsResponse> = apiResult {
        val upMeta = OpenBmtcIdRegistry.getRouteMeta(routeParentId)
            ?: throw BmtcApiException("Route identifier not found. Please search the route again.")

        val day = OpenBmtcClient.currentDayName()
        val metaJson = OpenBmtcClient.metaJson

        val initialUpDetail = fetchRouteDetailCached(upMeta.chaloRouteId)
            ?: throw BmtcApiException("Unable to load route details right now.")

        val updatedUpMeta = upMeta.copy(
            routeName = initialUpDetail.routeName ?: upMeta.routeName,
            reverseRouteId = initialUpDetail.reverseRouteId?.takeIf { it.isNotBlank() } ?: upMeta.reverseRouteId,
            firstStopName = initialUpDetail.firstStop?.stopName ?: upMeta.firstStopName,
            lastStopName = initialUpDetail.lastStop?.stopName ?: upMeta.lastStopName
        )
        OpenBmtcIdRegistry.registerRoute(
            chaloRouteId = updatedUpMeta.chaloRouteId,
            routeName = updatedUpMeta.routeName,
            reverseRouteId = updatedUpMeta.reverseRouteId,
            firstStopName = updatedUpMeta.firstStopName,
            lastStopName = updatedUpMeta.lastStopName
        )

        var downMeta = OpenBmtcIdRegistry.findReverseRoute(updatedUpMeta)
        if (downMeta == null && updatedUpMeta.routeName.isNotBlank()) {
            // Check directory for reverse direction when reverse_routeId is absent
            val dirMatches = runCatching { searchInAllRoutesDirectory(updatedUpMeta.routeName) }.getOrDefault(emptyList())
            for (entry in dirMatches) {
                val rId = entry.routeId ?: continue
                val rName = entry.routeName ?: continue
                OpenBmtcIdRegistry.registerRoute(
                    chaloRouteId = rId,
                    routeName = rName,
                    firstStopName = entry.firstStopName,
                    lastStopName = entry.lastStopName
                )
            }
            downMeta = OpenBmtcIdRegistry.findReverseRoute(updatedUpMeta)
        }

        val (downDetail, crtsMap) = coroutineScope {
            val downDeferred = if (downMeta != null) {
                async { fetchRouteDetailCached(downMeta.chaloRouteId) }
            } else null

            val refs = buildList {
                add("routes:${updatedUpMeta.chaloRouteId}")
                if (downMeta != null) add("routes:${downMeta.chaloRouteId}")
            }
            val crtsDeferred = async {
                runCatching { CrtsLiveClient.fetchOnce(refs) }.getOrDefault(emptyMap())
            }
            Pair(downDeferred?.await(), crtsDeferred.await())
        }

        val upIntId = routeParentId
        cachePolyline(upIntId, initialUpDetail.polyline)
        val upDirectionData = buildRouteDirectionData(
            routeIntId = upIntId,
            chaloRouteId = updatedUpMeta.chaloRouteId,
            detail = initialUpDetail,
            liveRecords = crtsMap["routes:${updatedUpMeta.chaloRouteId}"].orEmpty()
        )

        val downDirectionData = if (downMeta != null && downDetail != null) {
            val downIntId = OpenBmtcIdRegistry.registerRoute(
                chaloRouteId = downMeta.chaloRouteId,
                routeName = downDetail.routeName ?: updatedUpMeta.routeName,
                reverseRouteId = updatedUpMeta.chaloRouteId,
                firstStopName = downDetail.firstStop?.stopName,
                lastStopName = downDetail.lastStop?.stopName
            )
            cachePolyline(downIntId, downDetail.polyline)
            buildRouteDirectionData(
                routeIntId = downIntId,
                chaloRouteId = downMeta.chaloRouteId,
                detail = downDetail,
                liveRecords = crtsMap["routes:${downMeta.chaloRouteId}"].orEmpty()
            )
        } else null

        RouteDetailsResponse(
            up = upDirectionData,
            down = downDirectionData,
            message = "Success",
            isSuccess = true,
            responseCode = 200
        )
    }

    suspend fun searchStops(query: String): Result<List<StopSearchItem>> = apiResult {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@apiResult emptyList()

        val resp = openApi.search(
            query = cleanQuery,
            meta = OpenBmtcClient.metaJson,
            day = OpenBmtcClient.currentDayName()
        )

        val stops = resp.data?.stopsAndPlaces.orEmpty()
            .filter { it.resultType.equals("STOP", ignoreCase = true) && !it.stopId.isNullOrBlank() }

        stops.mapNotNull { stop ->
            val chaloId = stop.stopId ?: return@mapNotNull null
            val name = stop.stopName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val lat = stop.stopLat ?: return@mapNotNull null
            val lon = stop.stopLon ?: return@mapNotNull null
            val stopIntId = OpenBmtcIdRegistry.registerStop(chaloId, name, lat, lon)
            StopSearchItem(
                routeId = stopIntId,
                routeName = name,
                centerLat = lat,
                centerLon = lon,
                routeTypeId = stop.stationType,
                routeNo = null
            )
        }
    }

    suspend fun getNearbyStops(lat: Double, lon: Double): Result<List<StopSearchItem>> = apiResult {
        val stops = openApi.getNearbyStops(lat = lat, lon = lon)
        stops.mapNotNull { stop ->
            val chaloId = stop.stopId ?: return@mapNotNull null
            val name = stop.stopName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val sLat = stop.stopLat ?: return@mapNotNull null
            val sLon = stop.stopLon ?: return@mapNotNull null
            val stopIntId = OpenBmtcIdRegistry.registerStop(chaloId, name, sLat, sLon)
            StopSearchItem(
                routeId = stopIntId,
                routeName = name,
                centerLat = sLat,
                centerLon = sLon,
                routeTypeId = "BUS",
                routeNo = null
            )
        }
    }

    suspend fun getStopBusEtaMinutes(
        stationId: Int,
        routeId: Int,
        busRegNo: String
    ): Result<Long?> = apiResult {
        val stopMeta = OpenBmtcIdRegistry.getStopMeta(stationId) ?: return@apiResult null
        val routeMeta = OpenBmtcIdRegistry.getRouteMeta(routeId) ?: return@apiResult null
        val cleanBus = OpenBmtcIdRegistry.normalizeRegNo(busRegNo)
        if (cleanBus.isEmpty()) return@apiResult null

        val ref = "etas:${stopMeta.chaloStopId}:${routeMeta.chaloRouteId}"
        val crts = CrtsLiveClient.fetchOnce(listOf(ref))
        val rec = crts[ref]?.values?.firstOrNull {
            OpenBmtcIdRegistry.normalizeRegNo(it.vehicleNo.orEmpty()) == cleanBus
        } ?: return@apiResult null

        val etaSec = rec.etaSeconds ?: return@apiResult null
        when {
            etaSec < 0L -> -1L
            etaSec <= 25L -> 0L
            else -> ((etaSec + 30L) / 60L).coerceAtLeast(1L)
        }
    }

    suspend fun planTrip(fromStop: StopSearchItem, toStop: StopSearchItem): Result<List<List<RouteLegItem>>> = apiResult {
        val fromMeta = fromStop.routeId?.let { OpenBmtcIdRegistry.getStopMeta(it) }
        val toMeta = toStop.routeId?.let { OpenBmtcIdRegistry.getStopMeta(it) }

        val fromLat = fromMeta?.lat ?: fromStop.centerLat ?: 0.0
        val fromLon = fromMeta?.lon ?: fromStop.centerLon ?: 0.0
        val toLat = toMeta?.lat ?: toStop.centerLat ?: 0.0
        val toLon = toMeta?.lon ?: toStop.centerLon ?: 0.0

        if (fromLat == 0.0 || toLat == 0.0) {
            throw BmtcApiException("Invalid stop selection. Please pick valid stops from suggestions.")
        }

        val request = ChaloTripPlannerRequest(
            fromLat = fromLat,
            fromLon = fromLon,
            fromStopId = fromMeta?.chaloStopId ?: fromStop.routeNo,
            startTimeMillis = System.currentTimeMillis(),
            toLat = toLat,
            toLon = toLon,
            toStopId = toMeta?.chaloStopId ?: toStop.routeNo,
            transitMode = "bus"
        )

        val response = openApi.planTrip(request = request)
        val itineraries = response.payload?.itineraries.orEmpty()
            .ifEmpty { response.payload?.nearbyItineraries.orEmpty() }

        val cal = java.util.Calendar.getInstance()
        val nowSecondsOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY) * 3600L +
            cal.get(java.util.Calendar.MINUTE) * 60L +
            cal.get(java.util.Calendar.SECOND)

        val sorted = itineraries.sortedBy { itinerary ->
            val start = itinerary.legs?.firstOrNull()?.startTimeSeconds ?: Long.MAX_VALUE
            val wrapped = if (start < nowSecondsOfDay - 300L) 1 else 0
            wrapped * 1_000_000_000L + start
        }

        sorted.mapNotNull(::mapItinerary)
    }

    private fun mapItinerary(itinerary: ChaloItineraryDto): List<RouteLegItem>? {
        val legs = itinerary.legs.orEmpty()
        if (legs.isEmpty()) return null
        val totalDurationStr = formatDurationColon(itinerary.travelTimeSeconds)
        val fareByLeg = mutableMapOf<Int, Double>()
        itinerary.fares.orEmpty().forEach { fare ->
            val amt = fare.defaultFare ?: return@forEach
            fare.legIndex.orEmpty().forEach { idx -> fareByLeg[idx] = amt }
        }

        return legs.mapIndexed { index, leg ->
            val routeChaloId = leg.routeId.orEmpty()
            val routeName = leg.routeName.orEmpty()
            val routeIntId = if (routeChaloId.isNotBlank() && routeName.isNotBlank()) {
                OpenBmtcIdRegistry.registerRoute(
                    chaloRouteId = routeChaloId,
                    routeName = routeName,
                    firstStopName = leg.firstStop?.stopName ?: leg.startPlaceName,
                    lastStopName = leg.lastStop?.stopName ?: leg.endPlaceName
                )
            } else null

            val fromStopInt = leg.firstStopId?.let { sId ->
                val fLat = leg.fromLat ?: leg.firstStop?.stopLat ?: 0.0
                val fLon = leg.fromLon ?: leg.firstStop?.stopLon ?: 0.0
                OpenBmtcIdRegistry.registerStop(sId, leg.startPlaceName.orEmpty(), fLat, fLon)
            }
            val toStopInt = leg.lastStopId?.let { sId ->
                val tLat = leg.toLat ?: leg.lastStop?.stopLat ?: 0.0
                val tLon = leg.toLon ?: leg.lastStop?.stopLon ?: 0.0
                OpenBmtcIdRegistry.registerStop(sId, leg.endPlaceName.orEmpty(), tLat, tLon)
            }

            RouteLegItem(
                approxFare = fareByLeg[index] ?: if (legs.size == 1) itinerary.totalFare else null,
                busNo = routeName.takeIf { it.isNotBlank() },
                distance = leg.distanceMeters?.let { it / 1000.0 },
                duration = formatDurationColon(leg.travelTimeSeconds),
                etaFromStation = formatSecondsSinceMidnight(leg.startTimeSeconds),
                etaToStation = formatSecondsSinceMidnight(leg.endTimeSeconds),
                fromLatitude = leg.fromLat ?: leg.firstStop?.stopLat,
                fromLongitude = leg.fromLon ?: leg.firstStop?.stopLon,
                fromStationId = fromStopInt,
                fromStationName = leg.startPlaceName ?: leg.firstStop?.stopName,
                toLatitude = leg.toLat ?: leg.lastStop?.stopLat,
                toLongitude = leg.toLon ?: leg.lastStop?.stopLon,
                toStationId = toStopInt,
                toStationName = leg.endPlaceName ?: leg.lastStop?.stopName,
                routeId = routeIntId,
                routeNo = routeName.takeIf { it.isNotBlank() },
                routeParentId = routeIntId,
                totalDuration = totalDurationStr
            )
        }
    }

    private fun buildRouteDirectionData(
        routeIntId: Int,
        chaloRouteId: String,
        detail: ChaloRouteDetailDto,
        liveRecords: Map<String, CrtsLiveRecord>
    ): RouteDirectionData {
        val routeName = detail.routeName.orEmpty()
        val stopsSeq = detail.stopSequenceWithDetails.orEmpty()
        val fromName = detail.firstStop?.stopName ?: stopsSeq.firstOrNull()?.stopName
        val toName = detail.lastStop?.stopName ?: stopsSeq.lastOrNull()?.stopName
        val serviceType = detail.serviceClasses?.firstOrNull()

        val mappedStops = stopsSeq.map { stop ->
            val sId = stop.stopId.orEmpty()
            val stopIntId = if (sId.isNotEmpty() && stop.stopLat != null && stop.stopLon != null) {
                OpenBmtcIdRegistry.registerStop(sId, stop.stopName.orEmpty(), stop.stopLat, stop.stopLon)
            } else {
                stop.shortId
            }
            RouteStopDetail(
                routeId = routeIntId,
                stationId = stopIntId,
                stationName = stop.stopName,
                from = fromName,
                to = toName,
                routeNo = routeName,
                centerLat = stop.stopLat,
                centerLong = stop.stopLon
            )
        }

        val mappedBuses = liveRecords.values.mapNotNull { rec ->
            val regNo = rec.vehicleNo?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val busIntId = OpenBmtcIdRegistry.registerVehicle(null, regNo)
            OpenBmtcIdRegistry.rememberBusActiveRoute(regNo, chaloRouteId)
            ActiveBusItem(
                vehicleId = busIntId,
                vehicleNumber = regNo,
                serviceType = serviceType,
                centerLat = rec.latitude,
                centerLong = rec.longitude,
                heading = rec.bearing,
                eta = rec.etaSeconds?.let(::formatEtaBadge),
                lastRefreshOn = rec.timestampMillis?.let(::formatTimestamp),
                lastReceivedDateTimeFlag = 0
            )
        }

        return RouteDirectionData(
            stops = mappedStops,
            activeBuses = mappedBuses
        )
    }

    private suspend fun resolveBusActiveRouteAndRecord(
        cleanBusNo: String,
        nextStopId: String?
    ): Pair<String?, CrtsLiveRecord?> {
        val rememberedRoute = OpenBmtcIdRegistry.getRememberedBusRoute(cleanBusNo)
        if (!rememberedRoute.isNullOrBlank()) {
            val crts = runCatching { CrtsLiveClient.fetchOnce(listOf("routes:$rememberedRoute")) }
                .getOrDefault(emptyMap())
            val match = crts["routes:$rememberedRoute"]?.values?.firstOrNull {
                OpenBmtcIdRegistry.normalizeRegNo(it.vehicleNo.orEmpty()) == cleanBusNo
            }
            if (match != null) return Pair(rememberedRoute, match)
        }

        if (!nextStopId.isNullOrBlank()) {
            val routeIdsAtStop = fetchRouteIdsAtStop(nextStopId)
            if (routeIdsAtStop.isNotEmpty()) {
                val refs = routeIdsAtStop.take(45).map { "etas:$nextStopId:$it" }
                val crts = runCatching { CrtsLiveClient.fetchOnce(refs) }.getOrDefault(emptyMap())
                for ((ref, records) in crts) {
                    val match = records.values.firstOrNull {
                        OpenBmtcIdRegistry.normalizeRegNo(it.vehicleNo.orEmpty()) == cleanBusNo
                    }
                    if (match != null) {
                        val routeId = ref.substringAfterLast(':')
                        OpenBmtcIdRegistry.rememberBusActiveRoute(cleanBusNo, routeId)
                        return Pair(routeId, match)
                    }
                }
            }
        }

        return Pair(rememberedRoute, null)
    }

    private suspend fun fetchRouteIdsAtStop(stopId: String): List<String> {
        stopRoutesCache.get(stopId)?.let { return it }
        val entries = runCatching {
            openApi.getStopDetails(
                stopId = stopId,
                day = OpenBmtcClient.currentDayName(),
                meta = OpenBmtcClient.metaJson
            )
        }.getOrDefault(emptyList())
        val routeIds = entries.mapNotNull { it.trip?.routeId?.takeIf { id -> id.isNotBlank() } }.distinct()
        if (routeIds.isNotEmpty()) {
            stopRoutesCache.put(stopId, routeIds)
        }
        return routeIds
    }

    private suspend fun fetchRouteDetailCached(chaloRouteId: String): ChaloRouteDetailDto? {
        routeDetailsCache.get(chaloRouteId)?.let { return it }
        val resp = openApi.getRouteDetails(
            routeId = chaloRouteId,
            day = OpenBmtcClient.currentDayName(),
            meta = OpenBmtcClient.metaJson
        )
        val detail = resp.route
        if (detail != null) {
            routeDetailsCache.put(chaloRouteId, detail)
        }
        return detail
    }

    private suspend fun searchInAllRoutesDirectory(query: String): List<ChaloRouteSearchDto> {
        val day = OpenBmtcClient.currentDayName()
        val directory = allRoutesMutex.withLock {
            if (cachedAllRoutes != null && cachedAllRoutesDay == day) {
                cachedAllRoutes!!
            } else {
                val loaded = openApi.getAllRoutes(day = day)
                cachedAllRoutes = loaded
                cachedAllRoutesDay = day
                loaded
            }
        }
        val qClean = query.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        if (qClean.isEmpty()) return emptyList()

        val exact = mutableListOf<ChaloRouteSearchDto>()
        val prefix = mutableListOf<ChaloRouteSearchDto>()
        val contains = mutableListOf<ChaloRouteSearchDto>()
        for (entry in directory) {
            val rClean = entry.routeName.orEmpty().uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
            when {
                rClean == qClean -> exact.add(entry)
                rClean.startsWith(qClean) -> prefix.add(entry)
                rClean.contains(qClean) -> contains.add(entry)
            }
        }
        return (exact + prefix + contains).take(30)
    }

    private suspend fun fetchVehicleLocationOrNull(cleanBusNo: String): ChaloVehicleLocationResponse? {
        val response = openApi.getVehicleLocationRaw(busNo = cleanBusNo)
        if (!response.isSuccessful) {
            if (response.code() in 500..599) {
                throw BmtcApiException("Live GPS service is temporarily unavailable (${response.code()}).")
            }
            return null
        }
        val bodyStr = response.body()?.string()?.trim().orEmpty()
        if (bodyStr.isEmpty() || bodyStr == "null") return null
        return runCatching {
            OpenBmtcClient.gson.fromJson(bodyStr, ChaloVehicleLocationResponse::class.java)
        }.getOrNull()
    }

    private fun cachePolyline(routeIntId: Int, encodedPolyline: String?): List<LatLng> {
        val existing = waypointsCache.get(routeIntId)
        if (existing != null) return existing
        if (encodedPolyline.isNullOrBlank()) return emptyList()
        val decoded = OpenBmtcIdRegistry.decodeGooglePolyline(encodedPolyline)
        val sanitized = RouteGeometrySanitizer.sanitizeWaypoints(decoded)
        if (sanitized.isNotEmpty()) {
            waypointsCache.put(routeIntId, sanitized)
        }
        return sanitized
    }

    private suspend fun <T> apiResult(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun formatEtaBadge(etaSeconds: Long): String {
        if (etaSeconds <= 45L) return "Due"
        val minutes = ((etaSeconds + 30L) / 60L).coerceAtLeast(1L)
        return "$minutes min"
    }

    private fun formatTimestamp(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(millis))

    private fun formatTimeOfDayMillis(millis: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))

    private fun formatDurationColon(seconds: Long?): String? {
        val totalMin = seconds?.let { ((it + 30L) / 60L).coerceAtLeast(1L) } ?: return null
        val hours = totalMin / 60L
        val mins = totalMin % 60L
        return String.format(Locale.US, "%02d:%02d", hours, mins)
    }

    private fun formatSecondsSinceMidnight(secondsSinceMidnight: Long?): String? {
        val sec = secondsSinceMidnight ?: return null
        if (sec < 0L) return null
        val totalMin = (sec / 60L) % (24L * 60L)
        val hours = totalMin / 60L
        val mins = totalMin % 60L
        return String.format(Locale.US, "%02d:%02d", hours, mins)
    }

    companion object {
        private val PLATE_LOOKUP_REGEX = Regex("^KA\\d{2}[A-Z]{1,3}\\d{1,4}$")
    }
}
