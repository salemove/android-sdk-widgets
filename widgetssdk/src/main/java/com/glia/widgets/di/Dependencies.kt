package com.glia.widgets.di

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.os.Build
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import com.glia.telemetry_lib.EventAttribute
import com.glia.telemetry_lib.GliaLogger
import com.glia.telemetry_lib.GliaTelemetry
import com.glia.telemetry_lib.GlobalAttribute
import com.glia.telemetry_lib.LogEvents
import com.glia.widgets.BuildConfig
import com.glia.widgets.GliaWidgets
import com.glia.widgets.GliaWidgets.TAG
import com.glia.widgets.GliaWidgetsConfig
import com.glia.widgets.GliaWidgetsException
import com.glia.widgets.authentication.Authentication
import com.glia.widgets.callbacks.OnComplete
import com.glia.widgets.callbacks.OnError
import com.glia.widgets.callvisualizer.CallVisualizerActivityWatcher
import com.glia.widgets.engagement.completion.EngagementCompletionActivityWatcher
import com.glia.widgets.entrywidget.EntryWidget
import com.glia.widgets.entrywidget.EntryWidgetImpl
import com.glia.widgets.fcm.PushNotifications
import com.glia.widgets.fcm.PushNotificationsImpl
import com.glia.widgets.filepreview.data.source.local.DownloadsFolderDataSource
import com.glia.widgets.helper.ApplicationLifecycleManager
import com.glia.widgets.helper.DeviceMonitor
import com.glia.widgets.helper.GliaActivityManagerImpl
import com.glia.widgets.helper.IntentHelper
import com.glia.widgets.helper.IntentHelperImpl
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.Logger.SITE_ID_KEY
import com.glia.widgets.helper.Logger.addGlobalMetadata
import com.glia.widgets.helper.ResourceProvider
import com.glia.widgets.helper.orNotApplicable
import com.glia.widgets.helper.runIntegratorCallback
import com.glia.widgets.helper.rx.GliaWidgetsSchedulers
import com.glia.widgets.helper.rx.Schedulers
import com.glia.widgets.helper.stringValue
import com.glia.widgets.internal.audio.AudioControlManager
import com.glia.widgets.internal.audio.domain.OnAudioStartedUseCase
import com.glia.widgets.internal.authentication.AuthenticationManager
import com.glia.widgets.internal.authentication.toCoreType
import com.glia.widgets.internal.callvisualizer.CallVisualizerManager
import com.glia.widgets.internal.chathead.BubbleContextEvent
import com.glia.widgets.internal.chathead.ChatBubbleContract
import com.glia.widgets.internal.chathead.ChatHeadManager
import com.glia.widgets.internal.dialog.PermissionDialogManager
import com.glia.widgets.internal.notification.OngoingCallNotificationManager
import com.glia.widgets.internal.notification.device.INotificationManager
import com.glia.widgets.internal.notification.device.NotificationManager
import com.glia.widgets.internal.permissions.PermissionManager
import com.glia.widgets.launcher.ActivityLauncher
import com.glia.widgets.launcher.ActivityLauncherImpl
import com.glia.widgets.launcher.ConfigurationManager
import com.glia.widgets.launcher.ConfigurationManagerImpl
import com.glia.widgets.launcher.EngagementLauncher
import com.glia.widgets.launcher.EngagementLauncherImpl
import com.glia.widgets.lifecycle.LifecycleEvents
import com.glia.widgets.lifecycle.LifecycleEventsImpl
import com.glia.widgets.liveobservation.LiveObservation
import com.glia.widgets.liveobservation.LiveObservationImpl
import com.glia.widgets.locale.LocaleProvider
import com.glia.widgets.operator.OperatorRequestActivityWatcher
import com.glia.widgets.permissions.ActivityWatcherForPermissionsRequest
import com.glia.widgets.secureconversations.SecureConversations
import com.glia.widgets.secureconversations.SecureConversationsImpl
import com.glia.widgets.view.dialog.UiComponentsActivityWatcher
import com.glia.widgets.view.dialog.UiComponentsDispatcher
import com.glia.widgets.view.dialog.UiComponentsDispatcherImpl
import com.glia.widgets.view.head.ActivityWatcherForChatHead
import com.glia.widgets.view.snackbar.liveobservation.ActivityWatcherForLiveObservation
import com.glia.widgets.view.unifiedui.theme.UnifiedThemeManager
import com.twilio.audioswitch.AudioSwitch
import java.io.File


@VisibleForTesting
internal const val IMAGE_CACHE_DIR: String = "glia_image_cache"

