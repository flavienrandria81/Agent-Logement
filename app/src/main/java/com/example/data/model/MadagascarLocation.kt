package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "madagascar_locations")
data class MadagascarLocation(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val province: String,
    val region: String,
    val city: String,
    val districts: String, // ex: "Ambatobe, Ivandry, Ankorondrano, Analakely, Ilafy"
    val activePropertyCount: Int = 0,
    val isEnabled: Boolean = true
)
