package vasuki.nammabmtc.data.model

import com.google.gson.annotations.SerializedName

data class ChaloSearchResponse(
    @SerializedName("data")
    val data: ChaloSearchData? = null
)

data class ChaloSearchData(
    @SerializedName("routes")
    val routes: List<ChaloRouteSearchDto>? = null,
    @SerializedName("stopsAndPlaces")
    val stopsAndPlaces: List<ChaloStopOrPlaceDto>? = null
)

data class ChaloRouteSearchDto(
    @SerializedName("route_id")
    val routeId: String? = null,
    @SerializedName("route_name")
    val routeName: String? = null,
    @SerializedName("first_stop_name")
    val firstStopName: String? = null,
    @SerializedName("last_stop_name")
    val lastStopName: String? = null,
    @SerializedName("direction_stop_name")
    val directionStopName: String? = null,
    @SerializedName("agency_name")
    val agencyName: String? = null,
    @SerializedName("spf")
    val serviceClasses: List<String>? = null,
    @SerializedName("match_ratio")
    val matchRatio: Double? = null
)

data class ChaloStopOrPlaceDto(
    @SerializedName("result_type")
    val resultType: String? = null,
    @SerializedName("stop_id")
    val stopId: String? = null,
    @SerializedName("stop_name")
    val stopName: String? = null,
    @SerializedName("stop_lat")
    val stopLat: Double? = null,
    @SerializedName("stop_lon")
    val stopLon: Double? = null,
    @SerializedName("station_type")
    val stationType: String? = null,
    @SerializedName("match_ratio")
    val matchRatio: Double? = null
)

data class ChaloRouteDetailsResponse(
    @SerializedName("route")
    val route: ChaloRouteDetailDto? = null
)

data class ChaloRouteDetailDto(
    @SerializedName("route_id")
    val routeId: String? = null,
    @SerializedName("route_name")
    val routeName: String? = null,
    @SerializedName("reverse_routeId")
    val reverseRouteId: String? = null,
    @SerializedName("direction")
    val direction: String? = null,
    @SerializedName("first_stop")
    val firstStop: ChaloStopDetailDto? = null,
    @SerializedName("last_stop")
    val lastStop: ChaloStopDetailDto? = null,
    @SerializedName("direction_stop")
    val directionStop: ChaloStopDetailDto? = null,
    @SerializedName("spf")
    val serviceClasses: List<String>? = null,
    @SerializedName("polyline")
    val polyline: String? = null,
    @SerializedName("stopSequenceWithDetails")
    val stopSequenceWithDetails: List<ChaloStopDetailDto>? = null
)

data class ChaloStopDetailDto(
    @SerializedName("stop_id")
    val stopId: String? = null,
    @SerializedName("stop_name")
    val stopName: String? = null,
    @SerializedName("stop_lat")
    val stopLat: Double? = null,
    @SerializedName("stop_lon")
    val stopLon: Double? = null,
    @SerializedName("short_id")
    val shortId: Int? = null
)

data class ChaloStopTripEntry(
    @SerializedName("trip")
    val trip: ChaloStopTripInfo? = null
)

data class ChaloStopTripInfo(
    @SerializedName("route_id")
    val routeId: String? = null,
    @SerializedName("route_name")
    val routeName: String? = null,
    @SerializedName("first_stop")
    val firstStop: ChaloStopDetailDto? = null,
    @SerializedName("last_stop")
    val lastStop: ChaloStopDetailDto? = null
)

data class ChaloTripPlannerRequest(
    @SerializedName("fromLat")
    val fromLat: Double,
    @SerializedName("fromLon")
    val fromLon: Double,
    @SerializedName("fromStopId")
    val fromStopId: String? = null,
    @SerializedName("startTimeMillis")
    val startTimeMillis: Long,
    @SerializedName("toLat")
    val toLat: Double,
    @SerializedName("toLon")
    val toLon: Double,
    @SerializedName("toStopId")
    val toStopId: String? = null,
    @SerializedName("transitMode")
    val transitMode: String = "bus"
)

data class ChaloTripPlannerResponse(
    @SerializedName("payload")
    val payload: ChaloTripPayload? = null,
    @SerializedName("status")
    val status: String? = null
)

data class ChaloTripPayload(
    @SerializedName("itineraries")
    val itineraries: List<ChaloItineraryDto>? = null,
    @SerializedName("nearbyItineraries")
    val nearbyItineraries: List<ChaloItineraryDto>? = null
)

