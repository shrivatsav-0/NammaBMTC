package vasuki.nammabmtc.data.api

import android.os.Build
import com.google.gson.Gson
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object OpenBmtcClient {
    private const val BASE_URL = "https://production.zophop.com/"

    val gson: Gson by lazy { Gson() }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    val service: OpenBmtcApiService by lazy {
        retrofit.create(OpenBmtcApiService::class.java)
    }

    val metaJson: String by lazy {
        val sdkInt = Build.VERSION.SDK_INT.takeIf { it > 0 } ?: 35
        "{\"city\":\"bengaluru\",\"osVersion\":$sdkInt,\"language\":\"en\",\"androidModel\":\"generic-client\",\"androidVersionCode\":1340}"
    }

    fun currentDayName(): String =
        SimpleDateFormat("EEEE", Locale.US).format(Date())
}
