package com.glia.widgets.view

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.View.OnClickListener
import androidx.annotation.ColorInt
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.glia.androidsdk.chat.SingleChoiceOption
import com.glia.widgets.R
import com.glia.widgets.chat.model.OperatorMessageItem
import com.glia.widgets.databinding.SingleChoiceCardViewBinding
import com.glia.widgets.di.Dependencies
import com.glia.widgets.helper.applyGliaThemeFont
import com.glia.widgets.helper.getAttr
import com.glia.widgets.helper.getColorCompat
import com.glia.widgets.helper.getColorStateListCompat
import com.glia.widgets.helper.gliaAttrResourceId
import com.glia.widgets.helper.layoutInflater
import com.glia.widgets.helper.load
import com.glia.widgets.view.unifiedui.applyButtonTheme
import com.glia.widgets.view.unifiedui.applyTextTheme
import com.glia.widgets.view.unifiedui.theme.chat.ResponseCardTheme
import com.google.android.material.button.MaterialButton
import kotlin.properties.Delegates

internal class SingleChoiceCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = ResourcesCompat.ID_NULL
) : LinearLayoutCompat(context, attrs, defStyleAttr) {
    private var onOptionClickedListener: OnOptionClickedListener? = null
    private var binding: SingleChoiceCardViewBinding by Delegates.notNull()
    private val bgDrawable: GradientDrawable by lazy { GradientDrawable() }
    private val responseCardTheme: ResponseCardTheme? by lazy {
        Dependencies.gliaThemeManager.theme?.chatTheme?.responseCard
    }

    init {
        binding = SingleChoiceCardViewBinding.inflate(layoutInflater, this)

        bgDrawable.color =
            getColorStateListCompat(getAttr(R.attr.gliaBaseLightColor, R.color.glia_light_color))

        setStroke(getColorCompat(getAttr(R.attr.gliaBrandPrimaryColor, R.color.glia_primary_color)))

        bgDrawable.cornerRadius = resources.getDimension(R.dimen.glia_medium)
        orientation = VERTICAL
        setHorizontalGravity(Gravity.CENTER_HORIZONTAL)
        val verticalMargin = resources.getDimensionPixelSize(R.dimen.glia_pre_large)
        background = bgDrawable
        updatePadding(top = verticalMargin, bottom = verticalMargin)
    }

    private fun setStroke(
        @ColorInt color: Int,
        strokeSize: Int = resources.getDimensionPixelSize(R.dimen.glia_px)
    ) {
        bgDrawable.setStroke(strokeSize, color)
    }

    internal fun setData(item: OperatorMessageItem.ResponseCard) {
        setupCardView()
        setupImage(item.choiceCardImageUrl)
        setupText(item.content.orEmpty())
        setupButtons(item)
    }

    internal fun setOnOptionClickedListener(onOptionClickedListener: OnOptionClickedListener?) {
        this.onOptionClickedListener = onOptionClickedListener
    }

    internal fun interface OnOptionClickedListener {
        fun onClicked(item: OperatorMessageItem.ResponseCard, selectedOption: SingleChoiceOption)
    }

    /** `init` has already painted the card from the theme; only the unified theme can still change it. */
    private fun setupCardView() {
        responseCardTheme?.background?.fill?.also {
            if (it.isGradient) {
                bgDrawable.colors = it.valuesArray
            } else {
                bgDrawable.setColor(it.primaryColor)
            }
        }

        responseCardTheme?.background?.stroke?.also(::setStroke)
    }

    private fun setupImage(imageUrl: String?) {
        binding.image.apply {
            this.isVisible = imageUrl != null
            imageUrl?.let { load(it) }
        }
    }

    private fun setupText(content: String) {
        binding.contentView.text = content
        binding.contentView.applyTextTheme(responseCardTheme?.text, true)
    }

    /**
     * The response-card option button is the only consumer of `gliaBotActionButton*`. It shares
     * `buttonBarNeutralButtonStyle` with the dialog neutral button, so those two attributes cannot be
     * folded into that style and are resolved here instead. Their defaults are the very values the
     * shared style sets, so an uncustomized card is unaffected.
     */
    private fun composeButton(
        text: String,
        onClickListener: OnClickListener?
    ): MaterialButton {
        val styleResId = getAttr(R.attr.buttonBarNeutralButtonStyle, R.style.Application_Glia_Chat_Button_Neutral)
        return MaterialButton(ContextThemeWrapper(this.context, styleResId), null, 0).also {
            it.id = View.generateViewId()
            it.text = text
            onClickListener?.also(it::setOnClickListener)

            context.applyGliaThemeFont(it)

            it.backgroundTintList = getColorStateListCompat(
                context.gliaAttrResourceId(R.attr.gliaBotActionButtonBackgroundColor, R.color.glia_neutral_color)
            )
            it.setTextColor(
                getColorStateListCompat(
                    context.gliaAttrResourceId(R.attr.gliaBotActionButtonTextColor, R.color.glia_dark_color)
                )
            )

            responseCardTheme?.option?.normal.also(it::applyButtonTheme)
        }
    }

    private fun setupButtons(item: OperatorMessageItem.ResponseCard) {
        val horizontalMargin = resources.getDimensionPixelOffset(R.dimen.glia_large)
        val topMargin = resources.getDimensionPixelOffset(R.dimen.glia_medium)
        for (option in item.singleChoiceOptions) {
            val onClickListener = onOptionClickedListener?.run {
                OnClickListener { onClicked(item, option) }
            }

            val button = composeButton(
                text = option.text,
                onClickListener = onClickListener
            )

            val params = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            params.setMargins(horizontalMargin, topMargin, horizontalMargin, 0)
            addView(button, params)
        }
    }
}
