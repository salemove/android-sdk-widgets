@file:JvmName("GliaThemeOverlays")

package com.glia.widgets.helper

import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface
import android.util.TypedValue
import androidx.annotation.AnyRes
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import androidx.annotation.VisibleForTesting
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.content.res.use
import com.glia.widgets.R
import com.google.android.material.color.MaterialColors

private const val TAG = "GliaThemeOverlays"

/**
 * Resources are static for the lifetime of the process, so each theming diagnostic is worth reporting
 * once instead of on every Glia surface that is created.
 */
private var legacyMechanismChecked = false
private var gliaThemeChecked = false

/**
 * Items the removed `UiTheme` read from the `gliaChatStyle` style itself, not from its
 * `materialThemeOverlay`. Nothing reads them there any more.
 */
private val LEGACY_DIRECT_ITEMS: IntArray =
    intArrayOf(R.attr.whiteLabel, R.attr.gliaAlertDialogButtonUseVerticalAlignment, android.R.attr.fontFamily)

@VisibleForTesting
internal fun resetGliaThemeDiagnostics() {
    legacyMechanismChecked = false
    gliaThemeChecked = false
}

/**
 * Composes the Glia theme on top of the receiver's live `Resources.Theme`, in place.
 *
 * Precedence, lowest to highest:
 * 1. `Theme.Glia.Internal` - SDK defaults for every `glia*` attribute (already the receiver's theme).
 * 2. The legacy `gliaChatStyle` -> `materialThemeOverlay` overlay, if the integrator declares one.
 * 3. `GliaTheme` - the current customization hook, empty unless the integrator redefines it.
 *
 * The JSON Unified theme is applied later, in code, and keeps winning over all of the above.
 *
 * Both overlays are applied with `force = true`, so each one only replaces the items it actually
 * declares - `ThemeOverlay.Glia.Chat` (the parent of every legacy overlay) ships empty for exactly
 * that reason.
 *
 * @param includeLegacyOverlay `false` for surfaces that never went through the legacy
 * `MaterialThemeOverlay` chain - applying it there would be a new visual change for integrators
 * still on the legacy mechanism. See `ImagePreviewActivity`.
 * @param legacyActivityStyle only overridden by tests, see [resolveLegacyThemeOverlay].
 * @param customizationStyle only overridden by tests, which cannot redefine `GliaTheme` itself
 * without also re-theming the demo app.
 */
internal fun Context.applyGliaThemeOverlays(
    includeLegacyOverlay: Boolean = true,
    @StyleRes legacyActivityStyle: Int = R.style.Application_Glia_Activity_Style,
    @StyleRes customizationStyle: Int = R.style.GliaTheme
) {
    if (includeLegacyOverlay) {
        resolveLegacyThemeOverlay(legacyActivityStyle)?.let { theme.applyStyle(it, true) }
    }
    warnIfGliaThemeHasParentTheme(customizationStyle)
    theme.applyStyle(customizationStyle, true)
}

/**
 * Returns a context whose theme is `Theme.Glia.Internal` plus the Glia overlays.
 *
 * Only needed where the SDK inflates into a context it does not own - an integrator's activity, a
 * `Service`, or the raw application context. Such a theme cannot be mutated in place: it is shared
 * with the host app and carries none of the `glia*` defaults.
 *
 * Views hosted by Glia activities need no wrapper - those activities compose their own theme.
 *
 * Must NOT be called from `attachBaseContext`. This resolves the theme eagerly, and at that point a
 * `Service`/`Activity` has not yet assigned its `mBase`, so reading the base theme walks
 * `ContextImpl.getTheme()` -> `getOuterContext()` -> `getApplicationInfo()` and throws
 * `NullPointerException`. Wrap with `ContextThemeWrapper(base, R.style.Theme_Glia_Internal)` there and
 * call [applyGliaThemeOverlays] once the component is attached - see `ChatHeadService`.
 */
internal fun Context.wrapWithGliaTheme(): Context =
    ContextThemeWrapper(this, R.style.Theme_Glia_Internal).apply { applyGliaThemeOverlays() }

