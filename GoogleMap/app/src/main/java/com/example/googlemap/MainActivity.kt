package com.example.googlemap

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var map: GoogleMap
    private var currentRoute: Polyline? = null   // 目前畫在地圖上的路線

    // 兩個地點
    private val taipei101 = LatLng(25.033611, 121.565000)
    private val taipeiMainStation = LatLng(25.047924, 121.517081)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // 避免按鈕被系統導覽列擋住
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // 取得地圖
        val mapFragment =
            supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        // 三個按鈕：依交通方式畫不同顏色的路線
        findViewById<Button>(R.id.btnDrive).setOnClickListener { drawRoute("DRIVE", Color.BLUE) }
        findViewById<Button>(R.id.btnWalk).setOnClickListener { drawRoute("WALK", Color.RED) }
        findViewById<Button>(R.id.btnBike).setOnClickListener { drawRoute("BICYCLE", Color.rgb(0, 150, 0)) }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap

        // 標記兩個地點
        map.addMarker(MarkerOptions().position(taipei101).title("台北101"))
        map.addMarker(MarkerOptions().position(taipeiMainStation).title("台北車站"))

        // 移動視角
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(25.04, 121.54), 13f))

        // 定位按鈕（有權限才開）
        enableMyLocation()

        // 一開始先畫走路路線
        drawRoute("WALK", Color.RED)
    }

    // ---------- 定位權限 ----------
    @SuppressLint("MissingPermission")
    private fun enableMyLocation() {
        val fine = ActivityCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ActivityCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fine || coarse) {
            map.isMyLocationEnabled = true
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                0
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 0 &&
            grantResults.any { it == PackageManager.PERMISSION_GRANTED } &&
            ::map.isInitialized
        ) {
            enableMyLocation()
        }
    }

    // ---------- 畫路線 ----------
    private fun drawRoute(mode: String, color: Int) {
        if (!::map.isInitialized) return   // 地圖還沒好就先不畫

        // 從 AndroidManifest.xml 讀取 API 金鑰
        val apiKey = packageManager
            .getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            .metaData?.getString("com.google.android.geo.API_KEY")

        if (apiKey.isNullOrEmpty()) {
            Toast.makeText(this, "找不到 API 金鑰", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            try {
                // 在背景執行緒呼叫 Routes API
                val points = withContext(Dispatchers.IO) { requestRoute(apiKey, mode) }

                if (points.isEmpty()) {
                    Toast.makeText(this@MainActivity, "找不到這種交通方式的路線", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                // 先清掉舊路線，再畫新路線
                currentRoute?.remove()
                currentRoute = map.addPolyline(
                    PolylineOptions()
                        .addAll(points)
                        .color(color)
                        .width(15f)
                )

                // 讓整條路線都在畫面中
                val bounds = LatLngBounds.Builder().apply {
                    points.forEach { include(it) }
                }.build()
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 150))

            } catch (e: Exception) {
                Log.e("Route", "取得路線失敗", e)
                Toast.makeText(this@MainActivity, "取得路線失敗：${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // 呼叫 Google Routes API，回傳路線上的所有座標點
    private fun requestRoute(apiKey: String, mode: String): List<LatLng> {
        val body = JSONObject().apply {
            put("origin", waypoint(taipei101))
            put("destination", waypoint(taipeiMainStation))
            put("travelMode", mode)          // DRIVE / WALK / BICYCLE
            put("languageCode", "zh-TW")
        }

        val conn = URL("https://routes.googleapis.com/directions/v2:computeRoutes")
            .openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("X-Goog-Api-Key", apiKey)
        conn.setRequestProperty("X-Goog-FieldMask", "routes.polyline.encodedPolyline")

        conn.outputStream.use { it.write(body.toString().toByteArray()) }

        val code = conn.responseCode
        val ok = code in 200..299
        val text = (if (ok) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()

        if (!ok) throw Exception("HTTP $code $text")

        val routes = JSONObject(text).optJSONArray("routes") ?: return emptyList()
        if (routes.length() == 0) return emptyList()

        val encoded = routes.getJSONObject(0)
            .getJSONObject("polyline")
            .getString("encodedPolyline")

        return decodePolyline(encoded)
    }

    private fun waypoint(p: LatLng): JSONObject =
        JSONObject().put(
            "location", JSONObject().put(
                "latLng", JSONObject()
                    .put("latitude", p.latitude)
                    .put("longitude", p.longitude)
            )
        )

    // 把 Google 編碼過的折線字串解碼成座標（功能同 PolyUtil.decode）
    private fun decodePolyline(encoded: String): List<LatLng> {
        val poly = ArrayList<LatLng>()
        var index = 0
        var lat = 0
        var lng = 0

        while (index < encoded.length) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            lat += if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)

            shift = 0
            result = 0
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            lng += if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)

            poly.add(LatLng(lat / 1E5, lng / 1E5))
        }
        return poly
    }
}