// Kept small, because the host app can have its own image cache next to this one
private const val IMAGE_MEMORY_CACHE_PERCENT: Double = 0.1

internal object Dependencies {
    @JvmStatic
    val gliaThemeManager = UnifiedThemeManager()
    private val authenticationManagerProvider = AuthenticationManagerProvider()

    @JvmStatic
    lateinit var controllerFactory: ControllerFactory
        @VisibleForTesting set
    lateinit var notificationManager: INotificationManager
        @VisibleForTesting set

    @JvmStatic
    lateinit var callVisualizerManager: CallVisualizerManager
        private set

    lateinit var ongoingCallNotificationManager: OngoingCallNotificationManager
        @VisibleForTesting set

    @JvmStatic
    lateinit var useCaseFactory: UseCaseFactory
        @VisibleForTesting set

    private lateinit var managerFactory: ManagerFactory

    var gliaCore: GliaCore = GliaCoreImpl()
        @VisibleForTesting set

    @JvmStatic
    lateinit var resourceProvider: ResourceProvider
        @VisibleForTesting set
    lateinit var localeProvider: LocaleProvider
        @VisibleForTesting set
    var schedulers: Schedulers = GliaWidgetsSchedulers()
        @VisibleForTesting set

    @JvmStatic
    var configurationManager: ConfigurationManager = ConfigurationManagerImpl()
        @VisibleForTesting set

    @JvmStatic
    val intentHelper: IntentHelper by lazy { IntentHelperImpl() }

    @JvmStatic
    val activityLauncher: ActivityLauncher by lazy {
        ActivityLauncherImpl(intentHelper, repositoryFactory.engagementRepository)
    }

    @JvmStatic
    val engagementLauncher: EngagementLauncher by lazy {
        EngagementLauncherImpl(
            activityLauncher = activityLauncher,
            configurationManager = configurationManager,
            uiComponentsDispatcher = uiComponentsDispatcher,
            hasOngoingSecureConversationUseCase = useCaseFactory.hasOngoingSecureConversationUseCase,
            isQueueingOrLiveEngagementUseCase = useCaseFactory.isQueueingOrEngagementUseCase,
            engagementTypeUseCase = useCaseFactory.engagementTypeUseCase
        )
    }

    @JvmStatic
    val entryWidget: EntryWidget
        get() = EntryWidgetImpl(
            activityLauncher,
            gliaThemeManager,
            controllerFactory.entryWidgetHideController,
            useCaseFactory.hasOngoingSecureConversationUseCase
        )

    @JvmStatic
    val pushNotifications: PushNotifications by lazy {
        PushNotificationsImpl(
            gliaCore.pushNotifications,
            controllerFactory.secureMessagingPushController,
            controllerFactory.interactionPushController,
            controllerFactory.pushClickHandlerController
        )
    }

    @JvmStatic
    lateinit var repositoryFactory: RepositoryFactory
        @VisibleForTesting set

    @VisibleForTesting
    val uiComponentsDispatcher: UiComponentsDispatcher by lazy { UiComponentsDispatcherImpl() }

    private val authenticationRequestCallback: () -> Unit
        get() = useCaseFactory.getRequestPushNotificationDuringAuthenticationUseCase(uiComponentsDispatcher)::invoke

    @JvmStatic
    val secureConversations: SecureConversations by lazy {
        SecureConversationsImpl(gliaCore.secureConversations)
    }

    @JvmStatic
    val liveObservation: LiveObservation by lazy {
        LiveObservationImpl(gliaCore.liveObservation)
    }

    @JvmStatic
    val lifecycleEvents: LifecycleEvents by lazy {
        LifecycleEventsImpl(useCaseFactory.gliaLifecycleEventUseCase)
    }

    private val applicationLifecycleManager: ApplicationLifecycleManager by lazy {
        ApplicationLifecycleManager()
    }

    private var imageLoader: ImageLoader? = null

    /**
     * The SDK's own image loader. Coil's singleton is shared with the host app, so clearing it on logout would
     * also drop the host's images. The disk folder must be set, or Coil uses the one of its singleton.
     */
    @Synchronized
    @JvmStatic
    fun imageLoader(context: Context): ImageLoader = imageLoader ?: createImageLoader(context.applicationContext).also { imageLoader = it }

    private fun createImageLoader(appContext: Context): ImageLoader = ImageLoader.Builder(appContext)
        .memoryCache { MemoryCache.Builder().maxSizePercent(appContext, IMAGE_MEMORY_CACHE_PERCENT).build() }
        .diskCache { DiskCache.Builder().directory(File(appContext.cacheDir, IMAGE_CACHE_DIR)).build() }
        .build()