/**
 * Resolves a theme attribute to the resource it points at, or `null` when the theme does not declare
 * it or declares an inline value instead of a resource reference.
 *
 * This is the attribute-resolution primitive of the new mechanism: every `glia*` value the SDK reads
 * lives in the composed theme, so a view asks its own context for one instead of being handed a
 * projection of the theme.
 */
@AnyRes
internal fun Context.gliaAttrResourceId(@AttrRes attr: Int): Int? {
    val typedValue = TypedValue()
    if (!theme.resolveAttribute(attr, typedValue, true)) return null
    return typedValue.resourceId.takeIf { it != ResourcesCompat.ID_NULL }
}

/**
 * [gliaAttrResourceId] with a default, for use where the caller cannot act on `null`.
 *
 * Every `glia*` attribute is declared `format="reference"`, so within a Glia surface the fallback is
 * unreachable - it covers inflation into a context whose theme is not a Glia one at all.
 */
@AnyRes
internal fun Context.gliaAttrResourceId(@AttrRes attr: Int, @AnyRes fallback: Int): Int =
    gliaAttrResourceId(attr) ?: fallback

/** Typed [gliaAttrResourceId] for the icon attributes, e.g. `gliaIconAppBarBack`. */
@DrawableRes
internal fun Context.gliaAttrDrawableRes(@AttrRes attr: Int, @DrawableRes fallback: Int): Int =
    gliaAttrResourceId(attr, fallback)

/**
 * Resolves a colour attribute to a colour value.
 *
 * Prefer this over [gliaAttrResourceId] plus a manual lookup wherever a colour is what the caller
 * actually wants: it also handles the Material attributes (`colorPrimary` and friends), which - unlike
 * the `glia*` ones - accept an inline literal as well as a reference.
 */
@ColorInt
internal fun Context.gliaAttrColor(@AttrRes attr: Int, @ColorRes fallback: Int): Int =
    MaterialColors.getColor(this, attr, ContextCompat.getColor(this, fallback))

/**
 * Resolves the typeface the theme asks for, or `null` when it asks for none.
 *
 * `fontFamily` accepts a family name (`sans-serif`) as well as a font resource, and only the latter
 * can become a `Typeface` - so a theme that names a family resolves to `null` here and the view keeps
 * whatever its `textAppearance` gave it. That is the same contract the removed `UiTheme.fontRes` had.
 */
internal fun Context.gliaAttrFont(@AttrRes attr: Int = androidx.appcompat.R.attr.fontFamily): Typeface? =
    gliaAttrResourceId(attr)?.let { ResourcesCompat.getFont(this, it) }

/** Resolves a boolean attribute, e.g. `whiteLabel`. */
internal fun Context.gliaAttrBoolean(@AttrRes attr: Int, default: Boolean = false): Boolean {
    val typedValue = TypedValue()
    if (!theme.resolveAttribute(attr, typedValue, true)) return default
    return typedValue.data != 0
}

/**
 * Resolves the `materialThemeOverlay` of the legacy `gliaChatStyle` style, or `null` when the
 * integrator does not use the legacy mechanism.
 *
 * The mechanism is deprecated but fully supported: whatever it resolves is applied one layer below
 * `GliaTheme`, so an integrator can migrate one attribute at a time. Detecting it emits a single
 * warning naming the replacement - see [reportLegacyMechanismUsage].
 *
 * @param legacyActivityStyle the resource integrators override to carry `gliaChatStyle`. Only
 * overridden by tests, which must not redefine the library resource itself.
 */
@StyleRes
internal fun Context.resolveLegacyThemeOverlay(
    @StyleRes legacyActivityStyle: Int = R.style.Application_Glia_Activity_Style
): Int? {
    val legacyChatStyle = resolveLegacyChatStyle(legacyActivityStyle) ?: return null

    reportLegacyMechanismUsage(legacyChatStyle)

    return theme.resolveMaterialThemeOverlay(legacyChatStyle)
}

