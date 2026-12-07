package com.glia.widgets.internal.dialog

import com.glia.widgets.engagement.domain.MediaUpgradeOfferData
import com.glia.widgets.helper.Logger
import com.glia.widgets.internal.dialog.model.DialogState
import com.glia.widgets.internal.dialog.model.LeaveDialogAction

private const val TAG = "DialogController"

internal interface DialogContract {
    interface Controller {
        val isShowingUnexpectedErrorDialog: Boolean

        fun dismissCurrentDialog()
        fun dismissDialogs()
        fun showExitQueueDialog()
        fun showEndEngagementDialog()
        fun showVisitorCodeDialog()
        fun dismissVisitorCodeDialog()
        fun showUnexpectedErrorDialog()
        fun showOverlayPermissionsDialog()
        fun dismissOverlayPermissionsDialog()
        fun dismissMessageCenterUnavailableDialog()
        fun dismissCVEngagementConfirmationDialog()
        fun showMessageCenterUnavailableDialog()
        fun showUnauthenticatedDialog()
        fun showEngagementConfirmationDialog()
        fun showCVEngagementConfirmationDialog()
        fun showUpgradeDialog(data: MediaUpgradeOfferData)

        /**
         * Closes the media upgrade offer dialog, whether it is on screen or queued behind another dialog.
         *
         * @return true only when the offer was on screen and no other dialog took its place,
         * so the caller knows the screen that held it is now empty.
         */
        fun dismissMediaUpgradeDialog(): Boolean
        fun showLeaveCurrentConversationDialog(action: LeaveDialogAction)
        fun addCallback(callback: Callback)
        fun removeCallback(callback: Callback)
        fun interface Callback {
            fun emitDialogState(dialogState: DialogState)
        }
    }
}

internal class DialogController : DialogContract.Controller {
    private val viewCallbacks: MutableSet<DialogContract.Controller.Callback> = HashSet()
    private val dialogManager: DialogManager by lazy { DialogManager(::emitDialogState) }
    override val isShowingUnexpectedErrorDialog: Boolean
        get() = dialogManager.currentDialogState is DialogState.UnexpectedError

    private val isOverlayDialogShown: Boolean
        get() = DialogState.OverlayPermission == dialogManager.currentDialogState

    override fun dismissCurrentDialog() {
        Logger.d(TAG, "Dismiss current dialog")
        dialogManager.dismissCurrent()
    }

    override fun dismissDialogs() {
        Logger.d(TAG, "Dismiss dialogs")
        dialogManager.dismissAll()
    }

    private fun emitDialogState(dialogState: DialogState) {
        Logger.d(TAG, "Emit dialog state:\n$dialogState")
        viewCallbacks.forEach { it.emitDialogState(dialogState) }
    }

    override fun showExitQueueDialog() {
        Logger.i(TAG, "Show Exit Queue Dialog")
        dialogManager.addAndEmit(DialogState.ExitQueue)
    }

    override fun showEndEngagementDialog() {
        Logger.i(TAG, "Show End Engagement Dialog")
        dialogManager.addAndEmit(DialogState.EndEngagement)
    }

    override fun showVisitorCodeDialog() {
        Logger.i(TAG, "Show Visitor Code Dialog")
        if (isOverlayDialogShown) {
            dialogManager.add(DialogState.VisitorCode)
        } else {
            dialogManager.addAndEmit(DialogState.VisitorCode)
        }
    }

    override fun dismissVisitorCodeDialog() {
        Logger.i(TAG, "Dismiss Visitor Code Dialog")
        dialogManager.remove(DialogState.VisitorCode)
    }

    override fun showUnexpectedErrorDialog() {
        // Prioritise this error as it is engagement fatal error indicator
        // (e.g., GliaException:{"details":"Queue is closed","error":"Unprocessable entity"}) for example
        Logger.i(TAG, "Show Unexpected error Dialog")
        dialogManager.addAndEmit(DialogState.UnexpectedError)
    }

    override fun showOverlayPermissionsDialog() {
        Logger.i(TAG, "Show Overlay permissions Dialog")
        dialogManager.addAndEmit(DialogState.OverlayPermission)
    }

    override fun dismissOverlayPermissionsDialog() {
        Logger.d(TAG, "Dismiss Overlay Permissions Dialog")
        dialogManager.remove(DialogState.OverlayPermission)
    }

    override fun dismissMessageCenterUnavailableDialog() {
        Logger.d(TAG, "Dismiss Message Center Unavailable Dialog")
        dialogManager.remove(DialogState.MessageCenterUnavailable)
    }

    override fun dismissCVEngagementConfirmationDialog() {
        Logger.d(TAG, "Dismiss CV Live Observation Opt In Dialog")
        dialogManager.remove(DialogState.CVConfirmation)
    }

    override fun showMessageCenterUnavailableDialog() {
        Logger.i(TAG, "Show Message Center Unavailable Dialog")
        dialogManager.addAndEmit(DialogState.MessageCenterUnavailable)
    }

    override fun showUnauthenticatedDialog() {
        Logger.i(TAG, "Show Unauthenticated Dialog")
        dialogManager.addAndEmit(DialogState.Unauthenticated)
    }

    override fun showEngagementConfirmationDialog() {
        Logger.d(TAG, "Show Live Observation Opt In Dialog")
        if (isOverlayDialogShown) {
            dialogManager.add(DialogState.Confirmation)
        } else {
            dialogManager.addAndEmit(DialogState.Confirmation)
        }
    }

    override fun showCVEngagementConfirmationDialog() {
        Logger.d(TAG, "Show CV Live Observation Opt In Dialog")
        dialogManager.addAndEmit(DialogState.CVConfirmation)
    }

    override fun showUpgradeDialog(data: MediaUpgradeOfferData) {
        Logger.d(TAG, "Show Media Upgrade Dialog")
        dialogManager.addAndEmit(DialogState.MediaUpgrade(data))
    }

    override fun dismissMediaUpgradeDialog(): Boolean {
        Logger.d(TAG, "Dismiss Media Upgrade Dialog")
        val wasOnScreen = dialogManager.currentDialogState is DialogState.MediaUpgrade
        dialogManager.remove(DialogState.MediaUpgrade::class)
        return wasOnScreen && dialogManager.currentDialogState == DialogState.None
    }

    override fun showLeaveCurrentConversationDialog(action: LeaveDialogAction) {
        if (isShowingUnexpectedErrorDialog) return

        Logger.d(TAG, "Show Leave Current Conversation Dialog")
        dialogManager.addAndEmit(DialogState.LeaveCurrentConversation(action))
    }

    override fun addCallback(callback: DialogContract.Controller.Callback) {
        Logger.d(TAG, "addCallback")
        viewCallbacks.add(callback)
        dialogManager.showNext()
    }

    override fun removeCallback(callback: DialogContract.Controller.Callback) {
        Logger.d(TAG, "removeCallback")
        viewCallbacks.remove(callback)
    }

}
