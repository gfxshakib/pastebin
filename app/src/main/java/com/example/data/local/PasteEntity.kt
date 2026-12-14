package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pastes")
data class PasteEntity(
    @PrimaryKey val pasteKey: String,
    val title: String,
    val content: String,
    val formatShort: String,
    val formatLong: String,
    val privacy: Int,
    val expireLabel: String,
    val pasteUrl: String,
    val hits: Int,
    val sizeBytes: Long,
    val createdAtSeconds: Long,
    val expireAtSeconds: Long,
    val isOwnedByUser: Boolean,
    val isFavorite: Boolean = false,
    val lastAccessedAtMillis: Long = System.currentTimeMillis()
)
