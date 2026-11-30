/*
 * 白い熊 店 (shiroikuma-mise) fork: the versions of an app known to have existed.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.version

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KnownVersionDao {

    @Query("SELECT * FROM known_version WHERE packageName = :packageName ORDER BY versionCode DESC")
    fun versions(packageName: String): Flow<List<KnownVersion>>

    @Query("SELECT * FROM known_version")
    suspend fun all(): List<KnownVersion>

    @Query(
        "SELECT * FROM known_version WHERE packageName = :packageName AND versionCode = :versionCode"
    )
    suspend fun get(packageName: String, versionCode: Long): KnownVersion?

    /** A version already recorded keeps its row: first sight and availability stay as they are. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNew(versions: List<KnownVersion>)

    /** Fills in what a row recorded with less was missing, and never blanks what it has. */
    @Query(
        "UPDATE known_version SET " +
            "versionName = CASE WHEN versionName = '' THEN :versionName ELSE versionName END, " +
            "releaseDate = CASE WHEN releaseDate = '' THEN :releaseDate ELSE releaseDate END " +
            "WHERE packageName = :packageName AND versionCode = :versionCode"
    )
    suspend fun complete(
        packageName: String,
        versionCode: Long,
        versionName: String,
        releaseDate: String
    )

    @Query(
        "UPDATE known_version SET available = :available, checkedAt = :checkedAt " +
            "WHERE packageName = :packageName AND versionCode = :versionCode"
    )
    suspend fun setAvailability(
        packageName: String,
        versionCode: Long,
        available: Boolean,
        checkedAt: Long
    )
}