data class ChaloItineraryDto(
    @SerializedName("distance")
    val distance: Double? = null,
    @SerializedName("travel_time")
    val travelTimeSeconds: Long? = null,
    @SerializedName("total_fare")
    val totalFare: Double? = null,
    @SerializedName("legs")
    val legs: List<ChaloLegDto>? = null,
    @SerializedName("fares")
    val fares: List<ChaloFareDto>? = null
)

data class ChaloFareDto(
    @SerializedName("default_fare")
    val defaultFare: Double? = null,
    @SerializedName("leg_index")
    val legIndex: List<Int>? = null
)

data class ChaloLegDto(
    @SerializedName("route_id")
    val routeId: String? = null,
    @SerializedName("route_name")
    val routeName: String? = null,
    @SerializedName("mode")
    val mode: String? = null,
    @SerializedName("first_stop_id")
    val firstStopId: String? = null,
    @SerializedName("last_stop_id")
    val lastStopId: String? = null,
    @SerializedName("start_place_name")
    val startPlaceName: String? = null,
    @SerializedName("end_place_name")
    val endPlaceName: String? = null,
    @SerializedName("from_lat")
    val fromLat: Double? = null,
    @SerializedName("from_lon")
    val fromLon: Double? = null,
    @SerializedName("to_lat")
    val toLat: Double? = null,
    @SerializedName("to_lon")
    val toLon: Double? = null,
    @SerializedName("first_stop")
    val firstStop: ChaloStopDetailDto? = null,
    @SerializedName("last_stop")
    val lastStop: ChaloStopDetailDto? = null,
    @SerializedName("start_time")
    val startTimeSeconds: Long? = null,
    @SerializedName("end_time")
    val endTimeSeconds: Long? = null,
    @SerializedName("travel_time")
    val travelTimeSeconds: Long? = null,
    @SerializedName("distance")
    val distanceMeters: Double? = null,
    @SerializedName("frequency")
    val frequencyMinutes: Int? = null,
    @SerializedName("isFrequencyLeg")
    val isFrequencyLeg: Boolean? = null,
    @SerializedName("displayTags")
    val displayTags: List<String>? = null
)

data class ChaloVehicleLocationResponse(
    @SerializedName("lP")
    val latestPoint: ChaloVehiclePoint? = null,
    @SerializedName("bearing")
    val bearing: Float? = null,
    @SerializedName("nS")
    val nextStopId: String? = null,
    @SerializedName("gpsSrc")
    val gpsSource: String? = null,
    @SerializedName("ag")
    val agency: String? = null,
    @SerializedName("ct")
    val city: String? = null,
    @SerializedName("md")
    val mode: String? = null
)

data class ChaloVehiclePoint(
    @SerializedName("lt")
    val latitude: Double? = null,
    @SerializedName("ln")
    val longitude: Double? = null,
    @SerializedName("pSp")
    val speedKmh: Double? = null,
    @SerializedName("tS")
    val timestampMillis: Long? = null
)

data class CrtsSocketMessage(
    @SerializedName("ref")
    val ref: String? = null,
    @SerializedName("requestId")
    val requestId: String? = null,
    @SerializedName("res")
    val res: Map<String, String>? = null
)

data class CrtsLiveRecord(
    @SerializedName("_latitude")
    val latitude: Double? = null,
    @SerializedName("_longitude")
    val longitude: Double? = null,
    @SerializedName("bearing")
    val bearing: Float? = null,
    @SerializedName("sId")
    val nextStopId: String? = null,
    @SerializedName("lSId")
    val lastStopId: String? = null,
    @SerializedName("psId")
    val previousStopId: String? = null,
    @SerializedName("psTime")
    val previousStopTimeMillis: Long? = null,
    @SerializedName("eta")
    val etaSeconds: Long? = null,
    @SerializedName("vNo")
    val vehicleNo: String? = null,
    @SerializedName("_isHalted")
    val isHalted: Boolean? = null,
    @SerializedName("tS")
    val timestampMillis: Long? = null,
    @SerializedName("dist")
    val distanceMeters: Double? = null,
    @SerializedName("dest")
    val destination: String? = null,
    @SerializedName("rN")
    val routeName: String? = null
)

data class ChaloNearbyStopDto(
    @SerializedName("stop_id")
    val stopId: String? = null,
    @SerializedName("stop_name")
    val stopName: String? = null,
    @SerializedName("stop_lat")
    val stopLat: Double? = null,
    @SerializedName("stop_lon")
    val stopLon: Double? = null,
    @SerializedName("distance")
    val distance: Double? = null
)
