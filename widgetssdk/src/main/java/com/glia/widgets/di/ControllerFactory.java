package com.glia.widgets.di;

import androidx.annotation.NonNull;

import com.glia.widgets.call.CallContract;
import com.glia.widgets.call.CallController;
import com.glia.widgets.callvisualizer.VisitorCodeContract;
import com.glia.widgets.callvisualizer.controller.CallVisualizerContract;
import com.glia.widgets.callvisualizer.controller.CallVisualizerController;
import com.glia.widgets.callvisualizer.controller.VisitorCodeController;
import com.glia.widgets.chat.ChatContract;
import com.glia.widgets.chat.controller.ChatController;
import com.glia.widgets.engagement.completion.EngagementCompletionContract;
import com.glia.widgets.engagement.completion.EngagementCompletionController;
import com.glia.widgets.entrywidget.EntryWidgetContract;
import com.glia.widgets.entrywidget.EntryWidgetController;
import com.glia.widgets.entrywidget.EntryWidgetHideController;
import com.glia.widgets.filepreview.ui.ImagePreviewContract;
import com.glia.widgets.filepreview.ui.ImagePreviewController;
import com.glia.widgets.helper.ApplicationLifecycleManager;
import com.glia.widgets.helper.DeviceMonitor;
import com.glia.widgets.helper.IntentHelperImpl;
import com.glia.widgets.helper.Logger;
import com.glia.widgets.helper.TimeCounter;
import com.glia.widgets.internal.dialog.DialogContract;
import com.glia.widgets.internal.dialog.DialogController;
import com.glia.widgets.internal.notification.device.INotificationManager;
import com.glia.widgets.launcher.ConfigurationManager;
import com.glia.widgets.messagecenter.MessageCenterContract;
import com.glia.widgets.messagecenter.MessageCenterController;
import com.glia.widgets.operator.OperatorRequestContract;
import com.glia.widgets.operator.OperatorRequestController;
import com.glia.widgets.permissions.PermissionsRequestContract;
import com.glia.widgets.permissions.controller.PermissionsRequestController;
import com.glia.widgets.push.notifications.PushClickHandlerController;
import com.glia.widgets.push.notifications.PushClickHandlerControllerImpl;
import com.glia.widgets.push.notifications.InteractionPushController;
import com.glia.widgets.push.notifications.InteractionPushControllerImpl;
import com.glia.widgets.push.notifications.SecureMessagingPushController;
import com.glia.widgets.push.notifications.SecureMessagingPushControllerImpl;
import com.glia.widgets.survey.SurveyContract;
import com.glia.widgets.survey.SurveyController;
import com.glia.widgets.view.MessagesNotSeenHandler;
import com.glia.widgets.view.MinimizeHandler;
import com.glia.widgets.view.dialog.UiComponentsDispatcher;
import com.glia.widgets.view.head.ChatHeadContract;
import com.glia.widgets.view.head.ChatHeadLayoutContract;
import com.glia.widgets.view.head.ChatHeadPosition;
import com.glia.widgets.view.head.controller.ActivityWatcherForChatHeadContract;
import com.glia.widgets.view.head.controller.ActivityWatcherForChatHeadController;
import com.glia.widgets.view.head.controller.ApplicationChatHeadLayoutController;
import com.glia.widgets.view.head.controller.ServiceChatHeadController;
import com.glia.widgets.view.snackbar.liveobservation.ActivityWatcherForLiveObservationContract;
import com.glia.widgets.view.snackbar.liveobservation.ActivityWatcherForLiveObservationController;

import org.jetbrains.annotations.NotNull;

/**
 * @hide
 */
public class ControllerFactory {

