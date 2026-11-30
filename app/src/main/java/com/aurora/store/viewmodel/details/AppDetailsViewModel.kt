/*
 * SPDX-FileCopyrightText: 2023-2025 The Calyx Institute
 * SPDX-FileCopyrightText: 2023-2024 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.details

import android.content.Context
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.Constants
import com.aurora.extensions.TAG
import com.aurora.extensions.requiresGMS
import com.aurora.extensions.toast
import com.aurora.gplayapi.PlayClient
import com.aurora.gplayapi.PlayException
import com.aurora.gplayapi.api.TopChartType
import com.aurora.gplayapi.model.App
import com.aurora.gplayapi.model.Category
import com.aurora.gplayapi.model.ContentType
import com.aurora.gplayapi.model.DataSafetyReport
import com.aurora.gplayapi.model.Review
import com.aurora.gplayapi.model.StreamBundle
import com.aurora.gplayapi.model.StreamCluster
import com.aurora.gplayapi.model.TopChart
import com.aurora.gplayapi.session.Capability
import com.aurora.gplayapi.web.WebPlayClient
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.AccountRepository
import com.aurora.store.data.ExodusRepository
import com.aurora.store.data.event.AuthEvent
import com.aurora.store.data.event.InstallerEvent
import com.aurora.store.data.helper.DownloadHelper
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.model.AppState
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.model.ExodusTracker
import com.aurora.store.data.model.PlexusReport
import com.aurora.store.data.model.Report
import com.aurora.store.data.model.ReportsResult
import com.aurora.store.data.model.Scores
import com.aurora.store.data.model.StorageRequirement
import com.aurora.store.data.model.VersionEntry
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.favourite.Favourite
import com.aurora.store.data.room.favourite.FavouriteDao
import com.aurora.store.data.room.review.LocalReview
import com.aurora.store.data.room.review.LocalReview.Companion.toReview
import com.aurora.store.data.room.review.ReviewDao
import com.aurora.store.data.room.update.IgnoredUpdate
import com.aurora.store.data.room.update.IgnoredUpdateDao
import com.aurora.store.data.room.version.KnownVersion
import com.aurora.store.mise.MiseVersions
import com.aurora.store.util.CertUtil
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import com.aurora.store.util.Preferences.PREFERENCE_UPDATES_EXTENDED
import com.aurora.store.util.StorageUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

@HiltViewModel
class AppDetailsViewModel @Inject constructor(
    val authProvider: AuthProvider,
    @ApplicationContext private val context: Context,
    private val playClient: PlayClient,
    private val webPlayClient: WebPlayClient,
    private val downloadHelper: DownloadHelper,
    private val favouriteDao: FavouriteDao,
    private val reviewDao: ReviewDao,
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val accountRepository: AccountRepository,
    private val exodusRepository: ExodusRepository,
    private val ignoredUpdateDao: IgnoredUpdateDao,
    private val miseVersions: MiseVersions
) : ViewModel() {

    private val _app = MutableStateFlow<App?>(null)
    val app = _app.asStateFlow()

    private val _state = MutableStateFlow<AppState>(AppState.Loading)
    val state = _state.asStateFlow()

    private val _storageWarning = MutableSharedFlow<StorageRequirement>()
    val storageWarning = _storageWarning.asSharedFlow()

    private val _suggestionsBundle = MutableStateFlow<StreamBundle?>(null)
    val suggestionsBundle: StateFlow<StreamBundle?> = _suggestionsBundle.asStateFlow()

    private var suggestionsState: StreamBundle = StreamBundle.EMPTY

    private val _featuredReviews = MutableStateFlow<List<Review>>(emptyList())
    val featuredReviews = _featuredReviews.asStateFlow()

    // The user's own review for the loaded app, backed by Room so it is shown instantly (even
    // offline) and survives restarts while Google takes time to publish it. Scoped by account.
    @OptIn(ExperimentalCoroutinesApi::class)
    val userReview: StateFlow<Review?> = app
        .filterNotNull()
        .flatMapLatest { loadedApp ->
            reviewDao.review(loadedApp.packageName, accountEmail).map { it?.toReview() }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // One-shot signal carrying whether the latest review submission succeeded
    private val _reviewPosted = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    val reviewPosted = _reviewPosted.asSharedFlow()

    private val _categoryIconUrl = MutableStateFlow<String?>(null)
    val categoryIconUrl = _categoryIconUrl.asStateFlow()

    private val _dataSafetyReport = MutableStateFlow<DataSafetyReport?>(null)
    val dataSafetyReport = _dataSafetyReport.asStateFlow()

    private val _exodusReport = MutableStateFlow<Report?>(Report())
    val exodusReport = _exodusReport.asStateFlow()

    private val _exodusReports = MutableStateFlow<List<Report>>(emptyList())
    val exodusReports = _exodusReports.asStateFlow()

    private val _exodusTrackers = MutableStateFlow<Map<Int, ExodusTracker>>(emptyMap())
    val exodusTrackers = _exodusTrackers.asStateFlow()

    private val _exodusVersions = MutableStateFlow<List<VersionEntry>>(emptyList())
    val exodusVersions = _exodusVersions.asStateFlow()

    private val _versionLookupInProgress = MutableStateFlow(false)
    val versionLookupInProgress = _versionLookupInProgress.asStateFlow()

    private val _plexusScores = MutableStateFlow<Scores?>(Scores())
    val plexusScores = _plexusScores.asStateFlow()

    private val _testingProgramUpdating = MutableStateFlow(false)
    val testingProgramUpdating = _testingProgramUpdating.asStateFlow()

    // Kept apart from app: App.equals compares only the package name
    private val _testingProgramSubscribed = MutableStateFlow<Boolean?>(null)
    val testingProgramSubscribed = _testingProgramSubscribed.asStateFlow()

    private val _favourite = MutableStateFlow(false)
    val favourite = _favourite.asStateFlow()

    // Fork: the app is held at its installed version — an "ignore all updates" rule, so its
    // update is listed under Ignored but never counted, never in Update all, never auto-installed.
    @OptIn(ExperimentalCoroutinesApi::class)
    val isHeld: StateFlow<Boolean> = app
        .filterNotNull()
        .flatMapLatest { loadedApp ->
            ignoredUpdateDao.ignoredUpdates().map { rules ->
                rules.any {
                    it.packageName == loadedApp.packageName && it.ignoredVersionCode == null
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    // Fork: every version of the loaded app this install has come across, newest first — the
    // version picker's list.
    @OptIn(ExperimentalCoroutinesApi::class)
    val knownVersions: StateFlow<List<KnownVersion>> = app
        .filterNotNull()
        .flatMapLatest { loadedApp -> miseVersions.versions(loadedApp.packageName) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Fork: where the request for one chosen version of the app stands. */
    sealed interface VersionRequest {
        val versionCode: Long

        /** Play is being asked whether it still serves the version. */
        data class Checking(override val versionCode: Long) : VersionRequest
        data class Available(override val versionCode: Long) : VersionRequest
        data class Unavailable(override val versionCode: Long) : VersionRequest

        /** The question could not be settled; a download may still work. */
        data class Unknown(override val versionCode: Long) : VersionRequest

        /**
         * The version is older than the installed one and the installer cannot go down in
         * place: the app has to be uninstalled first, and the user has to say so.
         */
        data class NeedsUninstall(
            override val versionCode: Long,
            val installedVersionName: String
        ) : VersionRequest

        /** Availability unknown, so nothing is uninstalled on a guess. */
        data class UninstallRefused(override val versionCode: Long) : VersionRequest
    }

    private val _versionRequest = MutableStateFlow<VersionRequest?>(null)
    val versionRequest = _versionRequest.asStateFlow()

    // One-shot: the chosen version passed every check, hand it to the screen's install path.
    private val _versionCleared = MutableSharedFlow<App>(extraBufferCapacity = 1)
    val versionCleared = _versionCleared.asSharedFlow()

    private var versionJob: Job? = null

    // The version waiting for the app's uninstall to finish, with the hold it asked for.
    private var afterUninstall: PendingVersion? = null

    private data class PendingVersion(
        val app: App,
        val hold: Boolean,
        val leavingVersionCode: Long,
        val leavingVersionName: String,
        // When the uninstall was asked for; 0 until the user has agreed to it.
        val uninstallAskedAt: Long = 0L
    )

    private val _installError = MutableStateFlow<InstallError?>(null)
    val installError = _installError.asStateFlow()

    data class InstallError(val error: String?, val extra: String?)

    // Gated decision 1 (phase-6 migration plan): whether the current session can acquire an
    // app at all, independent of whether that app itself is free. Aurora's own `isAnonymous`
    // means "dispensed Play account", a different concept from a gplayapi-v4 anonymous
    // session, so Install is gated on capability rather than on account presence - otherwise
    // every anonymously-fetched app (whose V2 proto `Price` is always empty, so `isFree` is
    // always false) would lose Install catalogue-wide.
    private val _canDownload = MutableStateFlow(false)
    val canDownload = _canDownload.asStateFlow()

    private val download = combine(app, downloadHelper.downloadsList) { a, list ->
        if (a?.packageName.isNullOrBlank()) return@combine null
        list.find { d -> d.packageName == a.packageName }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // E-mail of the signed-in account; blank for anonymous sessions. Used to scope cached reviews.
    private val accountEmail: String
        get() = authProvider.authData?.email.orEmpty()

    private val isInstalled: Boolean
        get() = PackageUtil.isInstalled(context, app.value!!.packageName)

    private val isUpdatable: Boolean
        get() = PackageUtil.isUpdatable(context, app.value!!.packageName, app.value!!.versionCode)

    private val isArchived: Boolean
        get() = PackageUtil.isArchived(context, app.value!!.packageName)

    private val isExtendedUpdateEnabled: Boolean
        get() = Preferences.getBoolean(context, PREFERENCE_UPDATES_EXTENDED)

    private val hasValidCerts: Boolean
        get() = app.value!!.certificateSetList.any {
            it.certificateHash in CertUtil.getEncodedCertificateHashes(
                context,
                app.value!!.packageName
            )
        }

    private val hasValidUpdate: Boolean
        get() = (isUpdatable && hasValidCerts) || (isUpdatable && isExtendedUpdateEnabled)

    private val defaultAppState: AppState
        get() = when {
            isInstalled -> {
                if (hasValidUpdate) {
                    AppState.Updatable
                } else {
                    val info = PackageUtil.getPackageInfo(context, app.value!!.packageName)
                    AppState.Installed(
                        versionName = info.versionName ?: String(),
                        versionCode = PackageInfoCompat.getLongVersionCode(info)
                    )
                }
            }

            else -> if (isArchived) AppState.Archived else AppState.Unavailable
        }

    init {
        observeAppState()
        viewModelScope.launch { _canDownload.value = playClient.supports(Capability.DOWNLOAD) }
    }

    fun fetchAppDetails(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _testingProgramSubscribed.value = null
                _app.value = playClient.apps.details(packageName).copy(
                    isInstalled = PackageUtil.isInstalled(context, packageName)
                )
                // Fork: the version Play offers now and the one installed join the history.
                _app.value?.let { miseVersions.record(packageName, it.versionCode, it.versionName) }
                miseVersions.recordInstalled(listOf(packageName))
                val existingDownload = downloadHelper.getDownload(packageName)

                // A COMPLETED record for an app that is no longer installed means the app was
                // installed then removed while Aurora held a stale record.
                // Remove it so the live download observer doesn't lock the UI in Installing state
                // indefinitely.
                if (existingDownload?.status == DownloadStatus.COMPLETED && !isInstalled) {
                    downloadHelper.removeDownload(packageName)
                    _state.value = defaultAppState
                } else {
                    // Seed state from any in-flight download for this package so reopening
                    // the screen doesn't briefly flash the default install action while the
                    // download flow catches up.
                    _state.value =
                        existingDownload?.let { stateFromDownload(it) } ?: defaultAppState
                }
            } catch (exception: PlayException.Unauthorized) {
                // The saved Play token has been rejected mid-session. Hand off to
                // Splash to re-validate and rebuild auth, and ask it to bring the
                // user back to this app's details once auth is good again.
                Log.w(TAG, "App details fetch returned ${exception.code}, redirecting to Splash")
                AuroraApp.events.send(AuthEvent.SessionExpired(packageName))
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch app details", exception)
                _app.value = null
                _state.value = AppState.Error(exception.message)
            }
        }.invokeOnCompletion { throwable ->
            // Only proceed if there was no error while fetching the app details
            if (throwable != null || app.value == null) return@invokeOnCompletion

            fetchFavourite(packageName)
            fetchFeaturedReviews(packageName)
            // Reviews can only be submitted for installed apps with a personal account, so the
            // user's existing review is only relevant (and fetchable) in that case.
            if (!authProvider.isAnonymous && app.value!!.isInstalled) {
                fetchUserAppReview(app.value!!)
            }
            fetchDataSafetyReport(packageName)
            fetchCategoryIcon(app.value!!.categoryStreamUrl.orEmpty())
            fetchSuggestions()
            fetchExodusPrivacyReport(packageName)
            if (app.value!!.requiresGMS()) fetchPlexusReport(packageName)
        }
    }

    suspend fun topChartCluster(chart: TopChart, title: String): StreamCluster? {
        val type = TopChartType.entries.firstOrNull { it.value == chart.chartId } ?: return null
        return withContext(Dispatchers.IO) {
            runCatching { webPlayClient.charts.cluster(chart.category, type) }
                .onFailure { Log.e(TAG, "Failed to fetch top chart", it) }
                .getOrNull()
                ?.takeIf { it.apps.isNotEmpty() }
                ?.copy(title = title)
        }
    }

    private fun fetchCategoryIcon(browseUrl: String) {
        if (browseUrl.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _categoryIconUrl.value = ContentType.entries.firstNotNullOfOrNull { type ->
                val categories = categoryCache.getOrPut(type) {
                    runCatching { playClient.categories.all(type) }.getOrDefault(emptyList())
                }
                categories.firstOrNull { it.browseUrl == browseUrl }?.imageUrl
            }
        }
    }

    fun updateTestingProgramStatus(packageName: String, subscribe: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            _testingProgramUpdating.value = true
            val enrolled = try {
                val status = playClient.apps.testingProgram(packageName, subscribe)
                if (subscribe) status.subscribed else !status.unsubscribed
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to update testing program status", exception)
                !subscribe
            }
            _testingProgramSubscribed.value = enrolled
            context.toast(
                when {
                    enrolled != subscribe -> R.string.toast_beta_failed
                    subscribe -> R.string.details_beta_delay
                    else -> R.string.toast_beta_left
                }
            )
            _testingProgramUpdating.value = false
        }
    }

    /**
     * Reconciles the locally cached review with the authoritative Play API:
     * - If Play returns a review, it is mirrored locally and marked synced (this also picks up
     *   edits made directly on the Play Store).
     * - If Play returns nothing but we had previously confirmed a review, it was deleted on the
     *   Play Store, so the local copy is dropped.
     * - If Play returns nothing for a review that was never confirmed, it is still being published,
     *   so the local (pending) copy is kept so the user keeps seeing what they submitted.
     */
    fun fetchUserAppReview(app: App) {
        viewModelScope.launch(Dispatchers.IO) {
            val email = accountEmail
            if (email.isBlank()) return@launch
            try {
                val isTesting = app.testingProgram?.isSubscribed ?: false
                val apiReview = playClient.reviews.userReview(app.packageName, isTesting)
                if (apiReview != null) {
                    reviewDao.upsert(
                        LocalReview.fromReview(apiReview, app.packageName, email, synced = true)
                    )
                } else {
                    val cached = reviewDao.get(app.packageName, email)
                    if (cached != null && cached.synced) {
                        reviewDao.delete(app.packageName, email)
                    }
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch user review", exception)
            }
        }
    }

    fun postAppReview(packageName: String, review: Review, isBeta: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val email = accountEmail
            try {
                // v4's add() throws rather than returning null on a rejected review (unlike v3's
                // addOrEditReview); the catch below is what used to be the "posted == null" branch.
                val posted = playClient.reviews.add(
                    packageName,
                    review.title,
                    review.comment,
                    review.rating,
                    isBeta
                )
                // Cache as pending (not yet synced): Play accepted it but getUserReview may
                // not return it until publishing finishes. Marking it synced prematurely would
                // let the next reconcile mistake the publishing delay for a deletion.
                reviewDao.upsert(
                    LocalReview.fromReview(posted, packageName, email, synced = false)
                )
                _reviewPosted.tryEmit(true)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to post review", exception)
                _reviewPosted.tryEmit(false)
            }
        }
    }

    fun deleteAppReview(app: App) {
        viewModelScope.launch(Dispatchers.IO) {
            val email = accountEmail
            try {
                val isTesting = app.testingProgram?.isSubscribed ?: false
                playClient.reviews.delete(app.packageName, isTesting)
                // Only drop the local copy once Play has accepted the deletion, so a failed
                // network call leaves the review visible rather than silently disappearing.
                if (email.isNotBlank()) reviewDao.delete(app.packageName, email)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to delete review", exception)
            }
        }
    }

    val accounts = accountRepository.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun enqueueDownload(app: App) {
        viewModelScope.launch(Dispatchers.IO) {
            if (hasSpaceFor(app)) downloadHelper.enqueueApp(app)
        }
    }

    fun enqueueDownloadWith(app: App, accountId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (hasSpaceFor(app)) downloadHelper.enqueueApp(app, accountId)
        }
    }

    private suspend fun hasSpaceFor(app: App): Boolean {
        if (!downloadHelper.needsDownload(app.packageName, app.versionCode)) return true

        val requirement = StorageUtil.check(context, listOf(app.size), app.displayName)
        if (!requirement.isSufficient) _storageWarning.emit(requirement)
        return requirement.isSufficient
    }

    fun cancelDownload(app: App) {
        viewModelScope.launch { downloadHelper.cancelDownload(app.packageName) }
    }

    fun toggleFavourite(app: App) {
        viewModelScope.launch(Dispatchers.IO) {
            if (favourite.value) {
                favouriteDao.delete(app.packageName)
            } else {
                favouriteDao.insert(
                    Favourite(
                        packageName = app.packageName,
                        displayName = app.displayName,
                        iconURL = app.iconArtwork.url,
                        mode = Favourite.Mode.MANUAL,
                        added = System.currentTimeMillis()
                    )
                )
            }

            _favourite.value = !favourite.value
        }
    }

    fun toggleHold(app: App) {
        viewModelScope.launch(Dispatchers.IO) {
            if (isHeld.value) {
                ignoredUpdateDao.delete(app.packageName)
            } else {
                ignoredUpdateDao.upsert(IgnoredUpdate(packageName = app.packageName))
            }
        }
    }

    fun dismissInstallError() {
        _installError.value = null
    }

    private fun observeAppState() {
        AuroraApp.events.installerEvent
            .filter { it.packageName == app.value?.packageName }
            .onEach { event ->
                if (event is InstallerEvent.Uninstalled) onUninstalledForVersion()
                if (event is InstallerEvent.Failed && !event.cancelled) {
                    _installError.value = InstallError(event.error, event.extra)
                }
                _state.value = when {
                    event is InstallerEvent.Installing -> AppState.Installing(event.progress)
                    else -> defaultAppState
                }
            }.launchIn(viewModelScope)

        download.filterNotNull().onEach {
            _state.value = stateFromDownload(it)
        }.launchIn(viewModelScope)
    }

    // COMPLETED is bridged to Installing so the UI doesn't briefly fall back to the
    // install action between download finishing and the installer's first event.
    // A stale COMPLETED row after install actually finished is handled by the
    // isInstalled check.
    private fun stateFromDownload(download: Download): AppState = when (download.status) {
        DownloadStatus.DOWNLOADING -> AppState.Downloading(
            download.progress.toFloat(),
            download.speed,
            download.timeRemaining
        )

        DownloadStatus.QUEUED -> AppState.Queued

        DownloadStatus.PURCHASING -> AppState.Purchasing

        DownloadStatus.VERIFYING -> AppState.Verifying

        DownloadStatus.COMPLETED,
        DownloadStatus.INSTALLING -> if (isInstalled) defaultAppState else AppState.Installing(0F)

        else -> defaultAppState
    }

    private fun fetchFeaturedReviews(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _featuredReviews.value = playClient.reviews.summary(packageName).reviews
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch featured app reviews", exception)
                _featuredReviews.value = emptyList()
            }
        }
    }

    private fun fetchFavourite(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _favourite.value = favouriteDao.isFavourite(packageName)
        }
    }

    private fun fetchDataSafetyReport(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _dataSafetyReport.value = webPlayClient.dataSafety.fetch(packageName)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch data safety report", exception)
                _dataSafetyReport.value = null
            }
        }
    }

    private fun fetchSuggestions() {
        val streamUrl = app.value!!.detailsStreamUrl

        // Bail out if we got no suggestions to offer
        if (streamUrl.isNullOrBlank()) {
            _suggestionsBundle.value = StreamBundle.EMPTY
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val pageBundle = playClient.apps.detailsStream(streamUrl)
                val pageClusters = pageBundle.clusters.filter {
                    it.title.isNotBlank() && it.apps.isNotEmpty()
                }
                suggestionsState = pageBundle.copy(clusters = pageClusters)
                _suggestionsBundle.value = suggestionsState
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch suggestions stream", exception)
                _suggestionsBundle.value = StreamBundle.EMPTY
            }
        }
    }

    fun loadMoreCluster(cluster: StreamCluster) {
        val cursor = cluster.next ?: return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val nextPage = playClient.streams.next(cursor)
                val mergedCluster = cluster.copy(
                    apps = cluster.apps + nextPage.apps,
                    next = nextPage.next
                )
                suggestionsState = suggestionsState.copy(
                    clusters = suggestionsState.clusters.map {
                        if (it.id == cluster.id) mergedCluster else it
                    }
                )
                _suggestionsBundle.value = suggestionsState
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch next cluster page", exception)
            }
        }
    }

    private fun fetchExodusPrivacyReport(packageName: String) {
        viewModelScope.launch {
            // NotFound and Failed both leave a null report: the "failed to fetch report" state
            val result = exodusRepository.fetchReports(packageName) as? ReportsResult.Reports
            _exodusReport.value = result?.reports?.firstOrNull()
            _exodusReports.value = result?.reports.orEmpty()
            _exodusTrackers.value = result?.trackers.orEmpty()
        }
    }

    fun lookupVersions() {
        val packageName = app.value?.packageName ?: return
        if (_exodusVersions.value.isNotEmpty() || _versionLookupInProgress.value) return

        viewModelScope.launch {
            _versionLookupInProgress.value = true
            try {
                _exodusVersions.value = exodusRepository.fetchVersions(packageName)
                // Fork: what Exodus lists joins the history, which is what the picker shows.
                miseVersions.record(
                    _exodusVersions.value.map {
                        MiseVersions.Seen(packageName, it.versionCode, it.version, it.date)
                    }
                )
            } finally {
                _versionLookupInProgress.value = false
            }
        }
    }

    /** Fork: the app as it is to be requested at [versionCode], named as the history knows it. */
    private fun appAt(versionCode: Long): App? {
        val loaded = app.value ?: return null
        if (versionCode == loaded.versionCode) return loaded
        val name = knownVersions.value.firstOrNull { it.versionCode == versionCode }
            ?.versionName?.takeIf { it.isNotBlank() }
        return loaded.copy(
            versionCode = versionCode,
            versionName = name ?: versionCode.toString(),
            dependencies = loaded.dependencies.copy(
                dependentLibraries = loaded.dependencies.dependentLibraries.map { lib ->
                    lib.copy(versionCode = versionCode)
                }
            )
        )
    }

    /**
     * Fork: asks Play whether it still serves [versionCode], for the status line under the
     * version field. A request already settled for that version is left alone.
     */
    fun checkVersion(versionCode: Long) {
        val loaded = app.value ?: return
        if (_versionRequest.value?.versionCode == versionCode) return
        versionJob?.cancel()
        versionJob = viewModelScope.launch {
            _versionRequest.value = VersionRequest.Checking(versionCode)
            _versionRequest.value = settled(loaded, versionCode)
        }
    }

    private suspend fun settled(loaded: App, versionCode: Long): VersionRequest =
        when (miseVersions.probe(loaded, versionCode)) {
            MiseVersions.Availability.AVAILABLE -> VersionRequest.Available(versionCode)
            MiseVersions.Availability.UNAVAILABLE -> VersionRequest.Unavailable(versionCode)
            MiseVersions.Availability.UNKNOWN -> VersionRequest.Unknown(versionCode)
        }

    /** Fork: forget the standing request, e.g. because the version field was edited. */
    fun clearVersionRequest() {
        versionJob?.cancel()
        afterUninstall = null
        _versionRequest.value = null
    }

    /**
     * Fork: install [versionCode] of the loaded app. Play is asked first whether it serves the
     * version, so a dead version code costs one request instead of a failed download — and so
     * nothing is ever uninstalled for a version that cannot be had.
     *
     * @param hold Hold the app at that version afterwards.
     */
    fun requestVersion(versionCode: Long, hold: Boolean) {
        val loaded = app.value ?: return
        val requested = appAt(versionCode) ?: return
        versionJob?.cancel()
        versionJob = viewModelScope.launch {
            val known = _versionRequest.value
                ?.takeIf { it.versionCode == versionCode && it is VersionRequest.Available }
            val answer = known ?: run {
                _versionRequest.value = VersionRequest.Checking(versionCode)
                settled(loaded, versionCode)
            }
            if (answer is VersionRequest.Unavailable) {
                _versionRequest.value = answer
                return@launch
            }

            val packageName = loaded.packageName
            val leavingCode = PackageUtil.getInstalledVersionCode(context, packageName)
            val leavingName = PackageUtil.getInstalledVersionName(context, packageName)
            val pending = PendingVersion(requested, hold, leavingCode, leavingName)

            val inPlace = !miseVersions.isDowngrade(packageName, versionCode) ||
                withContext(Dispatchers.IO) { miseVersions.canDowngradeInPlace() }
            when {
                inPlace -> {
                    applyHold(pending)
                    _versionRequest.value = null
                    _versionCleared.emit(requested)
                }

                answer is VersionRequest.Available -> {
                    afterUninstall = pending
                    _versionRequest.value = VersionRequest.NeedsUninstall(versionCode, leavingName)
                }

                else -> _versionRequest.value = VersionRequest.UninstallRefused(versionCode)
            }
        }
    }

    /** Fork: the user agreed to lose the app's data — uninstall, then install the version. */
    fun uninstallForVersion() {
        val pending = afterUninstall ?: return
        afterUninstall = pending.copy(uninstallAskedAt = System.currentTimeMillis())
        _versionRequest.value = null
        AppInstaller.uninstall(context, pending.app.packageName)
    }

    fun dismissVersionRequest() {
        afterUninstall = null
        _versionRequest.value = null
    }

    private fun onUninstalledForVersion() {
        val pending = afterUninstall ?: return
        afterUninstall = null
        // Only the uninstall just agreed to counts. One that comes later — the system's
        // question was declined, and the app removed by hand some time after — installs nothing.
        val age = System.currentTimeMillis() - pending.uninstallAskedAt
        if (pending.uninstallAskedAt == 0L || age > UNINSTALL_WINDOW_MS) return
        viewModelScope.launch(Dispatchers.IO) {
            applyHold(pending)
            if (hasSpaceFor(pending.app)) downloadHelper.enqueueApp(pending.app)
        }
    }

    private suspend fun applyHold(pending: PendingVersion) {
        if (!pending.hold) return
        val steppingDown = pending.leavingVersionCode > pending.app.versionCode
        withContext(Dispatchers.IO) {
            miseVersions.holdAt(
                pending.app.packageName,
                if (steppingDown) pending.leavingVersionCode else 0L,
                pending.leavingVersionName
            )
        }
    }

    suspend fun getNewTrackers(packageName: String, installedVersionCode: Long) =
        exodusRepository.newTrackers(packageName, installedVersionCode)

    private fun fetchPlexusReport(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _plexusScores.value = getPlexusReport(packageName)?.report?.scores
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to fetch compatibility report", exception)
                _plexusScores.value = null
            }
        }
    }

    private fun getPlexusReport(packageName: String): PlexusReport? {
        val url = "${Constants.PLEXUS_API_URL}/$packageName/?scores=true".toHttpUrl()
        val body = okHttpClient.newCall(Request(url = url)).execute().use { response ->
            response.body.string()
        }
        return json.decodeFromString<PlexusReport>(body)
    }

    private companion object {
        const val UNINSTALL_WINDOW_MS = 3 * 60 * 1000L

        val categoryCache = ConcurrentHashMap<ContentType, List<Category>>()
    }
}
