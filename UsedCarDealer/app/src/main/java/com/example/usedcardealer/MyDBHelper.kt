package com.example.usedcardealer

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// 自訂建構子，預設資料庫名稱為 carDatabase，版本為 1
class MyDBHelper(
    context: Context,
    name: String = DB_NAME,
    factory: SQLiteDatabase.CursorFactory? = null,
    version: Int = VERSION
) : SQLiteOpenHelper(context, name, factory, version) {

    companion object {
        private const val DB_NAME = "carDatabase"   // 資料庫名稱
        private const val VERSION = 1               // 資料庫版本
    }

    // 第一次建立資料庫時執行：建立資料表
    override fun onCreate(db: SQLiteDatabase) {
        // 四個欄位：廠牌(主鍵)、車型、年份、價格
        db.execSQL(
            "CREATE TABLE carTable(" +
                    "brand TEXT PRIMARY KEY, " +
                    "model TEXT NOT NULL, " +
                    "year INTEGER NOT NULL, " +
                    "price INTEGER NOT NULL)"
        )
    }

    // 資料庫版本升級時執行：刪除舊表再重建
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS carTable")
        onCreate(db)
    }
}