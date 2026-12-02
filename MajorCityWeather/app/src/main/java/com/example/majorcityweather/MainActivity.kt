package com.example.majorcityweather

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    // ★ 把這裡換成你在 OpenWeatherMap 申請的 API Key
    private val apiKey = "f1edbd50f3654bc3cf4260bea54e683e"

    // 城市資料：名稱 + 經緯度（縣用縣治所在地的座標）
    data class City(val name: String, val lat: Double, val lon: Double)

    private val cities = listOf(
        City("Taipei", 25.0330, 121.5654),
        City("New Taipei", 25.0120, 121.4657),
        City("Taoyuan", 24.9936, 121.3010),
        City("Hsinchu", 24.8039, 120.9647),
        City("Miaoli", 24.5602, 120.8214),      // 苗栗市
        City("Taichung", 24.1477, 120.6736),
        City("Changhua", 24.0809, 120.5385),    // 彰化市
        City("Nantou", 23.9157, 120.6639),      // 南投市
        City("Yunlin", 23.7092, 120.5430),      // 斗六市
        City("Chiayi", 23.4801, 120.4491),
        City("Tainan", 22.9999, 120.2270),
        City("Kaohsiung", 22.6273, 120.3014),
        City("Pingtung", 22.6690, 120.4862),    // 屏東市
        City("Yilan", 24.7570, 121.7530),       // 宜蘭市
        City("Hualien", 23.9910, 121.6114),     // 花蓮市
        City("Taitung", 22.7583, 121.1444),     // 台東市
        City("Keelung", 25.1276, 121.7392),
        City("Penghu", 23.5655, 119.5793),      // 馬公市
        City("Kinmen", 24.4342, 118.3171),      // 金城鎮
        City("Lienchiang", 26.1597, 119.9496)   // 南竿
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val spinner = findViewById<Spinner>(R.id.spinnerCity)
        val btnGetWeather = findViewById<Button>(R.id.btnGetWeather)

        // 把城市名稱放進下拉選單
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            cities.map { it.name }
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter

        // 按下按鈕 → 查目前選到的城市
        btnGetWeather.setOnClickListener {
            val city = cities[spinner.selectedItemPosition]
            getWeather(city)
        }
    }

    private fun getWeather(city: City) {
        val url = "https://api.openweathermap.org/data/2.5/weather" +
                "?lat=${city.lat}&lon=${city.lon}&units=metric&appid=$apiKey"

        // 網路連線不能在主執行緒做，所以開一個新執行緒
        thread {
            try {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000
                conn.readTimeout = 10000

                val code = conn.responseCode
                val stream = if (code == 200) conn.inputStream else conn.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                conn.disconnect()

                if (code != 200) {
                    runOnUiThread {
                        Toast.makeText(this@MainActivity, "錯誤 $code：$body", Toast.LENGTH_LONG).show()
                    }
                    return@thread
                }

                // 解析 JSON：main.temp、main.humidity
                val main = JSONObject(body).getJSONObject("main")
                val temp = main.getDouble("temp")
                val humidity = main.getInt("humidity")

                // 回到主執行緒顯示對話框
                runOnUiThread {
                    showWeatherDialog(city.name, temp, humidity)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this@MainActivity, "連線失敗：${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showWeatherDialog(cityName: String, temp: Double, humidity: Int) {
        AlertDialog.Builder(this)
            .setTitle("Current Weather")
            .setMessage(
                "City: $cityName\n" +
                        "Temperature: ${temp}°C\n" +
                        "Humidity: $humidity%"
            )
            .setPositiveButton("OK", null)
            .show()
    }
}