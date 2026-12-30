package com.glia.widgets.entrywidget

import android.graphics.Typeface
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.annotation.StyleRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.children
import com.glia.widgets.R
import com.glia.widgets.di.ControllerFactory
import com.glia.widgets.di.Dependencies
import com.glia.widgets.entrywidget.EntryWidgetContract.ItemType
import com.glia.widgets.helper.ResourceProvider
import com.glia.widgets.locale.LocaleProvider
import com.glia.widgets.view.unifiedui.theme.UnifiedTheme
import com.glia.widgets.view.unifiedui.theme.UnifiedThemeManager
import com.glia.widgets.view.unifiedui.theme.base.BadgeTheme
import com.glia.widgets.view.unifiedui.theme.base.ButtonTheme
import com.glia.widgets.view.unifiedui.theme.base.TextTheme
import com.glia.widgets.view.unifiedui.theme.entrywidget.EntryWidgetTheme
import com.glia.widgets.view.unifiedui.theme.entrywidget.MediaTypeItemTheme
import com.glia.widgets.view.unifiedui.theme.entrywidget.MediaTypeItemsTheme
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * The entry widget is inflated by the integrator's activity. Only an AppCompat one turns a `<TextView>`
 * into a view that understands the un-prefixed `fontFamily`, so each case runs in both kinds.
 *
 * The font is set on the host theme, because tests cannot redefine `GliaTheme` without re-theming the
 * demo app. The SDK reads it from the same composed theme either way.
 */
@RunWith(RobolectricTestRunner::class)
internal class EntryWidgetThemeFontTest {

    private val items: List<ItemType> = listOf(
        ItemType.Chat,
        ItemType.Messaging(1),
        ItemType.CallVisualizerOngoing,
        ItemType.ErrorState,
        ItemType.PoweredBy
    )

    private val titles: Set<String> = setOf("Chat/title", "Messaging/title", "CallVisualizerOngoing/title")
    private val texts: Set<String> = titles + setOf(
        "Chat/description",
        "Messaging/description",
        "Messaging/unread_messages_badge",
        "CallVisualizerOngoing/description",
        "ErrorState/title",
        "ErrorState/description",
        "ErrorState/button",
        "PoweredBy/title"
    )

    @Before
    fun setUp() {
        Dependencies.localeProvider = LocaleProvider(ResourceProvider(RuntimeEnvironment.getApplication()))
        Dependencies.controllerFactory = mock<ControllerFactory>().also {
            whenever(it.entryWidgetController).thenReturn(mock())
        }

        val font = Typeface.create(FONT_RESOURCE_FAMILY, Typeface.NORMAL)
        mockkStatic(ResourcesCompat::class)
        every { ResourcesCompat.getFont(any(), R.font.glia_test_font) } returns font
        // The overload AppCompat widgets use
        every { ResourcesCompat.getFont(any(), R.font.glia_test_font, any(), any(), any()) } returns font
    }

    @After
    fun tearDown() {
        unmockkStatic(ResourcesCompat::class)
    }

    @Test
    fun `all texts follow a font resource in a non-AppCompat activity`() {
        val typefaces = typefaces<ComponentActivity>(R.style.Test_Glia_Customization_FontResource)

        assertEquals(texts.associateWith { FONT_RESOURCE_FAMILY }, typefaces.families())
    }

    @Test
    fun `all texts follow a font resource in an AppCompat activity`() {
        val typefaces = typefaces<AppCompatActivity>(R.style.Test_Glia_Customization_FontResource)

        assertEquals(texts.associateWith { FONT_RESOURCE_FAMILY }, typefaces.families())
    }

    @Test
    fun `item titles follow a font family name in a non-AppCompat activity`() {
        val typefaces = typefaces<ComponentActivity>(R.style.Test_Glia_Customization_UnprefixedFontFamilyName)

        assertEquals(titles.associateWith { FAMILY_NAME }, typefaces.families().filterKeys(titles::contains))
    }

    @Test
    fun `a font family name gives the same fonts in both activity types`() {
        assertEquals(
            typefaces<AppCompatActivity>(R.style.Test_Glia_Customization_UnprefixedFontFamilyName).families(),
            typefaces<ComponentActivity>(R.style.Test_Glia_Customization_UnprefixedFontFamilyName).families()
        )
    }

    @Test
    fun `JSON text style wins over the theme font in a non-AppCompat activity`() {
        val typefaces = typefaces<ComponentActivity>(R.style.Test_Glia_Customization_FontResource, boldTheme())

        // JSON has no theme for the "Powered by" text
        assertEquals(texts - "PoweredBy/title", typefaces.filterValues { it?.style == Typeface.BOLD }.keys)
        assertEquals(texts.associateWith { FONT_RESOURCE_FAMILY }, typefaces.families())
    }

    @Test
    fun `JSON text style wins over the theme font in an AppCompat activity`() {
        val typefaces = typefaces<AppCompatActivity>(R.style.Test_Glia_Customization_FontResource, boldTheme())

        assertEquals(texts - "PoweredBy/title", typefaces.filterValues { it?.style == Typeface.BOLD }.keys)
        assertEquals(texts.associateWith { FONT_RESOURCE_FAMILY }, typefaces.families())
    }

    private fun boldTheme(): UnifiedTheme {
        val bold = TextTheme(textStyle = Typeface.BOLD)
        return UnifiedTheme(
            entryWidgetTheme = EntryWidgetTheme(
                mediaTypeItems = MediaTypeItemsTheme(
                    mediaTypeItem = MediaTypeItemTheme(
                        title = bold,
                        message = bold,
                        badge = BadgeTheme(textStyle = Typeface.BOLD)
                    )
                ),
                errorTitle = bold,
                errorMessage = bold,
                errorButton = ButtonTheme(text = bold)
            )
        )
    }

    /** Typefaces of every text in the widget, keyed by `<item>/<view id>`. */
    private inline fun <reified T : ComponentActivity> typefaces(
        @StyleRes fontStyle: Int,
        theme: UnifiedTheme? = null
    ): Map<String, Typeface?> {
        val activity = Robolectric.buildActivity(T::class.java)
            .also {
                it.get().setTheme(R.style.Test_Glia_Theme_HostApp)
                it.get().theme.applyStyle(fontStyle, true)
            }
            .setup()
            .get()
        val themeManager = mock<UnifiedThemeManager>().also { whenever(it.theme).thenReturn(theme) }
        val view = EntryWidgetImpl(mock(), themeManager, mock(), mock()).getView(activity) as EntryWidgetView

        activity.setContentView(view)
        view.showItems(items)
        view.measure(
            MeasureSpec.makeMeasureSpec(1080, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(4000, MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)

        return view.children.toList().zip(items).flatMap { (itemView, item) ->
            (itemView as ViewGroup).children.filterIsInstance<TextView>().map {
                "${item.javaClass.simpleName}/${it.resources.getResourceEntryName(it.id)}" to it.typeface
            }
        }.toMap()
    }

    private fun Map<String, Typeface?>.families(): Map<String, String?> =
        mapValues { (_, typeface) -> typeface?.let { shadowOf(it).fontDescription.familyName } }

    private companion object {
        const val FONT_RESOURCE_FAMILY: String = "glia-test-font"
        const val FAMILY_NAME: String = "cursive"
    }
}
