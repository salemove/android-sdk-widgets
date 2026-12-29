package com.glia.exampleapp.ui.visitorinfo

import androidx.lifecycle.ViewModel
import com.glia.exampleapp.data.description
import com.glia.widgets.GliaWidgets
import com.glia.widgets.visitor.VisitorInfo
import com.glia.widgets.visitor.VisitorInfoUpdateRequest
import com.glia.widgets.visitor.VisitorInfoUpdateRequest.CustomAttributesUpdateMethod
import com.glia.widgets.visitor.VisitorInfoUpdateRequest.NoteUpdateMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** @property id identifies the row in the list, because the visitor can edit the [key]. */
data class CustomAttribute(val id: Int, val key: String = "", val value: String = "")

data class VisitorInfoFields(
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val externalId: String = "",
    val notes: String = "",
    val customAttributes: List<CustomAttribute> = emptyList()
)

data class VisitorInfoUiState(
    val fields: VisitorInfoFields = VisitorInfoFields(),
    val savedFields: VisitorInfoFields = VisitorInfoFields(),
    val visitorId: String = "",
    val generatedName: String = "",
    val notesMethod: NoteUpdateMethod = NoteUpdateMethod.REPLACE,
    val attributesMethod: CustomAttributesUpdateMethod = CustomAttributesUpdateMethod.MERGE,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null
) {
    val hasChanges: Boolean get() = fields != savedFields
}

class VisitorInfoViewModel : ViewModel() {

    private val _uiState: MutableStateFlow<VisitorInfoUiState> = MutableStateFlow(VisitorInfoUiState())
    val uiState: StateFlow<VisitorInfoUiState> = _uiState.asStateFlow()

    private var nextAttributeId: Int = 0

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        attempt { GliaWidgets.getVisitorInfo(onResult = ::onLoaded, onError = { onFailed(it) }) }
    }

    fun save() {
        val state = uiState.value
        _uiState.update { it.copy(isSaving = true, error = null) }
        attempt {
            GliaWidgets.updateVisitorInfo(
                state.toUpdateRequest(),
                onComplete = { _uiState.update { it.copy(isSaving = false, isSaved = true) } },
                onError = { onFailed(it) }
            )
        }
    }

    fun edit(change: VisitorInfoFields.() -> VisitorInfoFields): Unit = _uiState.update { it.copy(fields = it.fields.change()) }

    fun setNotesMethod(method: NoteUpdateMethod): Unit = _uiState.update { it.copy(notesMethod = method) }

    fun setAttributesMethod(method: CustomAttributesUpdateMethod): Unit = _uiState.update { it.copy(attributesMethod = method) }

    fun addAttribute() {
        val attribute = CustomAttribute(nextAttributeId++)
        edit { copy(customAttributes = customAttributes + attribute) }
    }

    fun editAttribute(attribute: CustomAttribute): Unit = edit {
        copy(customAttributes = customAttributes.map { if (it.id == attribute.id) attribute else it })
    }

    fun removeAttribute(id: Int): Unit = edit { copy(customAttributes = customAttributes.filterNot { it.id == id }) }

    fun dismissError(): Unit = _uiState.update { it.copy(error = null) }

    private fun attempt(action: () -> Unit) {
        runCatching(action).onFailure(::onFailed)
    }

    private fun onFailed(error: Throwable): Unit =
        _uiState.update { it.copy(isLoading = false, isSaving = false, error = error.description) }

    private fun onLoaded(info: VisitorInfo) {
        val fields = VisitorInfoFields(
            name = info.name.orEmpty(),
            email = info.email.orEmpty(),
            phone = info.phone.orEmpty(),
            externalId = info.externalId.orEmpty(),
            notes = info.note.orEmpty(),
            customAttributes = info.customAttributes.toSortedMap().map { (key, value) -> CustomAttribute(nextAttributeId++, key, value) }
        )
        _uiState.update {
            it.copy(
                isLoading = false,
                fields = fields,
                savedFields = fields,
                visitorId = info.id.orEmpty(),
                generatedName = info.generatedName.orEmpty()
            )
        }
    }

    private fun VisitorInfoUiState.toUpdateRequest(): VisitorInfoUpdateRequest = VisitorInfoUpdateRequest(
        name = changed(VisitorInfoFields::name),
        email = changed(VisitorInfoFields::email),
        phone = changed(VisitorInfoFields::phone),
        externalId = changed(VisitorInfoFields::externalId),
        note = changed(VisitorInfoFields::notes),
        noteUpdateMethod = notesMethod,
        customAttributes = fields.customAttributes.filter { it.key.isNotBlank() }.associate { it.key to it.value },
        customAttrsUpdateMethod = attributesMethod
    )

    /** Null keeps the value on the server. An empty string clears it. */
    private fun VisitorInfoUiState.changed(field: (VisitorInfoFields) -> String): String? =
        field(fields).takeIf { it != field(savedFields) }
}
