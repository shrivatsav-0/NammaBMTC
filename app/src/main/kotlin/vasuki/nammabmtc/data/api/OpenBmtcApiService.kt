package vasuki.nammabmtc.data.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import vasuki.nammabmtc.data.model.ChaloNearbyStopDto
import vasuki.nammabmtc.data.model.ChaloRouteDetailsResponse
import vasuki.nammabmtc.data.model.ChaloRouteSearchDto
import vasuki.nammabmtc.data.model.ChaloSearchResponse
import vasuki.nammabmtc.data.model.ChaloStopTripEntry
import vasuki.nammabmtc.data.model.ChaloTripPlannerRequest
import vasuki.nammabmtc.data.model.ChaloTripPlannerResponse

interface OpenBmtcApiService {

    @GET("scheduler_v4/v5/{city}/search")
    suspend fun search(
        @Path("city") city: String = "bengaluru",
        @Query("searchSource") searchSource: String = "HOME_SEARCH",
        @Query("str") query: String,
        @Query("location") location: String = DEFAULT_LOCATION_JSON,
        @Query("meta") meta: String,
        @Query("day") day: String,
        @Query("station_type") stationType: String = "transit",
        @Query("transitMode") transitMode: String = "bus",
        @Header("searchSourceFlow") searchSourceFlow: String = "HOME_SEARCH"
    ): ChaloSearchResponse

    @GET("scheduler_v4/v4/{city}/autocomplete/route")
    suspend fun getAllRoutes(
        @Path("city") city: String = "bengaluru",
        @Query("day") day: String
    ): List<ChaloRouteSearchDto>

    @GET("scheduler_v4/v4/{city}/routedetails")
    suspend fun getRouteDetails(
        @Path("city") city: String = "bengaluru",
        @Query("route_id") routeId: String,
        @Query("day") day: String,
        @Query("meta") meta: String
    ): ChaloRouteDetailsResponse

    @GET("scheduler_v4/v4/{city}/stopdetails")
    suspend fun getStopDetails(
        @Path("city") city: String = "bengaluru",
        @Query("stop_id") stopId: String,
        @Query("day") day: String,
        @Query("meta") meta: String
    ): List<ChaloStopTripEntry>

    @GET("scheduler_v4/v4/{city}/nearby/stops")
    suspend fun getNearbyStops(
        @Path("city") city: String = "bengaluru",
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("transitMode") transitMode: String = "bus"
    ): List<ChaloNearbyStopDto>

    @POST("scheduler_v4/v6/{city}/tripplanner/bus-wise")
    suspend fun planTrip(
        @Path("city") city: String = "bengaluru",
        @Body request: ChaloTripPlannerRequest
    ): ChaloTripPlannerResponse

    @GET("vasudha/location/{city}/{agency}/bus/{busNo}")
    suspend fun getVehicleLocationRaw(
        @Path("city") city: String = "bengaluru",
        @Path("agency") agency: String = "bmtc",
        @Path("busNo") busNo: String
    ): Response<ResponseBody>

    companion object {
        const val DEFAULT_LOCATION_JSON = "{\"lat\":12.9716,\"lon\":77.5946}"
    }
}