/**
 * Looks for `gliaChatStyle` in two places, in order:
 * 1. The live theme - covers `gliaChatStyle` declared anywhere in the current theme hierarchy,
 *    including the host application theme.
 * 2. A scratch theme built from `Application.Glia.Activity.Style` - covers the documented legacy
 *    pattern where the integrator overrides that resource to carry `gliaChatStyle`.
 */
@StyleRes
private fun Context.resolveLegacyChatStyle(@StyleRes legacyActivityStyle: Int): Int? =
    theme.resolveGliaChatStyle() ?: scratchTheme(legacyActivityStyle).resolveGliaChatStyle()

private fun Context.scratchTheme(@StyleRes styleRes: Int): Resources.Theme =
    resources.newTheme().apply { applyStyle(styleRes, true) }

@StyleRes
private fun Resources.Theme.resolveGliaChatStyle(): Int? {
    val typedValue = TypedValue()
    if (!resolveAttribute(R.attr.gliaChatStyle, typedValue, true)) return null
    return typedValue.resourceId.takeIf { it != ResourcesCompat.ID_NULL }
}

/**
 * Warns once per process that the integrator is on the deprecated mechanism, and names its
 * replacement. A warning rather than info because it is the only signal an integrator gets who
 * neither reads the release notes nor opens the deprecated styles in the IDE - and it stays quiet
 * for everyone else, since it fires only when a `gliaChatStyle` is actually declared.
 *
 * Contains no integrator values, only the mechanism names.
 */
private fun Context.reportLegacyMechanismUsage(@StyleRes legacyChatStyle: Int) {
    if (legacyMechanismChecked) return
    legacyMechanismChecked = true
    Logger.w(
        TAG,
        "Deprecated gliaChatStyle theming detected. It still applies, below any GliaTheme values. " +
            "Move the items from your materialThemeOverlay into a GliaTheme style - the attribute " +
            "names are unchanged. See docs/theming-migration.md"
    )

    if (!setsLegacyDirectItems(legacyChatStyle)) return
    Logger.w(
        TAG,
        "The gliaChatStyle style sets whiteLabel, gliaAlertDialogButtonUseVerticalAlignment or " +
            "android:fontFamily directly. Those items no longer apply. Move them into a GliaTheme " +
            "style, and use fontFamily instead of android:fontFamily. See docs/theming-migration.md"
    )
}

/**
 * Reads through an empty theme so that only the style and its parents answer. The live theme would
 * also supply the SDK defaults for these items. `Application.Glia.Chat`, the documented parent, sets none.
 */
private fun Context.setsLegacyDirectItems(@StyleRes legacyChatStyle: Int): Boolean =
    resources.newTheme().obtainStyledAttributes(legacyChatStyle, LEGACY_DIRECT_ITEMS).use { values ->
        (0 until values.length()).any(values::hasValue)
    }

/**
 * `GliaTheme` is applied with `force = true` over the Glia screen's own theme, so a parent theme such
 * as `Theme.MaterialComponents` would also replace that screen's window attributes. Only a theme sets
 * `android:windowBackground`, so finding it is enough to tell.
 */
private fun Context.warnIfGliaThemeHasParentTheme(@StyleRes customizationStyle: Int) {
    if (gliaThemeChecked) return
    gliaThemeChecked = true

    if (!scratchTheme(customizationStyle).resolveAttribute(android.R.attr.windowBackground, TypedValue(), false)) return
    Logger.w(
        TAG,
        "GliaTheme sets android:windowBackground, most likely through a parent theme. GliaTheme is " +
            "applied over every Glia screen's own theme, so declare it without a parent. " +
            "See docs/theming-migration.md"
    )
}

@StyleRes
private fun Resources.Theme.resolveMaterialThemeOverlay(@StyleRes styleRes: Int): Int? =
    obtainStyledAttributes(styleRes, intArrayOf(com.google.android.material.R.attr.materialThemeOverlay))
        .use { it.getResourceId(0, ResourcesCompat.ID_NULL) }
        .takeIf { it != ResourcesCompat.ID_NULL }
