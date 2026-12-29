package com.glia.widgets.entrywidget

import android.graphics.Typeface
import android.view.View
import com.glia.widgets.SnapshotTest
import com.glia.widgets.di.ControllerFactory
import com.glia.widgets.di.Dependencies
import com.glia.widgets.entrywidget.adapter.EntryWidgetAdapter
import com.glia.widgets.view.unifiedui.theme.base.TextTheme
import com.glia.widgets.view.unifiedui.theme.entrywidget.EntryWidgetTheme
import com.glia.widgets.view.unifiedui.theme.entrywidget.MediaTypeItemTheme
import com.glia.widgets.view.unifiedui.theme.entrywidget.MediaTypeItemsTheme
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/** Most entry widget texts have a style that names a font of its own, so code applies the theme font. */
internal class EntryWidgetCustomFontTest : SnapshotTest(
    renderingMode = fullWidthRenderMode,
    theme = "Test_Glia_CustomFont"
) {

    private val items: List<EntryWidgetContract.ItemType> = listOf(
        EntryWidgetContract.ItemType.Chat,
        EntryWidgetContract.ItemType.Messaging(5),
        EntryWidgetContract.ItemType.CallVisualizerOngoing,
        EntryWidgetContract.ItemType.ErrorState,
        EntryWidgetContract.ItemType.PoweredBy
    )

    override fun setUp() {
        super.setUp()

        val controllerFactoryMock = mock<ControllerFactory>()
        whenever(controllerFactoryMock.entryWidgetController).thenReturn(mock())
        Dependencies.controllerFactory = controllerFactoryMock
    }

    @Test
    fun themeFont() {
        snapshot(setupView())
    }

    @Test
    fun boldDescriptionsFromJson() {
        val bold = TextTheme(textStyle = Typeface.BOLD)
        snapshot(
            setupView(
                EntryWidgetTheme(
                    mediaTypeItems = MediaTypeItemsTheme(mediaTypeItem = MediaTypeItemTheme(message = bold)),
                    errorMessage = bold
                )
            )
        )
    }

    private fun setupView(entryWidgetTheme: EntryWidgetTheme? = null): View = EntryWidgetView(context).apply {
        setAdapter(EntryWidgetAdapter(EntryWidgetContract.ViewType.EMBEDDED_VIEW, entryWidgetTheme))
        setEntryWidgetTheme(entryWidgetTheme)
        showItems(items)
    }
}
