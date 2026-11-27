package com.example.usedcardealer

import android.database.sqlite.SQLiteDatabase
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    private val items = ArrayList<String>()           // 存放查詢結果的字串
    private lateinit var adapter: ArrayAdapter<String>
    private lateinit var dbrw: SQLiteDatabase           // 可讀寫的資料庫物件

    private lateinit var edBrand: EditText
    private lateinit var edModel: EditText
    private lateinit var edYear: EditText
    private lateinit var edPrice: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // 取得元件
        edBrand = findViewById(R.id.ed_brand)
        edModel = findViewById(R.id.ed_model)
        edYear = findViewById(R.id.ed_year)
        edPrice = findViewById(R.id.ed_price)

        // 取得資料庫實體
        dbrw = MyDBHelper(this).writableDatabase

        // 設定 ListView 的 Adapter
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, items)
        findViewById<ListView>(R.id.listView).adapter = adapter

        setListener()

        // App 一開啟就先顯示資料庫中所有資料
        showData("")
    }

    override fun onDestroy() {
        dbrw.close()    // 關閉資料庫
        super.onDestroy()
    }

    // 設定四個按鈕的監聽器
    private fun setListener() {

        // ===== 新增 =====
        findViewById<Button>(R.id.btn_insert).setOnClickListener {
            val brand = edBrand.text.toString().trim()
            val model = edModel.text.toString().trim()
            val year = edYear.text.toString().toIntOrNull()
            val price = edPrice.text.toString().toIntOrNull()

            if (brand.isEmpty() || model.isEmpty() || year == null || price == null) {
                showToast("欄位請勿留空")
                return@setOnClickListener
            }
            try {
                dbrw.execSQL(
                    "INSERT INTO carTable(brand, model, year, price) VALUES(?, ?, ?, ?)",
                    arrayOf(brand, model, year, price)
                )
                showToast("新增 廠牌:$brand 車型:$model 年份:$year 價格:$price")
                cleanEditText()
                showData("")          // 新增後立即更新列表
            } catch (e: Exception) {
                // 廠牌是主鍵，重複新增會失敗
                showToast("新增失敗：廠牌「$brand」已存在")
            }
        }

        // ===== 修改：依廠牌修改車型、年份、價格 =====
        findViewById<Button>(R.id.btn_update).setOnClickListener {
            val brand = edBrand.text.toString().trim()
            val model = edModel.text.toString().trim()
            val year = edYear.text.toString().toIntOrNull()
            val price = edPrice.text.toString().toIntOrNull()

            if (brand.isEmpty() || model.isEmpty() || year == null || price == null) {
                showToast("欄位請勿留空")
                return@setOnClickListener
            }
            if (!isBrandExist(brand)) {
                showToast("找不到廠牌「$brand」")
                return@setOnClickListener
            }
            try {
                dbrw.execSQL(
                    "UPDATE carTable SET model = ?, year = ?, price = ? WHERE brand = ?",
                    arrayOf(model, year, price, brand)
                )
                showToast("更新 廠牌:$brand 車型:$model 年份:$year 價格:$price")
                cleanEditText()
                showData("")          // 修改後立即更新列表
            } catch (e: Exception) {
                showToast("更新失敗：$e")
            }
        }

        // ===== 刪除：依廠牌刪除 =====
        findViewById<Button>(R.id.btn_delete).setOnClickListener {
            val brand = edBrand.text.toString().trim()

            if (brand.isEmpty()) {
                showToast("廠牌請勿留空")
                return@setOnClickListener
            }
            if (!isBrandExist(brand)) {
                showToast("找不到廠牌「$brand」")
                return@setOnClickListener
            }
            try {
                dbrw.execSQL("DELETE FROM carTable WHERE brand = ?", arrayOf(brand))
                showToast("刪除 廠牌:$brand")
                cleanEditText()
                showData("")          // 刪除後立即更新列表
            } catch (e: Exception) {
                showToast("刪除失敗：$e")
            }
        }

        // ===== 查詢：沒輸入廠牌就列出全部，有輸入就只列出符合的 =====
        findViewById<Button>(R.id.btn_query).setOnClickListener {
            val brand = edBrand.text.toString().trim()
            val count = showData(brand)
            showToast("共有${count}筆資料")
        }
    }

    // 讀取資料庫並更新列表，keyword 為空字串時顯示全部，回傳資料筆數
    private fun showData(keyword: String): Int {
        val c = if (keyword.isEmpty())
            dbrw.rawQuery("SELECT * FROM carTable", null)
        else
            dbrw.rawQuery("SELECT * FROM carTable WHERE brand LIKE ?", arrayOf("%$keyword%"))

        items.clear()
        // 逐筆讀取：欄位順序為 0:brand 1:model 2:year 3:price
        while (c.moveToNext()) {
            items.add(
                "廠牌:${c.getString(0)}\t車型:${c.getString(1)}\n" +
                        "年份:${c.getInt(2)}\t價格:${c.getInt(3)}"
            )
        }
        val count = c.count
        c.close()                       // 關閉 Cursor
        adapter.notifyDataSetChanged()  // 通知列表更新畫面
        return count
    }

    // 檢查廠牌是否存在於資料表
    private fun isBrandExist(brand: String): Boolean {
        val c = dbrw.rawQuery("SELECT * FROM carTable WHERE brand = ?", arrayOf(brand))
        val exist = c.count > 0
        c.close()
        return exist
    }

    // 顯示 Toast 訊息
    private fun showToast(text: String) =
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    // 清空輸入框
    private fun cleanEditText() {
        edBrand.setText("")
        edModel.setText("")
        edYear.setText("")
        edPrice.setText("")
    }
}