    private static final String TAG = "ControllerFactory";
    private static ChatHeadContract.Controller serviceChatHeadController;
    private static ChatHeadLayoutContract.Controller applicationChatHeadController;
    private final RepositoryFactory repositoryFactory;
    private final MinimizeHandler minimizeHandler = new MinimizeHandler();
    private final DialogContract.Controller dialogController;
    private final MessagesNotSeenHandler messagesNotSeenHandler;
    private final UseCaseFactory useCaseFactory;
    private final ImagePreviewContract.Controller filePreviewController;
    private final ManagerFactory managerFactory;
    private final GliaCore core;
    private final ApplicationLifecycleManager applicationLifecycleManager;
    private final INotificationManager notificationManager;
    private final ConfigurationManager configurationManager;
    private final UiComponentsDispatcher uiComponentsDispatcher;
    private EngagementCompletionContract.Controller engagementCompletionController;
    private ChatContract.Controller retainedChatController;
    private CallContract.Controller retainedCallController;
    private SurveyController surveyController;
    private CallVisualizerContract.Controller callVisualizerController;
    private ActivityWatcherForChatHeadController activityWatcherForChatHeadController;
    private ActivityWatcherForLiveObservationController activityWatcherForLiveObservationController;
    private EntryWidgetHideController entryWidgetHideController;
    private PushClickHandlerController pushClickHandlerController;
    private final DeviceMonitor deviceMonitor;

    public ControllerFactory(
        RepositoryFactory repositoryFactory,
        UseCaseFactory useCaseFactory,
        ManagerFactory managerFactory,
        GliaCore core,
        ApplicationLifecycleManager applicationLifecycleManager,
        INotificationManager notificationManager,
        ConfigurationManager configurationManager,
        UiComponentsDispatcher uiComponentsDispatcher,
        @NotNull DeviceMonitor deviceMonitor
    ) {
        this.repositoryFactory = repositoryFactory;
        messagesNotSeenHandler = new MessagesNotSeenHandler(
            useCaseFactory.createGliaOnMessageUseCase()
        );

        this.useCaseFactory = useCaseFactory;
        this.core = core;
        this.applicationLifecycleManager = applicationLifecycleManager;
        this.notificationManager = notificationManager;
        this.configurationManager = configurationManager;
        this.uiComponentsDispatcher = uiComponentsDispatcher;
        this.dialogController = new DialogController();
        this.filePreviewController = new ImagePreviewController(
            useCaseFactory.createGetImageFileFromDownloadsUseCase(),
            useCaseFactory.createGetImageFileFromCacheUseCase(),
            useCaseFactory.createPutImageFileToDownloadsUseCase(),
            useCaseFactory.getShareableLocalAttachmentUriUseCase()
        );
        this.managerFactory = managerFactory;
        this.deviceMonitor = deviceMonitor;
    }

    public ChatContract.Controller getChatController() {
        if (retainedChatController == null) {
            Logger.d(TAG, "new for chat activity");
            retainedChatController = new ChatController(
                minimizeHandler,
                dialogController,
                messagesNotSeenHandler,
                useCaseFactory.operatorTypingUseCase(),
                useCaseFactory.createGliaSendMessagePreviewUseCase(),
                useCaseFactory.createGliaSendMessageUseCase(),
                useCaseFactory.getEndEngagementUseCase(),
                useCaseFactory.createAddFileToAttachmentAndUploadUseCase(),
                useCaseFactory.createAddFileAttachmentsObserverUseCase(),
                useCaseFactory.createGetFileAttachmentsUseCase(),
                useCaseFactory.createRemoveFileAttachmentUseCase(),
                useCaseFactory.createSupportedFileCountCheckUseCase(),
                useCaseFactory.createIsShowSendButtonUseCase(),
                useCaseFactory.createIsShowOverlayPermissionRequestDialogUseCase(),
                useCaseFactory.createDownloadFileUseCase(),
                useCaseFactory.createSupportedUploadFileTypesUseCase(),
                useCaseFactory.createIsFromCallScreenUseCase(),
                useCaseFactory.createUpdateFromCallScreenUseCase(),
                useCaseFactory.createManageSecureMessagingStatusUseCase(),
                useCaseFactory.getIsCurrentEngagementCallVisualizer(),
                useCaseFactory.createIsFileReadyForPreviewUseCase(),
                useCaseFactory.createDetermineGvaButtonTypeUseCase(),
                useCaseFactory.createIsAuthenticatedUseCase(),
                useCaseFactory.createUpdateOperatorDefaultImageUrlUseCase(),
                useCaseFactory.createConfirmationDialogUseCase(),
                useCaseFactory.createConfirmationDialogLinksUseCase(),
                managerFactory.getChatManager(),
                useCaseFactory.getEngagementStateUseCase(),
                useCaseFactory.getOperatorMediaUseCase(),
                useCaseFactory.createCallDurationUseCase(),
                useCaseFactory.getAcceptMediaUpgradeOfferUseCase(),
                useCaseFactory.getIsQueueingOrEngagementUseCase(),
                useCaseFactory.getQueueForEngagementUseCase(),
                useCaseFactory.getDecideOnQueueingUseCase(),
                useCaseFactory.getTakePictureUseCase(),
                useCaseFactory.getUriToFileAttachmentUseCase(),
                useCaseFactory.getShareableLocalAttachmentUriUseCase(),
                useCaseFactory.getWithCameraPermissionUseCase(),
                useCaseFactory.getWithReadWritePermissionsUseCase(),
                useCaseFactory.getRequestNotificationPermissionIfPushNotificationsSetUpUseCase(),
                useCaseFactory.getReleaseResourcesUseCase(getDialogController()),
                useCaseFactory.createGetUrlFromLinkUseCase(),
                useCaseFactory.createIsMessagingAvailableUseCase(),
                useCaseFactory.createIsSecureConversationFileUploadAvailableUseCase(),
                useCaseFactory.createSecureConversationTopBannerVisibilityUseCase(),
                useCaseFactory.createSetLeaveSecureConversationDialogVisibleUseCase(),
                useCaseFactory.getSetChatScreenOpenUseCase(),
                useCaseFactory.getHasOngoingSecureConversationUseCase(),
                deviceMonitor
            );
        }

        return retainedChatController;
    }