    @Synchronized
    @JvmStatic
    fun onAppCreate(application: Application) {
        if (this::resourceProvider.isInitialized) {
            return
        }

        resourceProvider = ResourceProvider(application.baseContext)
        localeProvider = LocaleProvider(resourceProvider)
        val downloadsFolderDataSource = DownloadsFolderDataSource(application)
        val deviceMonitor = DeviceMonitor(application, gliaCore)
        repositoryFactory = RepositoryFactory(gliaCore, downloadsFolderDataSource, configurationManager, deviceMonitor)

        val permissionManager = PermissionManager(
            application,
            ContextCompat::checkSelfPermission,
            repositoryFactory.permissionsRequestRepository,
            Build.VERSION.SDK_INT
        )

        notificationManager = NotificationManager(application)
        val audioControlManager = AudioControlManager { AudioSwitch(application) }
        useCaseFactory = UseCaseFactory(
            repositoryFactory,
            permissionManager,
            PermissionDialogManager(application),
            configurationManager,
            audioControlManager,
            authenticationManagerProvider,
            schedulers,
            localeProvider,
            gliaCore,
            application
        )
        initAudioControlManager(audioControlManager, useCaseFactory.createOnAudioStartedUseCase())
        ongoingCallNotificationManager = OngoingCallNotificationManager(
            useCaseFactory.engagementStateUseCase,
            useCaseFactory.visitorMediaUseCase,
            useCaseFactory.operatorMediaUseCase,
            useCaseFactory.acceptMediaUpgradeOfferUseCase,
            useCaseFactory.createCallNotificationUseCase(),
            permissionManager,
            notificationManager
        )
        application.registerActivityLifecycleCallbacks(ongoingCallNotificationManager)

        managerFactory = ManagerFactory(useCaseFactory)
        clearSharedAttachmentsCache()

        controllerFactory = ControllerFactory(
            repositoryFactory,
            useCaseFactory,
            managerFactory,
            gliaCore,
            applicationLifecycleManager,
            notificationManager,
            configurationManager,
            uiComponentsDispatcher,
            deviceMonitor,
            ChatHeadManager(application)
        )
        initApplicationLifecycleObserver(applicationLifecycleManager, controllerFactory.chatBubbleController)

        val callVisualizerActivityWatcher = CallVisualizerActivityWatcher(
            controllerFactory.callVisualizerController,
            GliaActivityManagerImpl(),
            localeProvider,
            gliaThemeManager,
            activityLauncher
        )

        application.registerActivityLifecycleCallbacks(callVisualizerActivityWatcher)

        val activityWatcherForChatHead = ActivityWatcherForChatHead(
            controllerFactory.chatBubbleController,
            activityLauncher
        )
        application.registerActivityLifecycleCallbacks(activityWatcherForChatHead)

        val activityWatcherForLiveObservation = ActivityWatcherForLiveObservation(
            localeProvider,
            gliaThemeManager,
            controllerFactory.activityWatcherForLiveObservationController
        )
        application.registerActivityLifecycleCallbacks(activityWatcherForLiveObservation)

        val activityWatcherForPermissionsRequest = ActivityWatcherForPermissionsRequest(
            controllerFactory.permissionsController
        )
        application.registerActivityLifecycleCallbacks(activityWatcherForPermissionsRequest)

        callVisualizerManager = CallVisualizerManager(
            useCaseFactory.visitorCodeViewBuilderUseCase,
            controllerFactory.callVisualizerController
        )

        val engagementCompletionActivityWatcher = EngagementCompletionActivityWatcher(
            controllerFactory.endEngagementController,
            GliaActivityManagerImpl(),
            activityLauncher
        )
        application.registerActivityLifecycleCallbacks(engagementCompletionActivityWatcher)

        val operatorRequestActivityWatcher = OperatorRequestActivityWatcher(
            controllerFactory.operatorRequestController,
            activityLauncher,
            GliaActivityManagerImpl()
        )
        application.registerActivityLifecycleCallbacks(operatorRequestActivityWatcher)

        application.registerActivityLifecycleCallbacks(
            UiComponentsActivityWatcher(
                GliaActivityManagerImpl(),
                uiComponentsDispatcher,
                localeProvider,
                gliaThemeManager,
                activityLauncher
            )
        )
    }

