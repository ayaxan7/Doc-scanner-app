package com.chirag.scanapp.data.local

import androidx.room.TypeConverter

class Converters {

    private val separator = Char(1).toString()

    @TypeConverter
    fun fromStringList(value: List<String>): String =
        value.joinToString(separator = separator)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split(separator)
}