    public CallContract.Controller getCallController() {
        if (retainedCallController == null) {
            Logger.d(TAG, "new call controller");
            retainedCallController = new CallController(
                new TimeCounter(),
                new TimeCounter(),
                minimizeHandler,
                dialogController,
                messagesNotSeenHandler,
                useCaseFactory.getEndEngagementUseCase(),
                useCaseFactory.createShouldShowMediaEngagementViewUseCase(),
                useCaseFactory.createIsShowOverlayPermissionRequestDialogUseCase(),
                useCaseFactory.createUpdateFromCallScreenUseCase(),
                useCaseFactory.getIsCurrentEngagementCallVisualizer(),
                useCaseFactory.createTurnSpeakerphoneUseCase(),
                useCaseFactory.createConfirmationDialogUseCase(),
                useCaseFactory.createConfirmationDialogLinksUseCase(),
                useCaseFactory.createHandleCallPermissionsUseCase(),
                useCaseFactory.getEngagementStateUseCase(),
                useCaseFactory.getOperatorMediaUseCase(),
                useCaseFactory.createCallDurationUseCase(),
                useCaseFactory.getAcceptMediaUpgradeOfferUseCase(),
                useCaseFactory.getVisitorMediaUseCase(),
                useCaseFactory.getToggleVisitorAudioMediaStateUseCase(),
                useCaseFactory.getToggleVisitorVideoMediaStateUseCase(),
                useCaseFactory.getFlipVisitorCameraUseCase(),
                useCaseFactory.getFlipCameraButtonStateUseCase(),
                useCaseFactory.getIsQueueingOrEngagementUseCase(),
                useCaseFactory.getQueueForEngagementUseCase(),
                useCaseFactory.getDecideOnQueueingUseCase(),
                useCaseFactory.createGetUrlFromLinkUseCase(),
                deviceMonitor,
                useCaseFactory.getIsMediaQualityPoorUseCase()
            );
        }

        return retainedCallController;
    }

    public void destroyControllers() {
        destroyCallController();
        destroyChatController();
        serviceChatHeadController.onDestroy();
        applicationChatHeadController.onDestroy();
        messagesNotSeenHandler.onDestroy();
    }

    public void destroyControllersForAuthentication() {
        destroyCallController();
        // The open chat screen keeps this controller, so close it, or it would show no new messages.
        if (retainedChatController != null) {
            retainedChatController.closeView();
        }
        destroyChatController();
        messagesNotSeenHandler.onDestroy();
    }

    public void destroyCallController() {
        Logger.d(TAG, "destroyCallController");
        if (retainedCallController != null) {
            retainedCallController.onDestroy(false);
            retainedCallController = null;
        }
    }