    @JvmStatic
    fun onSdkInit(gliaWidgetsConfig: GliaWidgetsConfig, onComplete: OnComplete, onError: OnError) {
        initLogger(gliaWidgetsConfig)
        Logger.i(TAG, "Initialize Glia Widgets SDK")

        gliaCore.init(gliaWidgetsConfig, onComplete = {
            initializeWidgets(gliaWidgetsConfig)
            runIntegratorCallback { onComplete.onComplete() }
            GliaLogger.i(LogEvents.WIDGETS_SDK_CONFIGURED)
        }, onError = onError)

        setupLoggingMetadata(gliaWidgetsConfig)
        gliaThemeManager.applyJsonConfig(gliaWidgetsConfig.uiJsonRemoteConfig)
    }

    private fun initializeWidgets(gliaWidgetsConfig: GliaWidgetsConfig) {
        controllerFactory.init()
        repositoryFactory.initialize()
        configurationManager.applyConfiguration(gliaWidgetsConfig)
        localeProvider.setCompanyName(gliaWidgetsConfig.companyName)

        // Must stay last: flushes a push notification click parked before initialization, and the flush
        // reads the repositories wired up above.
        controllerFactory.pushClickHandlerController.onSdkInitialized()
    }

    // Copies made for opening or sharing local attachments are only needed while the process that made them is alive.
    @SuppressLint("CheckResult")
    private fun clearSharedAttachmentsCache() {
        useCaseFactory.shareableLocalAttachmentUriUseCase.clearCache().subscribe({}, {
            Logger.w(TAG, "Failed to clear shared attachments cache: ${it.javaClass.simpleName}")
        })
    }

    private fun setupLoggingMetadata(gliaWidgetsConfig: GliaWidgetsConfig) {
        addGlobalMetadata(mapOf(Pair(SITE_ID_KEY, gliaWidgetsConfig.siteId.orNotApplicable)))
    }

    private fun initLogger(gliaWidgetsConfig: GliaWidgetsConfig) {
//        TelemetryHelper.init(gliaConfig) // TODO: improve telemetry initialization strategy
        GliaTelemetry.setGlobalAttribute(GlobalAttribute.SdkWidgetsVersion, BuildConfig.GLIA_WIDGETS_SDK_VERSION)
        GliaLogger.i(LogEvents.WIDGETS_SDK_CONFIGURING) {
            put(EventAttribute.Environment, gliaWidgetsConfig.region?.stringValue.orNotApplicable)
            put(EventAttribute.LocaleCode, gliaWidgetsConfig.manualLocaleOverride)
        }
    }

    @JvmStatic
    fun gliaCore(): GliaCore {
        return gliaCore
    }

    @JvmStatic
    fun getAuthenticationManager(behavior: Authentication.Behavior): AuthenticationManager =
        AuthenticationManager(gliaCore.getAuthentication(behavior.toCoreType()), authenticationRequestCallback, schedulers.mainScheduler).apply {
            authenticationManagerProvider.authenticationManager = this
        }

    private fun initApplicationLifecycleObserver(lifecycleManager: ApplicationLifecycleManager, chatBubbleController: ChatBubbleContract.Controller) {
        lifecycleManager.addObserver { _, event: Lifecycle.Event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    // Moved to on pause due to "IllegalStateException: Not allowed to start service app is in background"
                    // Related bug ticket MOB-4011
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && GliaWidgets.isInitialized()) {
                        notificationManager.startNotificationRemovalService()
                    }
                }

                Lifecycle.Event.ON_STOP -> chatBubbleController.onContextEvent(BubbleContextEvent.AppBackgrounded)
                Lifecycle.Event.ON_DESTROY -> chatBubbleController.onDestroy()
                else -> { /* no-op */
                }
            }
        }
    }

    private fun initAudioControlManager(audioControlManager: AudioControlManager, onAudioStartedUseCase: OnAudioStartedUseCase) {
        audioControlManager.init(onAudioStartedUseCase())
    }

    fun destroyControllers() {
        controllerFactory.destroyControllers()
    }

    @JvmStatic
    fun destroyControllersAndResetEngagementData() {
        repositoryFactory.engagementRepository.reset()

        destroyControllers()
        useCaseFactory.createClearVisitorDataUseCase(notificationManager).invoke()
        controllerFactory.pushClickHandlerController.clearPendingClicks()
        //This function is called when the clear visitor session or de-authenticate is called
        //so these are the cases, where potentially the dialog can be shown
        uiComponentsDispatcher.dismissDialog()
        // Without a live engagement nothing else closes the screens, and they still show the outgoing visitor's data
        uiComponentsDispatcher.finishActivities()
    }

    fun destroyControllersAndResetQueueing() {
        controllerFactory.destroyControllersForAuthentication()
        repositoryFactory.engagementRepository.cancelQueuing()
    }

    internal class AuthenticationManagerProvider {
        @JvmField
        var authenticationManager: Authentication? = null
    }
}
