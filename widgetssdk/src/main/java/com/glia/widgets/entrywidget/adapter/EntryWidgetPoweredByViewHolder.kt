package com.glia.widgets.entrywidget.adapter

import com.glia.widgets.R
import com.glia.widgets.databinding.EntryWidgetPoweredByItemBinding
import com.glia.widgets.helper.applyGliaThemeFont
import com.glia.widgets.helper.setLocaleText

internal class EntryWidgetPoweredByViewHolder(binding: EntryWidgetPoweredByItemBinding) : EntryWidgetAdapter.ViewHolder(binding.root) {

    init {
        itemView.context.applyGliaThemeFont(binding.title)
        binding.title.setLocaleText(R.string.general_powered)
    }
}
