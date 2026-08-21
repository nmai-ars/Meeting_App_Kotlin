package live.videosdk.rtc.android.kotlin.Common.Utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.widget.Toast
import com.androidnetworking.AndroidNetworking
import com.androidnetworking.error.ANError
import com.androidnetworking.interfaces.JSONObjectRequestListener
import live.videosdk.rtc.android.kotlin.BuildConfig
import live.videosdk.rtc.android.kotlin.Common.Listener.ResponseListener
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class NetworkUtils(context: Context) {
    // Use applicationContext to prevent activity memory leaks
    private val appContext = context.applicationContext
    private var activeMeetingSeconds = 0

    private val AUTH_TOKEN: String? = BuildConfig.AUTH_TOKEN
    private val AUTH_URL: String? = BuildConfig.AUTH_URL

    fun isNetworkAvailable(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = manager.activeNetwork ?: return false
            val capabilities = manager.getNetworkCapabilities(network) ?: return false
            return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } else {
            @Suppress("DEPRECATION")
            val networkInfo = manager.activeNetworkInfo
            @Suppress("DEPRECATION")
            return networkInfo != null && networkInfo.isConnected
        }
    }

    fun getToken(responseListener: ResponseListener<String>) {
        if (!AUTH_TOKEN.isNullOrEmpty() && !AUTH_URL.isNullOrEmpty()) {
            Toast.makeText(appContext, "Please Provide only one - either auth_token or auth_url", Toast.LENGTH_SHORT).show()
            return
        }

        if (!AUTH_TOKEN.isNullOrEmpty()) {
            responseListener.onResponse(AUTH_TOKEN)
            return
        }

        if (!AUTH_URL.isNullOrEmpty()) {
            AndroidNetworking.get("$AUTH_URL/get-token")
                .build()
                .getAsJSONObject(object : JSONObjectRequestListener {
                    override fun onResponse(response: JSONObject) {
                        try {
                            val token = response.getString("token")
                            responseListener.onResponse(token)
                        } catch (e: JSONException) {
                            e.printStackTrace()
                        }
                    }

                    override fun onError(anError: ANError) {
                        anError.printStackTrace()
                        Toast.makeText(appContext, anError.errorDetail, Toast.LENGTH_SHORT).show()
                    }
                })
            return
        }
        Toast.makeText(appContext, "Please Provide auth_token or auth_url", Toast.LENGTH_SHORT).show()
    }

    fun createMeeting(token: String?, meetingEventListener: ResponseListener<String>) {
        AndroidNetworking.post("https://api.videosdk.live/v2/rooms")
            .addHeaders("Authorization", token)
            .build()
            .getAsJSONObject(object : JSONObjectRequestListener {
                override fun onResponse(response: JSONObject) {
                    try {
                        val meetingId = response.getString("roomId")
                        meetingEventListener.onResponse(meetingId)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                override fun onError(anError: ANError) {
                    Toast.makeText(
                        appContext,
                        "HTTP ${anError.errorCode}",
                        Toast.LENGTH_LONG
                    ).show()

                    android.util.Log.e("VIDEO_SDK", "CODE=${anError.errorCode}")
                    android.util.Log.e("VIDEO_SDK", "DETAIL=${anError.errorDetail}")
                    android.util.Log.e("VIDEO_SDK", "BODY=${anError.errorBody}")
                }
            })
    }

    fun joinMeeting(token: String?, roomId: String, meetingEventListener: ResponseListener<String>) {
        AndroidNetworking.get("https://api.videosdk.live/v2/rooms/validate/$roomId")
            .addHeaders("Authorization", token)
            .build()
            .getAsJSONObject(object : JSONObjectRequestListener {
                override fun onResponse(response: JSONObject) {
                    meetingEventListener.onResponse(roomId)
                }

                override fun onError(anError: ANError) {
                    anError.printStackTrace()
                    try {
                        val errorRes = JSONObject(anError.errorBody)
                        Toast.makeText(appContext, errorRes.getString("error"), Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(appContext, "Invalid room ID", Toast.LENGTH_SHORT).show()
                    }
                }
            })
    }

    fun fetchMeetingTime(meetingId: String, token: String?, responseListener: ResponseListener<Int>) {
        AndroidNetworking.get("https://api.videosdk.live/v2/sessions/?roomId=$meetingId")
            .addHeaders("Authorization", token)
            .build()
            .getAsJSONObject(object : JSONObjectRequestListener {
                override fun onResponse(response: JSONObject) {
                    try {
                        val jsonArray = response.getJSONArray("data")
                        if (jsonArray.length() == 0) return

                        val startMeetingTime = jsonArray.getJSONObject(0).getString("start")

                        // Fallback parsing that works across all Android API versions
                        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
                        format.timeZone = TimeZone.getTimeZone("UTC")
                        val startMeetingDate = format.parse(startMeetingTime) ?: return

                        val currentTime = Calendar.getInstance().time
                        val differenceInMillis = currentTime.time - startMeetingDate.time

                        // Safe conversion to seconds
                        activeMeetingSeconds = (differenceInMillis / 1000).toInt()

                        responseListener.onResponse(activeMeetingSeconds)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                override fun onError(anError: ANError) {
                    anError.printStackTrace()
                    Toast.makeText(appContext, anError.message, Toast.LENGTH_SHORT).show()
                }
            })
    }
}