# Theming migration guide

> How to move an integration from the legacy `gliaChatStyle` chain to the `GliaTheme` style
> introduced in Widgets SDK 4.0.1.

## TL;DR

Replace the four-style legacy chain with one style:

```xml
<!-- app/src/main/res/values/glia_theme.xml -->
<style name="GliaTheme">
    <item name="gliaBrandPrimaryColor">@color/brand</item>
    <item name="gliaIconAppBarBack">@drawable/back</item>
</style>
```

That is the whole contract. No activity theme to override, no `gliaChatStyle`, no
`materialThemeOverlay`, and nothing to declare for the attributes you leave alone.

**The legacy chain still works** for the values in its `materialThemeOverlay`, so 4.0.1 breaks nothing
for apps that style the SDK that way. If you also set items anywhere else, read
[Breaking changes](#breaking-changes) before you upgrade. The chain is *deprecated*, not removed:
`gliaChatStyle`, `Application.Glia.Activity.Style`, `Application.Glia.Chat`, `ThemeOverlay.Glia.Chat`
and the four `Application.Glia.*.Activity` themes are all marked `@deprecated`. Migrating is worthwhile
because the new form is one file with no inheritance to get wrong — but it is not urgent.

## What changed and why

Every `glia*` attribute the SDK reads now lives in a real theme, `Theme.Glia.Internal`, which every
Glia activity, service and wrapped view resolves against. Layouts read `?attr/glia*` directly; there
is no longer a parallel code path that parses the same values into an object and re-applies them.

`GliaTheme` is an **empty** style the SDK declares and you redefine. Because Android resource merging
replaces a library style wholesale when the app declares one of the same name, and because every
default lives in `Theme.Glia.Internal` rather than in `GliaTheme`, a partial redefinition is safe:
your style contributes exactly the items you write and nothing else.

One screen gains customization along the way: the image preview (files an operator sends) never
participated in the legacy mechanism, but it does resolve `GliaTheme` — setting `gliaIconAppBarBack`
or the theme font now reaches it too. Its toolbar stays black, whatever the brand colour.

## Precedence

Lowest to highest:

```
Theme.Glia.Internal                     SDK defaults for every glia* attribute
  └─ legacy gliaChatStyle → materialThemeOverlay    only the items that overlay declares
       └─ GliaTheme                                 only the items you declare
            └─ Remote JSON configuration            applied in code, always last
```

So if you set an attribute in both mechanisms, `GliaTheme` wins; remote JSON
(`GliaWidgetsConfig.setUiJsonRemoteConfig`) still wins over everything.

Mixing the two is supported and is the recommended way to migrate incrementally: add `GliaTheme`,
move attributes into it a few at a time, and delete the legacy styles once it is empty.

## Migrating, step by step

The old chain looked like this:

```xml
<!-- 1. override the SDK's activity-style resource … -->
<style name="Application.Glia.Activity.Style" parent="Theme.MaterialComponents.DayNight.NoActionBar">
    <item name="gliaChatStyle">@style/MyApp.Glia.Chat</item>              <!-- 2. … to point at a style … -->
</style>

<style name="MyApp.Glia.Chat" parent="Application.Glia.Chat">
    <item name="materialThemeOverlay">@style/MyApp.Glia.Overlay</item>    <!-- 3. … that points at an overlay … -->
</style>

<style name="MyApp.Glia.Overlay" parent="ThemeOverlay.Glia.Chat">          <!-- 4. … that carries the values -->
    <item name="gliaBrandPrimaryColor">@color/brand</item>
    <item name="gliaIconAppBarBack">@drawable/back</item>
</style>
```

**Move the items from step 4 into `GliaTheme` verbatim and delete steps 1–3.** Every `glia*` name is
unchanged, so nothing needs renaming or reordering:

```xml
<style name="GliaTheme">
    <item name="gliaBrandPrimaryColor">@color/brand</item>
    <item name="gliaIconAppBarBack">@drawable/back</item>
</style>
```

One thing to check while you do it: **give `GliaTheme` no parent.** The SDK applies it over the theme
of every Glia screen. A parent theme such as `Theme.MaterialComponents` would bring its window
attributes along, and a translucent screen could turn opaque. `GliaTheme` is a single-segment name, so
Android adds no implicit parent. Do not parent it to `ThemeOverlay.Glia.Chat` either, it is a blank
placeholder.

If your step-2 style or your step-1 activity style sets items itself, move them too. See
[Breaking changes](#breaking-changes).

### Verifying the migration

- Search your `res/` folders for `gliaChatStyle`. No match should remain, in any theme or style.
- Spot-check the surfaces your overlay customized (brand colour, icons, dialog button alignment).
  Attribute names are 1:1, so anything that looked right before must look identical after.

### React Native, Flutter and other wrappers

`GliaTheme` is readable without any Activity or theme context, so a wrapper can ship theming as one
XML file dropped into `android/app/src/main/res/values/`. Nothing needs to touch the host app's
`AppTheme` or `LaunchTheme`, and no native code runs to apply it.

## Breaking changes

**4.0.1 breaks nothing for apps that use the recommended styling setup.** That means `glia*` attributes
and `whiteLabel` set in the `materialThemeOverlay` of the legacy chain, as shown in
[Migrating, step by step](#migrating-step-by-step), or remote JSON configuration. Such an app builds and
keeps its values without any change.

You need to act only if your app styles the SDK in one of these other ways:

1. **Glia screens no longer use `Application.Glia.Activity.Style` as their theme.** Before 4.0.1 the
   chat, call and translucent screens inherited your override of it, so items like `colorPrimary`,
   `materialAlertDialogTheme`, `fontFamily` or `android:statusBarColor` applied there. Now the SDK only
   reads `gliaChatStyle` from it. Overrides of `Application.Glia.Chat.Activity`,
   `Application.Glia.Call.Activity` and the other `Application.Glia.*.Activity` themes no longer apply
   either. Move the `glia*` items, `fontFamily` and `whiteLabel` into `GliaTheme`. Other theme items
   are not supported.
2. **Items set on the `gliaChatStyle` style itself no longer apply.** Only its `materialThemeOverlay`
   is read. Move `whiteLabel` and `gliaAlertDialogButtonUseVerticalAlignment` into `GliaTheme`
   unchanged. For the font, set `fontFamily` (not `android:fontFamily`) in `GliaTheme`.
3. **Some internal attributes were removed.** An app that sets one of them fails to build until the
   item is changed or deleted.
   - The un-prefixed `GliaView` attributes, for example `brandPrimaryColor` or `iconAppBarBack`: use
     the `glia`-prefixed name (`gliaBrandPrimaryColor`, `gliaIconAppBarBack`). The exceptions are
     `chatSendMessageButtonTintColor`, which becomes `gliaSendMessageButtonTintColor`, and
     `appBarTitle`, which has no replacement.
   - `chatHeadStyle` and the `ChatHeadView` attributes: delete the items. The bubble reads the
     `glia*` theme attributes.

`gliaIconCallVisualizer`, `gliaIconCallVisualizerTintColor`,
`gliaBotActionButtonSelectedBackgroundColor` and `gliaBotActionButtonSelectedTextColor` are deprecated.
They had no effect in 4.0.0 either, so you can delete them. Apps that still set them keep building.

## Visible changes

These need no action, but screens can look different after the upgrade.

- **The secure messaging welcome and confirmation screens follow `gliaChatBackgroundColor`.** They
  used to stay white.
- **The response card follows remote JSON colours as a whole.** With global JSON colours, the default
  card is now light, with neutral options and dark text. Before, only the option text changed.
- **Call bar buttons with a partial JSON theme keep their enabled colour.** A theme for only some
  button states used to give the other states the disabled colour.
- **The file upload progress bar, badge and title follow the brand and normal colours.** They used to
  stay on the SDK defaults.
- **The overlay bubble reads the top-level `bubble` remote JSON key.** It used to read
  `chatScreen.bubble`.
- **All entry widget texts follow a `fontFamily` that points at a font resource.** Descriptions, error
  texts, the unread badge and "Powered by" used to keep the default font, and so did the item titles
  in an activity that is not an `AppCompatActivity`.
- **The image preview resolves `GliaTheme`**, as described in
  [What changed and why](#what-changed-and-why).

## Surveys now follow your theme

Survey question widgets — the single-choice radio tint, the boolean and scale selected states,
titles, borders and error states — now resolve the theme (`gliaBrandPrimaryColor`,
`gliaBaseDarkColor`, `gliaBaseNormalColor`, `gliaSystemNegativeColor`). Previously they kept the
SDK's default blue regardless of any customization, so **an integration with a custom brand colour
will see its surveys pick it up** starting with 4.0.1. No action is needed; if the new rendering is
unwanted, remote JSON (`unifiedTheme.surveyTheme`) styles surveys explicitly and is unaffected by
this change.

## Reference

- Attribute names and formats: `widgetssdk/src/main/res/values/attrs.xml`
- Defaults and composition order: `widgetssdk/src/main/res/values/themes.xml` (`Theme.Glia.Internal`)
- The composition itself: `widgetssdk/src/main/java/com/glia/widgets/helper/GliaThemeOverlays.kt`
- Worked example, both mechanisms side by side: `app/src/main/res/values/themes.xml`
- Remote JSON (Unified) customization: [Glia docs — Android Customization](https://docs.glia.com/developer-portal/android-customization)
