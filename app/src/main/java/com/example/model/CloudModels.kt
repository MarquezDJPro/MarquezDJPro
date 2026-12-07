package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DjProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val deckATitle: String = "",
    val deckAArtist: String = "",
    val deckABpm: Double = 0.0,
    val deckAKey: String = "--",
    val deckAVolume: Double = 0.85,
    val deckAPitch: Double = 0.0,
    val deckAElapsed: Double = 0.0,
    val deckBTitle: String = "",
    val deckBArtist: String = "",
    val deckBBpm: Double = 0.0,
    val deckBKey: String = "--",
    val deckBVolume: Double = 0.85,
    val deckBPitch: Double = 0.0,
    val deckBElapsed: Double = 0.0,
    val crossfader: Double = 0.5,
    val masterVolume: Double = 0.85,
    val selectedFx: String = "ECHO",
    val setTimerSeconds: Long = 0L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedCrate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val trackTitles: List<String> = emptyList(),
    val trackCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