    public void destroyChatController() {
        Logger.d(TAG, "destroyChatController");
        if (retainedChatController != null) {
            retainedChatController.onDestroy(false);
            retainedChatController = null;
        }
    }

    public DialogContract.Controller getDialogController() {
        return dialogController;
    }

    public DialogContract.Controller createDialogController() {
        return new DialogController();
    }

    public void init() {
        messagesNotSeenHandler.init();
        getActivityWatcherForChatHeadController().init();
    }

    public ImagePreviewContract.Controller getImagePreviewController() {
        return filePreviewController;
    }

    public ChatHeadContract.Controller getChatHeadController() {
        if (serviceChatHeadController == null) {
            serviceChatHeadController = new ServiceChatHeadController(
                useCaseFactory.getDisplayBubbleOutsideAppUseCase(),
                useCaseFactory.getResolveChatHeadNavigationUseCase(),
                messagesNotSeenHandler,
                new ChatHeadPosition(),
                useCaseFactory.getEngagementStateUseCase(),
                useCaseFactory.getCurrentOperatorUseCase(),
                useCaseFactory.getVisitorMediaUseCase()
            );
        }
        return serviceChatHeadController;
    }

    public ChatHeadLayoutContract.Controller getChatHeadLayoutController() {
        if (applicationChatHeadController == null) {
            applicationChatHeadController = new ApplicationChatHeadLayoutController(
                useCaseFactory.getIsDisplayBubbleInsideAppUseCase(),
                useCaseFactory.getResolveChatHeadNavigationUseCase(),
                messagesNotSeenHandler,
                useCaseFactory.getEngagementStateUseCase(),
                useCaseFactory.getCurrentOperatorUseCase(),
                useCaseFactory.getVisitorMediaUseCase()
            );
        }
        return applicationChatHeadController;
    }

    public SurveyContract.Controller getSurveyController() {
        if (surveyController == null) {
            surveyController = new SurveyController(
                useCaseFactory.getSurveyAnswerUseCase()
            );
        }
        return surveyController;
    }

    public CallVisualizerContract.Controller getCallVisualizerController() {
        if (callVisualizerController == null) {
            callVisualizerController = new CallVisualizerController(
                dialogController,
                useCaseFactory.createConfirmationDialogUseCase(),
                useCaseFactory.getEngagementRequestUseCase(),
                useCaseFactory.getEngagementStateUseCase(),
                useCaseFactory.createConfirmationDialogLinksUseCase(),
                useCaseFactory.createGetUrlFromLinkUseCase(),
                useCaseFactory.getOnIncomingEngagementRequestTimeoutUseCase()
            );
        }
        return callVisualizerController;
    }

    public MessageCenterContract.Controller getMessageCenterController() {
        return new MessageCenterController(
            useCaseFactory.createSendSecureMessageUseCase(),
            useCaseFactory.createAddFileAttachmentsObserverUseCase(),
            useCaseFactory.createAddSecureFileToAttachmentAndUploadUseCase(),
            useCaseFactory.createGetFileAttachmentsUseCase(),
            useCaseFactory.createRemoveFileAttachmentUseCase(),
            useCaseFactory.createIsAuthenticatedUseCase(),
            useCaseFactory.createSupportedUploadFileTypesUseCase(),
            useCaseFactory.createOnNextMessageUseCase(),
            useCaseFactory.createEnableSendMessageButtonUseCase(),
            useCaseFactory.createShowMessageLimitErrorUseCase(),
            useCaseFactory.createResetMessageCenterUseCase(),
            createDialogController(),
            useCaseFactory.getTakePictureUseCase(),
            useCaseFactory.getUriToFileAttachmentUseCase(),
            useCaseFactory.getRequestNotificationPermissionIfPushNotificationsSetUpUseCase(),
            useCaseFactory.createIsMessagingAvailableUseCase(),
            useCaseFactory.getIsQueueingOrEngagementUseCase(),
            useCaseFactory.createIsSecureConversationFileUploadAvailableUseCase()
        );
    }

    public VisitorCodeContract.Controller getVisitorCodeController() {
        return new VisitorCodeController(
            callVisualizerController,
            repositoryFactory.getVisitorCodeRepository(),
            useCaseFactory.getEngagementStateUseCase(),
            useCaseFactory.getIsQueueingOrEngagementUseCase()
        );
    }

