/*
 * 白い熊 店 (shiroikuma-mise) fork: the version history behind "install an older version" — what
 * versions of an app are known, whether Play still serves one, and whether going down to it
 * can happen in place.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.mise

import android.content.Context
import android.util.Log
import com.aurora.extensions.isPAndAbove
import com.aurora.gplayapi.PlayClient
import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.model.App
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.model.Installer
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.data.room.update.IgnoredUpdate
import com.aurora.store.data.room.update.IgnoredUpdateDao
import com.aurora.store.data.room.version.KnownVersion
import com.aurora.store.data.room.version.KnownVersionDao
import com.aurora.store.module.NoAuth
import com.aurora.store.util.CertUtil
import com.aurora.store.util.PackageUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

@Singleton
class MiseVersions @Inject constructor(
    @ApplicationContext private val context: Context,
    private val knownVersionDao: KnownVersionDao,
    private val ignoredUpdateDao: IgnoredUpdateDao,
    private val authProvider: AuthProvider,
    private val playClient: PlayClient,
    @NoAuth private val noAuthPlayClient: PlayClient
) {

    /** What Play answered when asked for one version of an app. */
    enum class Availability {
        AVAILABLE,
        UNAVAILABLE,

        /** The question could not be settled: no network, a rate limit, an account matter. */
        UNKNOWN
    }

    /** A version to remember: [code], and whatever else is known about it. */
    data class Seen(
        val packageName: String,
        val code: Long,
        val name: String = "",
        val releaseDate: String = ""
    )

    fun versions(packageName: String): Flow<List<KnownVersion>> =
        knownVersionDao.versions(packageName)

    suspend fun get(packageName: String, versionCode: Long): KnownVersion? =
        knownVersionDao.get(packageName, versionCode)

    /**
     * Remembers every version in [seen]. A version already known keeps its first sight and its
     * availability, and only gains the name or date it was missing. Never throws: this runs
     * beside update checks and installs, which must not fail over a history entry.
     */
    suspend fun record(seen: List<Seen>) {
        val valid = seen.filter { it.packageName.isNotBlank() && it.code > 0 }
        if (valid.isEmpty()) return
        try {
            val now = System.currentTimeMillis()
            knownVersionDao.insertNew(
                valid.map { KnownVersion(it.packageName, it.code, it.name, it.releaseDate, now) }
            )
            valid.filter { it.name.isNotBlank() || it.releaseDate.isNotBlank() }.forEach {
                knownVersionDao.complete(it.packageName, it.code, it.name, it.releaseDate)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to record versions", exception)
        }
    }

    suspend fun record(packageName: String, versionCode: Long, versionName: String = "") =
        record(listOf(Seen(packageName, versionCode, versionName)))

    /** Remembers the version of [packageNames] that is installed right now. */
    suspend fun recordInstalled(packageNames: Collection<String>) {
        record(
            packageNames.mapNotNull { packageName ->
                val code = PackageUtil.getInstalledVersionCode(context, packageName)
                if (code <= 0) return@mapNotNull null
                Seen(packageName, code, PackageUtil.getInstalledVersionName(context, packageName))
            }
        )
    }

    /**
     * Asks Play for the files of [app] at [versionCode] — the very request a download starts
     * with — without fetching anything, and remembers the answer.
     *
     * Asked without an account first, as the download worker does, and on the signed-in
     * account only when Play refuses the account-less request for a reason an account settles.
     */
    suspend fun probe(app: App, versionCode: Long): Availability = withContext(Dispatchers.IO) {
        val certificateHash = if (isPAndAbove && PackageUtil.isInstalled(context, app.packageName)) {
            CertUtil.getEncodedCertificateHashes(context, app.packageName).lastOrNull()
        } else {
            null
        }

        suspend fun resolveWith(client: PlayClient) = client.delivery.resolve(
            packageName = app.packageName,
            versionCode = versionCode,
            offerType = app.offerType,
            certificateHash = certificateHash
        )

        val result = try {
            val files = try {
                resolveWith(noAuthPlayClient)
            } catch (exception: PlayException) {
                val needsAccount = exception is PlayException.RequiresAccount ||
                    exception is PlayException.AppNotPurchased ||
                    exception is PlayException.Unauthorized
                if (!needsAccount || authProvider.authData == null) throw exception
                resolveWith(playClient)
            }
            if (files.isEmpty()) Availability.UNAVAILABLE else Availability.AVAILABLE
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: PlayException) {
            when (exception) {
                is PlayException.AppNotSupported,
                is PlayException.NoFilesAvailable,
                is PlayException.AppRemoved,
                is PlayException.NotFound -> Availability.UNAVAILABLE

                else -> {
                    Log.w(TAG, "Could not settle ${app.packageName} $versionCode", exception)
                    Availability.UNKNOWN
                }
            }
        } catch (exception: Exception) {
            Log.w(TAG, "Could not settle ${app.packageName} $versionCode", exception)
            Availability.UNKNOWN
        }

        if (result != Availability.UNKNOWN) {
            record(app.packageName, versionCode)
            runCatching {
                knownVersionDao.setAvailability(
                    app.packageName,
                    versionCode,
                    result == Availability.AVAILABLE,
                    System.currentTimeMillis()
                )
            }
        }
        result
    }

    /** Whether installing [versionCode] would take the installed [packageName] down a version. */
    fun isDowngrade(packageName: String, versionCode: Long): Boolean =
        isDowngrade(context, packageName, versionCode)

    /**
     * Whether the chosen installer can put an older version over a newer one, keeping the app's
     * data. Asks the root manager, so never call it on the main thread.
     */
    fun canDowngradeInPlace(): Boolean = when (AppInstaller.getCurrentInstaller(context)) {
        Installer.ROOT -> AppInstaller.hasRootAccess()

        Installer.SHIZUKU ->
            AppInstaller.hasShizukuOrSui(context) &&
                AppInstaller.hasShizukuPerm(context) &&
                isShizukuRoot()

        else -> false
    }

    /**
     * Holds [packageName] at the version about to be installed. When that is a step down from
     * [leavingVersionCode], the version being left is marked as tried, so the Updates screen
     * shows it as skipped instead of offering it straight back. A mark already higher stays.
     */
    suspend fun holdAt(packageName: String, leavingVersionCode: Long, leavingVersionName: String) {
        val existing = ignoredUpdateDao.get(packageName)
        val raises = leavingVersionCode > (existing?.testedVersionCode ?: 0L)
        ignoredUpdateDao.upsert(
            IgnoredUpdate(
                packageName = packageName,
                ignoredVersionCode = null,
                testedVersionCode = if (raises) leavingVersionCode else existing?.testedVersionCode,
                testedVersionName = if (raises) {
                    leavingVersionName.takeIf { it.isNotBlank() }
                } else {
                    existing?.testedVersionName
                },
                testedAt = if (raises) System.currentTimeMillis() else existing?.testedAt
            )
        )
    }

    companion object {
        private const val TAG = "MiseVersions"

        /** `pm`'s flag for a version downgrade, honoured for a release app only when root asks. */
        const val PM_DOWNGRADE_FLAG = "-d"

        fun isDowngrade(context: Context, packageName: String, versionCode: Long): Boolean {
            if (!PackageUtil.isInstalled(context, packageName)) return false
            return PackageUtil.getInstalledVersionCode(context, packageName) > versionCode
        }

        /**
         * Whether the Shizuku server runs as root (Sui, or Shizuku started by root). Started
         * from adb it runs as shell, and the system lets shell downgrade debuggable apps only.
         */
        fun isShizukuRoot(): Boolean = try {
            Shizuku.pingBinder() && Shizuku.getUid() == 0
        } catch (_: Exception) {
            false
        }
    }
}
