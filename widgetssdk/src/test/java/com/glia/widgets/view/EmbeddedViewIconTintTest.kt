package com.glia.widgets.view

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.View.MeasureSpec
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.annotation.ColorRes
import androidx.annotation.IdRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.children
import com.glia.widgets.R
import com.glia.widgets.di.ControllerFactory
import com.glia.widgets.di.Dependencies
import com.glia.widgets.entrywidget.EntryWidgetContract.ItemType
import com.glia.widgets.entrywidget.EntryWidgetImpl
import com.glia.widgets.entrywidget.EntryWidgetView
import com.glia.widgets.helper.ResourceProvider
import com.glia.widgets.locale.LocaleProvider
import com.glia.widgets.view.unifiedui.theme.UnifiedTheme
import com.glia.widgets.view.unifiedui.theme.UnifiedThemeManager
import com.glia.widgets.view.unifiedui.theme.base.ColorTheme
import com.glia.widgets.view.unifiedui.theme.entrywidget.EntryWidgetTheme
import com.glia.widgets.view.unifiedui.theme.entrywidget.MediaTypeItemTheme
import com.glia.widgets.view.unifiedui.theme.entrywidget.MediaTypeItemsTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The views integrators embed are inflated by the integrator's activity. Only an AppCompat one turns
 * an `<ImageView>` into the `AppCompatImageView` that understands `app:tint`, so these tests host the
 * views in a plain [ComponentActivity], like a Compose app does.
 *
 * The host theme customizes `gliaBrandPrimaryColor`: the SDK icons are drawn in the default brand
 * colour, so a lost tint is invisible without a customization.
 */
@RunWith(RobolectricTestRunner::class)
internal class EmbeddedViewIconTintTest {

    private val mediaTypeItems: List<ItemType> = listOf(
        ItemType.VideoCall,
        ItemType.AudioCall,
        ItemType.Chat,
        ItemType.Messaging(1),
        ItemType.CallVisualizerOngoing
    )

    @Before
    fun setUp() {
        Dependencies.localeProvider = LocaleProvider(ResourceProvider(RuntimeEnvironment.getApplication()))
        Dependencies.controllerFactory = mock<ControllerFactory>().also {
            whenever(it.entryWidgetController).thenReturn(mock())
            whenever(it.visitorCodeController).thenReturn(mock())
        }
    }

    @Test
    fun `entry widget icons follow the brand colour in a non-AppCompat activity`() {
        val activity = activity<ComponentActivity>()

        assertEquals(
            mediaTypeItems.map { activity.color(R.color.glia_test_context_brand) },
            entryWidgetIconTints(activity)
        )
    }

    @Test
    fun `entry widget icons follow the brand colour in an AppCompat activity`() {
        val activity = activity<AppCompatActivity>()

        assertEquals(
            mediaTypeItems.map { activity.color(R.color.glia_test_context_brand) },
            entryWidgetIconTints(activity)
        )
    }

    @Test
    fun `JSON icon colour wins over the brand colour in a non-AppCompat activity`() {
        val jsonTheme = UnifiedTheme(
            entryWidgetTheme = EntryWidgetTheme(
                mediaTypeItems = MediaTypeItemsTheme(
                    mediaTypeItem = MediaTypeItemTheme(iconColor = ColorTheme(Color.GREEN))
                )
            )
        )

        assertEquals(
            mediaTypeItems.map { Color.GREEN },
            entryWidgetIconTints(activity<ComponentActivity>(), jsonTheme)
        )
    }

    @Test
    fun `visitor code icons are tinted in a non-AppCompat activity`() {
        val activity = activity<ComponentActivity>()

        val view = VisitorCodeView(activity)

        assertEquals(activity.color(R.color.glia_shade_color), view.iconTint(R.id.logo_view))
        assertEquals(activity.color(R.color.glia_normal_color), view.iconTint(R.id.close_button))
    }

    private inline fun <reified T : ComponentActivity> activity(): T = Robolectric.buildActivity(T::class.java)
        .also { it.get().setTheme(R.style.Test_Glia_Theme_WithContextLegacyChatStyle) }
        .setup()
        .get()

    private fun entryWidgetIconTints(activity: ComponentActivity, theme: UnifiedTheme? = null): List<Int?> {
        val themeManager = mock<UnifiedThemeManager>().also { whenever(it.theme).thenReturn(theme) }
        val view = EntryWidgetImpl(mock(), themeManager, mock(), mock()).getView(activity) as EntryWidgetView

        activity.setContentView(view)
        view.showItems(mediaTypeItems)
        view.measure(
            MeasureSpec.makeMeasureSpec(1080, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(4000, MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)

        return view.children.map { it.iconTint(R.id.icon) }.toList()
    }

    private fun View.iconTint(@IdRes id: Int): Int? = findViewById<ImageView>(id).imageTintList?.defaultColor

    private fun Context.color(@ColorRes colorRes: Int): Int = ContextCompat.getColor(this, colorRes)
}
