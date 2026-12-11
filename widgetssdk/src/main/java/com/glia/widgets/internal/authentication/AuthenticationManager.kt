package com.glia.widgets.internal.authentication

import com.glia.telemetry_lib.GliaLogger
import com.glia.widgets.authentication.Authentication
import com.glia.widgets.callbacks.OnComplete
import com.glia.widgets.callbacks.OnError
import com.glia.widgets.di.Dependencies
import com.glia.widgets.di.Dependencies.repositoryFactory
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.TAG
import com.glia.widgets.helper.runIntegratorCallback
import com.glia.widgets.toWidgetsType
import io.reactivex.rxjava3.core.Scheduler
import com.glia.androidsdk.visitor.Authentication as CoreAuthentication

/**
 * Wrapper class for {@link com.glia.androidsdk.visitor.Authentication}
 * Its purpose is to execute Widgets-specific code (e.g. destroy controllers)
 *
 */
internal class AuthenticationManager(
    private val authentication: CoreAuthentication,
    private val onAuthenticationRequestedCallback: () -> Unit,
    private val mainScheduler: Scheduler
) : Authentication {

    override val isAuthenticated: Boolean
        get() = authentication.isAuthenticated

    override fun setBehavior(behavior: Authentication.Behavior) {
        GliaLogger.logMethodUse(Authentication::class, "setBehavior", "behavior")
        authentication.setBehavior(behavior.toCoreType())
    }

    override fun authenticate(jwtToken: String, externalAccessToken: String?, onComplete: OnComplete, onError: OnError) {
        GliaLogger.logMethodUse(Authentication::class, "authenticate")

        // Core refuses to authenticate a visitor that is already authenticated, so its screens stay.
        // Core is still called below, so the refusal reaches onError.
        if (!authentication.isAuthenticated) {
            onAuthenticationRequestedCallback()
            Dependencies.destroyControllersAndResetQueueing()
        }

        Logger.i(TAG, "Authenticate. Is external access token used: ${externalAccessToken != null}")
        authentication.authenticate(
            jwtToken,
            externalAccessToken,
            onSuccess = {
                //Here we need to subscribe to secure conversations repository to get the data for authenticated visitors
                repositoryFactory.secureConversationsRepository.subscribe()
                runIntegratorCallback { onComplete.onComplete() }
                reportAuthenticationAttempt()
            },
            onFailure = {
                runIntegratorCallback { onError.onError(it.toWidgetsType()) }
                reportAuthenticationAttempt()
            }
        )
    }

    override fun deauthenticate(stopPushNotifications: Boolean, onComplete: OnComplete, onError: OnError) {
        GliaLogger.logMethodUse(Authentication::class, "deauthenticate")
        Logger.i(TAG, "Unauthenticate")

        //Need to cancel queueing before de-authentication, because it uses current visitor id, so after de-authentication will be impossible.
        repositoryFactory.engagementRepository.cancelQueuing()

        authentication.deauthenticate(
            stopPushNotifications,
            onSuccess = {
                //Reset controllers and data on success block, to keep current engagement interactive in case de-authentication is forbidden during engagement
                Dependencies.destroyControllersAndResetEngagementData()

                //Here we reset the secure conversations repository to clear the data, because the visitor is de-authenticated
                //and we don't need secure conversations data for un-authenticated visitors.
                repositoryFactory.secureConversationsRepository.unsubscribeAndResetData()

                runIntegratorCallback { onComplete.onComplete() }
            },
            onFailure = { runIntegratorCallback { onError.onError(it.toWidgetsType()) } }
        )
    }

    override fun refresh(jwtToken: String, externalAccessToken: String?, onComplete: OnComplete, onError: OnError) {
        GliaLogger.logMethodUse(Authentication::class, "refresh")
        Logger.i(TAG, "Refresh authentication")
        authentication.refresh(
            jwtToken,
            externalAccessToken,
            onSuccess = { runIntegratorCallback { onComplete.onComplete() } },
            onFailure = { runIntegratorCallback { onError.onError(it.toWidgetsType()) } }
        )
    }

    override fun setTokenExpiredListener(listener: Authentication.TokenExpiredListener?) {
        GliaLogger.logMethodUse(Authentication::class, "setTokenExpiredListener", "listener")
        authentication.setTokenExpiredListener(
            listener?.let { CoreAuthentication.TokenExpiredListener { mainScheduler.scheduleDirect { runIntegratorCallback(it::onTokenExpired) } } }
        )
    }

    //A failed authentication must be reported as well, so every outcome has to report the attempt.
    private fun reportAuthenticationAttempt() {
        Dependencies.controllerFactory.pushClickHandlerController.onAuthenticationAttempt()
    }
}

internal fun Authentication.Behavior.toCoreType(): CoreAuthentication.Behavior =
    when (this) {
        Authentication.Behavior.FORBIDDEN_DURING_ENGAGEMENT -> CoreAuthentication.Behavior.FORBIDDEN_DURING_ENGAGEMENT
        Authentication.Behavior.ALLOWED_DURING_ENGAGEMENT -> CoreAuthentication.Behavior.ALLOWED_DURING_ENGAGEMENT
    }