    public ActivityWatcherForChatHeadContract.Controller getActivityWatcherForChatHeadController() {
        if (activityWatcherForChatHeadController == null) {
            activityWatcherForChatHeadController = new ActivityWatcherForChatHeadController(
                getChatHeadController(),
                getChatHeadLayoutController(),
                useCaseFactory.getEngagementStateUseCase(),
                useCaseFactory.createIsFromCallScreenUseCase(),
                useCaseFactory.createUpdateFromCallScreenUseCase()
            );
        }
        return activityWatcherForChatHeadController;
    }

    public PermissionsRequestContract.Controller getPermissionsController() {
        return new PermissionsRequestController(
            repositoryFactory.getPermissionsRequestRepository()
        );
    }

    public ActivityWatcherForLiveObservationContract.Controller getActivityWatcherForLiveObservationController() {
        if (activityWatcherForLiveObservationController == null) {
            activityWatcherForLiveObservationController = new ActivityWatcherForLiveObservationController(
                useCaseFactory.getEngagementStateUseCase(),
                useCaseFactory.createLiveObservationPopupUseCase()
            );
        }
        return activityWatcherForLiveObservationController;
    }

    @NonNull
    public EngagementCompletionContract.Controller getEndEngagementController() {
        if (engagementCompletionController == null) {
            engagementCompletionController = new EngagementCompletionController(
                useCaseFactory.getReleaseResourcesUseCase(dialogController),
                useCaseFactory.getEngagementStateUseCase()
            );
        }
        return engagementCompletionController;
    }

    @NonNull
    public OperatorRequestContract.Controller getOperatorRequestController() {
        return new OperatorRequestController(
            useCaseFactory.getOperatorMediaUpgradeOfferUseCase(),
            useCaseFactory.getAcceptMediaUpgradeOfferUseCase(),
            useCaseFactory.getDeclineMediaUpgradeOfferUseCase(),
            useCaseFactory.getCheckMediaUpgradePermissionsUseCase(),
            useCaseFactory.createSetOverlayPermissionRequestDialogShownUseCase(),
            useCaseFactory.getEngagementStateUseCase(),
            dialogController
        );
    }

    public EntryWidgetContract.Controller getEntryWidgetController() {
        return new EntryWidgetController(
            repositoryFactory.getQueueRepository(),
            useCaseFactory.createIsAuthenticatedUseCase(),
            repositoryFactory.getSecureConversationsRepository(),
            useCaseFactory.getHasOngoingSecureConversationUseCase(),
            useCaseFactory.getEngagementStateUseCase(),
            useCaseFactory.getEngagementTypeUseCase(),
            core,
            Dependencies.getEngagementLauncher(),
            Dependencies.getActivityLauncher()
        );
    }

    public EntryWidgetHideController getEntryWidgetHideController() {
        if (entryWidgetHideController == null) {
            entryWidgetHideController = new EntryWidgetHideController();
        }
        return entryWidgetHideController;
    }

    @NonNull
    public SecureMessagingPushController getSecureMessagingPushController() {
        return new SecureMessagingPushControllerImpl(
            applicationLifecycleManager,
            notificationManager,
            useCaseFactory.getIsNotificationPermissionGrantedUseCase(),
            new IntentHelperImpl()
        );
    }

    @NonNull
    public InteractionPushController getInteractionPushController() {
        return new InteractionPushControllerImpl(
            applicationLifecycleManager,
            notificationManager,
            useCaseFactory.getIsNotificationPermissionGrantedUseCase(),
            new IntentHelperImpl()
        );
    }

    @NonNull
    public PushClickHandlerController getPushClickHandlerController() {
        if (pushClickHandlerController == null) {
            pushClickHandlerController = new PushClickHandlerControllerImpl(
                configurationManager,
                uiComponentsDispatcher,
                core,
                useCaseFactory.getIsQueueingOrEngagementUseCase(),
                useCaseFactory.createIsAuthenticatedUseCase(),
                useCaseFactory.getEngagementStateUseCase()
            );
        }
        return pushClickHandlerController;
    }
}
