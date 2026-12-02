/*
 * SPDX-FileCopyrightText: 2021 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.Constants
import com.aurora.extensions.TAG
import com.aurora.gplayapi.session.AuthenticatedSession
import com.aurora.gplayapi.session.TokenType
import com.aurora.store.AuroraApp
import com.aurora.store.R
import com.aurora.store.data.event.AuthEvent
import com.aurora.store.data.model.AccountType
import com.aurora.store.data.model.AuthState
import com.aurora.store.data.providers.AccountProvider
import com.aurora.store.data.providers.AuthProvider
import com.aurora.store.data.providers.GoogleAccountTokenProvider
import com.aurora.store.util.AC2DMTask
import com.aurora.store.util.PackageUtil
import com.aurora.store.util.Preferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SESSION_CHECK_RETRIES = 5
private const val SESSION_CHECK_RETRY_DELAY = 1000L

@HiltViewModel
class AuthViewModel @Inject constructor(
    val authProvider: AuthProvider,
    @ApplicationContext private val context: Context,
    private val aC2DMTask: AC2DMTask,
    private val tokenProvider: GoogleAccountTokenProvider
) : ViewModel() {

    /**
     * Google accounts already present on-device (via microG), so the splash screen can offer
     * them in our own themed sheet instead of the system's un-styleable account chooser.
     */
    suspend fun systemGoogleAccountEmails(): List<String> = withContext(Dispatchers.IO) {
        tokenProvider.systemGoogleAccountEmails()
    }

    private val _authState: MutableStateFlow<AuthState> = MutableStateFlow(AuthState.Init)
    val authState = _authState.asStateFlow()

    /** Emits null once a Google account (non-default) is added, otherwise the error to show. */
    private val _accountAdded = MutableSharedFlow<String?>()
    val accountAdded = _accountAdded.asSharedFlow()

    private var sessionChecked = false

    /** Only the splash screen should call this: a failed check rebuilds the default session. */
    fun checkSession() {
        if (sessionChecked) return
        sessionChecked = true
        updateAuthState()
        viewModelScope.launch {
            authProvider.sessionRejections.drop(1).collect { updateAuthState() }
        }
    }

    fun buildMicroGAuthData(
        email: String,
        oldToken: String?,
        activity: Activity?,
        onError: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                val token = tokenProvider.fetchAuthToken(email, oldToken, activity)
                buildGoogleAuthData(email, token, TokenType.AUTH)
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to get authToken for Google login", exception)
                _authState.value =
                    AuthState.Failed(context.getString(R.string.failed_to_generate_session))
                onError()
            }
        }
    }

    fun buildGoogleAuthData(email: String, token: String, tokenType: TokenType) {
        _authState.value = AuthState.Fetching
        viewModelScope.launch(Dispatchers.IO) {
            try {
                verifyAndSaveAuth(
                    authProvider.buildGoogleAuthData(email, token, tokenType).getOrThrow(),
                    AccountType.GOOGLE
                )
            } catch (exception: Exception) {
                _authState.value =
                    AuthState.Failed(context.getString(R.string.failed_to_generate_session))
                Log.e(TAG, "Failed to generate Session", exception)
            }
        }
    }

    /**
     * Adds a Google account WITHOUT changing the active default (used by the account screen's
     * "add account" flow). Does not touch [authState], so the current session/UI is unaffected.
     * Re-syncs the prefs to the real default afterwards, because the AC2DM step
     * ([buildAuthData]) writes the new account's e-mail/token into the legacy prefs mid-flow.
     */
    fun addGoogleAuthData(email: String, token: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val authData = authProvider
                    .buildGoogleAuthData(email, token, TokenType.AAS)
                    .getOrThrow()
                require(authData.authToken.isNotEmpty() && authData.deviceConfigToken.isNotEmpty())
                authProvider.persistAccount(
                    authData = authData,
                    accountType = AccountType.GOOGLE,
                    authViaMicroG = false,
                    makeDefault = false
                )
            }
            authProvider.syncDefaultToPrefs()
            _accountAdded.emit(
                result.exceptionOrNull()?.let {
                    googleLoginError(it, R.string.failed_to_generate_session)
                }
            )
        }
    }

    fun buildAnonymousAuthData() {
        _authState.value = AuthState.Fetching
        viewModelScope.launch(Dispatchers.IO) {
            try {
                verifyAndSaveAuth(
                    authProvider.buildAnonymousAuthData().getOrThrow(),
                    AccountType.ANONYMOUS
                )
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to generate Session", exception)
                val message = when (exception) {
                    is UnknownHostException -> context.getString(R.string.check_connectivity)
                    else -> exception.message.toString()
                }

                _authState.value = AuthState.Failed(message)
            }
        }
    }

    fun buildAuthData(context: Context, email: String, oauthToken: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = aC2DMTask.getAC2DMResponse(email, oauthToken)
                if (response.isNotEmpty()) {
                    val aasToken = response["Token"]
                    if (aasToken != null) {
                        val accountEmail = response["Email"]?.takeIf { it.isNotBlank() } ?: email
                        Preferences.putString(context, Constants.ACCOUNT_EMAIL_PLAIN, accountEmail)
                        Preferences.putString(context, Constants.ACCOUNT_AAS_PLAIN, aasToken)
                        AuroraApp.events.send(
                            AuthEvent.GoogleLogin(true, accountEmail, aasToken)
                        )
                    } else {
                        Preferences.putString(context, Constants.ACCOUNT_EMAIL_PLAIN, "")
                        Preferences.putString(context, Constants.ACCOUNT_AAS_PLAIN, "")
                        AuroraApp.events.send(AuthEvent.GoogleLogin(false, "", ""))
                    }
                } else {
                    AuroraApp.events.send(AuthEvent.GoogleLogin(false, "", ""))
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Failed to build AuthData", exception)
                AuroraApp.events.send(
                    AuthEvent.GoogleLogin(
                        success = false,
                        email = "",
                        token = "",
                        error = googleLoginError(exception, R.string.toast_aas_token_failed)
                    )
                )
            }
        }
    }

    private fun googleLoginError(exception: Throwable, @StringRes fallback: Int): String =
        context.getString(
            when (exception) {
                is SocketTimeoutException -> R.string.google_login_timeout
                is UnknownHostException, is ConnectException -> R.string.check_connectivity
                else -> fallback
            }
        )

    fun retry() = updateAuthState()

    private fun updateAuthState() {
        if (_authState.value != AuthState.Fetching) {
            if (authProvider.isSessionRepeatedlyRejected) {
                Log.w(TAG, "Session rejected again right after re-validation, not retrying")
                _authState.value = AuthState.Failed(context.getString(R.string.session_rejected))
            } else if (AccountProvider.isLoggedIn(context)) {
                _authState.value = AuthState.Available
                buildSavedAuthData()
            } else {
                _authState.value = AuthState.Unavailable
            }
        }
    }

    /**
     * Refreshes a saved device-account (microG) session, always non-interactively.
     *
     * The interactive AccountManager.getAuthToken overload must never be used here. When the
     * Google account has been removed from the device, microG still offers its package-override
     * consent dialog, but "Allow" persists the grant with `setUserData()` on an account that no
     * longer exists — a silent no-op in AccountManagerService — so the very next check fails and
     * the dialog reappears forever, with no way off the splash screen. Non-interactively the
     * request simply fails, and a session we cannot refresh is dropped for the login buttons.
     *
     * Consent is granted once at sign-in, where the request does carry an Activity, so a healthy
     * session never needs UI to refresh.
     */
    private suspend fun refreshDeviceAccountSession(email: String, oldToken: String) {
        val canUseMicroG = PackageUtil.hasSupportedMicroGVariant(context) &&
            Preferences.getBoolean(context, Preferences.PREFERENCE_MICROG_AUTH, true)

        val token = if (canUseMicroG) {
            runCatching { tokenProvider.fetchAuthToken(email, oldToken.ifBlank { null }) }
                .onFailure { Log.i(TAG, "Could not refresh the device-account session", it) }
                .getOrNull()
        } else {
            Log.i(TAG, "microG sign-in is unavailable, dropping the device-account session")
            null
        }

        if (token != null) {
            buildGoogleAuthData(email, token, TokenType.AUTH)
        } else {
            signOutStaleSession()
        }
    }

    /**
     * Called when microG could not mint a token — consent denied or cancelled, or the account
     * gone. Drops the session rather than leaving the splash spinning on a dead account.
     */
    fun onDeviceAccountUnavailable() {
        viewModelScope.launch(Dispatchers.IO) { signOutStaleSession() }
    }

    /** Drops a session that can no longer be refreshed and returns to the login buttons. */
    private fun signOutStaleSession() {
        authProvider.removeAuthData(context)
        authProvider.logout()
        _authState.value = AuthState.SignedOut
    }

    private fun buildSavedAuthData() = viewModelScope.launch(Dispatchers.IO) {
        try {
            if (isSavedAuthDataValidWithRetry()) {
                _authState.value = AuthState.Valid
            } else {
                // Generate and validate new auth
                when (AccountProvider.getAccountType(context)) {
                    AccountType.ANONYMOUS -> buildAnonymousAuthData()

                    AccountType.GOOGLE -> {
                        val email = AccountProvider.getLoginEmail(context)
                        val tokenPair = AccountProvider.getLoginToken(context)

                        if (email == null || tokenPair == null) {
                            throw Exception()
                        }

                        when (tokenPair.second) {
                            TokenType.AAS -> {
                                buildGoogleAuthData(email, tokenPair.first, TokenType.AAS)
                            }

                            TokenType.AUTH -> {
                                refreshDeviceAccountSession(email, tokenPair.first)
                            }
                        }
                    }
                }
            }
        } catch (exception: Exception) {
            val error = when (exception) {
                is UnknownHostException -> context.getString(R.string.title_no_network)
                is IOException -> context.getString(R.string.server_unreachable)
                else -> context.getString(R.string.bad_request)
            }
            _authState.value = AuthState.Failed(error)
        }
    }

    /**
     * The saved-session check, repeated when the network is not there yet.
     *
     * The first request of a cold start can fail at once although the phone is online — seen
     * when the app is launched right after being unfrozen while a VPN is up: the name lookup
     * fails, and a second later the same request goes through. Nothing would send it again, as
     * the splash retries only when the network status changes. Only the failures that come back
     * immediately are repeated; a timeout has already taken its time.
     */
    private suspend fun isSavedAuthDataValidWithRetry(): Boolean {
        repeat(SESSION_CHECK_RETRIES) { attempt ->
            try {
                return authProvider.isSavedAuthDataValid()
            } catch (exception: IOException) {
                if (exception !is UnknownHostException && exception !is ConnectException) {
                    throw exception
                }
                Log.i(TAG, "Session check failed (${attempt + 1}), trying again", exception)
                delay(SESSION_CHECK_RETRY_DELAY)
            }
        }
        return authProvider.isSavedAuthDataValid()
    }

    private suspend fun verifyAndSaveAuth(
        authData: AuthenticatedSession,
        accountType: AccountType
    ) {
        _authState.value = AuthState.Verifying
        if (authData.authToken.isNotEmpty() && authData.deviceConfigToken.isNotEmpty()) {
            authProvider.saveAuthData(authData)
            val tokenType =
                if (authData.aasToken.isNullOrBlank()) TokenType.AUTH else TokenType.AAS
            AccountProvider.login(
                context,
                authData.email,
                authData.aasToken?.ifBlank { authData.authToken } ?: authData.authToken,
                tokenType,
                accountType
            )
            // Record whether this Google session relies on microG's AccountManager so we
            // can warn the user if microG is later uninstalled.
            Preferences.putBoolean(
                context,
                Preferences.PREFERENCE_AUTH_VIA_MICROG,
                accountType == AccountType.GOOGLE &&
                    tokenType == TokenType.AUTH &&
                    PackageUtil.hasSupportedMicroGVariant(context)
            )
            authProvider.persistAccount(
                authData = authData,
                accountType = accountType,
                authViaMicroG = Preferences.getBoolean(
                    context,
                    Preferences.PREFERENCE_AUTH_VIA_MICROG,
                    false
                ),
                makeDefault = true
            )
            _authState.value = AuthState.SignedIn
        } else {
            authProvider.removeAuthData(context)
            authProvider.logout()
            _authState.value =
                AuthState.Failed(context.getString(R.string.failed_to_generate_session))
        }
    }
}
