package com.dalmeda.store.feature.customer

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.dalmeda.store.data.customer.Aadhaar
import com.dalmeda.store.data.customer.PhoneNumber
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.data.customer.CustomerInput
import com.dalmeda.store.data.customer.CustomerInputErrors
import com.dalmeda.store.data.customer.CustomerName
import com.dalmeda.store.data.customer.CustomerRepository
import com.dalmeda.store.data.customer.CustomerValidator
import com.dalmeda.store.data.photo.PhotoStore
import com.dalmeda.store.ui.navigation.AddEditCustomerRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

/** The photo shown on the form. */
sealed interface PhotoState {
    data object None : PhotoState
    /** The photo already saved for this customer. */
    data class Saved(val fileName: String, val file: File) : PhotoState
    /** A new photo picked/taken on this form, not saved yet. */
    data class Staged(val file: File) : PhotoState
}

data class AddEditCustomerUiState(
    val isEdit: Boolean,
    val isLoading: Boolean,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    /** Digits only, up to 12; the screen shows them as XXXX XXXX XXXX. */
    val aadhaar: String = "",
    val photo: PhotoState = PhotoState.None,
    val isProcessingPhoto: Boolean = false,
    val photoError: Boolean = false,
    val errors: CustomerInputErrors = CustomerInputErrors(),
    val duplicates: List<Customer> = emptyList(),
    val isSaving: Boolean = false,
    val saveError: Boolean = false,
    val savedCustomerId: String? = null,
    val notFound: Boolean = false,
) {
    val initials: String get() = CustomerName.initials(name)
}

/**
 * Register / edit a customer.
 *
 * Form fields and the staged photo are mirrored into [SavedStateHandle], so
 * if Android kills the app while the camera is open (common on low-memory
 * phones) nothing typed is lost.
 */
class AddEditCustomerViewModel(
    private val handle: SavedStateHandle,
    private val repository: CustomerRepository,
    private val photoStore: PhotoStore,
) : ViewModel() {

    private val route = handle.toRoute<AddEditCustomerRoute>()
    private val customerId: String? = route.customerId

    var state by mutableStateOf(AddEditCustomerUiState(isEdit = customerId != null, isLoading = true))
        private set

    private var originalInput = CustomerInput("", "", "", "", "")
    private var originalPhotoName: String? = null

    init {
        val restoring = handle.get<Boolean>(KEY_FORM_SAVED) == true
        viewModelScope.launch {
            if (!restoring) photoStore.clearStaging()

            var existing: Customer? = null
            if (customerId != null) {
                existing = repository.getCustomer(customerId)
                if (existing == null) {
                    state = state.copy(isLoading = false, notFound = true)
                    return@launch
                }
                originalInput = CustomerInput(existing.name, existing.phoneDisplay.orEmpty(), existing.address.orEmpty(), existing.notes.orEmpty(), existing.aadhaar.orEmpty())
                originalPhotoName = existing.photoFileName
            }
            val savedPhoto: PhotoState = existing?.let { c ->
                if (c.photoFileName != null && c.photoFile != null) PhotoState.Saved(c.photoFileName, c.photoFile) else null
            } ?: PhotoState.None

            state = if (restoring) {
                val stagedPath = handle.get<String>(KEY_STAGED_PATH)
                val photo = when (handle.get<String>(KEY_PHOTO_MODE)) {
                    MODE_STAGED -> stagedPath?.let(::File)?.takeIf { it.exists() }?.let { PhotoState.Staged(it) } ?: savedPhoto
                    MODE_NONE -> PhotoState.None
                    else -> savedPhoto
                }
                state.copy(
                    isLoading = false,
                    name = handle.get<String>(KEY_NAME) ?: "",
                    phone = handle.get<String>(KEY_PHONE) ?: "",
                    address = handle.get<String>(KEY_ADDRESS) ?: "",
                    notes = handle.get<String>(KEY_NOTES) ?: "",
                    aadhaar = handle.get<String>(KEY_AADHAAR) ?: "",
                    photo = photo,
                )
            } else {
                val typed = route.prefill?.trim().orEmpty()
                val typedIsNumber = typed.isNotEmpty() && typed.none { it.isLetter() }
                state.copy(
                    isLoading = false,
                    name = if (typed.isNotEmpty() && !typedIsNumber) CustomerName.clean(typed).take(CustomerName.MAX_LENGTH) else originalInput.name,
                    phone = if (typedIsNumber) PhoneNumber.typing(typed) else originalInput.phone,
                    address = originalInput.address,
                    notes = originalInput.notes,
                    aadhaar = originalInput.aadhaar,
                    photo = savedPhoto,
                )
            }
        }
    }

    val hasUnsavedChanges: Boolean
        get() = !state.isLoading && (currentInput() != originalInput || photoChanged())

    fun onNameChange(value: String) {
        update(state.copy(name = value.take(CustomerName.MAX_LENGTH + 10), errors = state.errors.copy(name = null)))
    }

    fun onPhoneChange(value: String) {
        // Exactly 10 digits: nothing else can be typed.
        update(state.copy(phone = PhoneNumber.typing(value), errors = state.errors.copy(phone = null)))
    }

    fun onAadhaarChange(value: String) {
        update(state.copy(aadhaar = Aadhaar.digitsOnly(value), errors = state.errors.copy(aadhaar = null)))
    }

    fun onAddressChange(value: String) = update(state.copy(address = value.take(CustomerValidator.MAX_ADDRESS)))
    fun onNotesChange(value: String) = update(state.copy(notes = value.take(CustomerValidator.MAX_NOTES)))

    // ---- Photo -------------------------------------------------------------------------------

    /** Returns a URI for the camera to write into; call [onCaptureResult] with the outcome. */
    fun prepareCapture(): Uri {
        val (uri, file) = photoStore.newCaptureTarget()
        handle[KEY_PENDING_CAPTURE] = file.path
        return uri
    }

    fun onCaptureResult(success: Boolean) {
        val path = handle.get<String>(KEY_PENDING_CAPTURE) ?: return
        handle.remove<String>(KEY_PENDING_CAPTURE)
        val file = File(path)
        if (!success || !file.exists() || file.length() == 0L) {
            file.delete()
            return
        }
        stagePhoto(Uri.fromFile(file), deleteAfter = file)
    }

    fun onCaptureFailedToLaunch() {
        handle.get<String>(KEY_PENDING_CAPTURE)?.let { File(it).delete() }
        handle.remove<String>(KEY_PENDING_CAPTURE)
    }

    fun onPhotoPicked(uri: Uri) = stagePhoto(uri, deleteAfter = null)

    fun removePhoto() {
        (state.photo as? PhotoState.Staged)?.let { photoStore.discard(it.file) }
        update(state.copy(photo = PhotoState.None, photoError = false))
    }

    fun dismissPhotoError() {
        state = state.copy(photoError = false)
    }

    private fun stagePhoto(source: Uri, deleteAfter: File?) {
        state = state.copy(isProcessingPhoto = true, photoError = false)
        viewModelScope.launch {
            val staged = photoStore.stage(source)
            deleteAfter?.delete()
            if (staged == null) {
                state = state.copy(isProcessingPhoto = false, photoError = true)
            } else {
                (state.photo as? PhotoState.Staged)?.let { photoStore.discard(it.file) }
                update(state.copy(isProcessingPhoto = false, photo = PhotoState.Staged(staged)))
            }
        }
    }

    // ---- Save --------------------------------------------------------------------------------

    /** [confirmDuplicates] = user already saw the "may already exist" warning and chose to save. */
    fun save(confirmDuplicates: Boolean = false) {
        if (state.isSaving || state.isLoading || state.isProcessingPhoto) return
        val (valid, errors) = CustomerValidator.validate(currentInput())
        if (valid == null) {
            state = state.copy(errors = errors)
            return
        }
        state = state.copy(isSaving = true, saveError = false, duplicates = emptyList())
        viewModelScope.launch {
            try {
                if (!confirmDuplicates) {
                    val duplicates = repository.findPossibleDuplicates(valid, customerId)
                    if (duplicates.isNotEmpty()) {
                        state = state.copy(isSaving = false, duplicates = duplicates)
                        return@launch
                    }
                }

                val id = customerId ?: repository.newId()
                val photo = state.photo
                val photoName = when (photo) {
                    is PhotoState.Staged -> photoStore.commit(id, photo.file)
                    is PhotoState.Saved -> photo.fileName
                    PhotoState.None -> null
                }
                try {
                    if (customerId == null) repository.create(id, valid, photoName)
                    else repository.update(id, valid, photoName)
                } catch (e: Exception) {
                    // Roll back the copied photo; the staged original is still on the form.
                    if (photo is PhotoState.Staged && photoName != null) photoStore.delete(photoName)
                    throw e
                }

                // Saved. Clean up the replaced photo and the staging copy.
                val old = originalPhotoName
                if (old != null && old != photoName) photoStore.delete(old)
                if (photo is PhotoState.Staged) photoStore.discard(photo.file)
                clearSavedForm()
                state = state.copy(isSaving = false, savedCustomerId = id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = state.copy(isSaving = false, saveError = true)
            }
        }
    }

    fun dismissDuplicates() {
        state = state.copy(duplicates = emptyList())
    }

    fun dismissSaveError() {
        state = state.copy(saveError = false)
    }

    fun onSavedHandled() {
        state = state.copy(savedCustomerId = null)
    }

    /** Called when the user discards the form. */
    fun discard() {
        (state.photo as? PhotoState.Staged)?.let { photoStore.discard(it.file) }
        clearSavedForm()
    }

    // ---- Helpers -----------------------------------------------------------------------------

    private fun currentInput() = CustomerInput(state.name, state.phone, state.address, state.notes, state.aadhaar)

    private fun photoChanged(): Boolean = when (val p = state.photo) {
        is PhotoState.Staged -> true
        is PhotoState.Saved -> p.fileName != originalPhotoName
        PhotoState.None -> originalPhotoName != null
    }

    private fun update(newState: AddEditCustomerUiState) {
        state = newState
        handle[KEY_FORM_SAVED] = true
        handle[KEY_NAME] = newState.name
        handle[KEY_PHONE] = newState.phone
        handle[KEY_ADDRESS] = newState.address
        handle[KEY_NOTES] = newState.notes
        handle[KEY_AADHAAR] = newState.aadhaar
        when (val p = newState.photo) {
            is PhotoState.Staged -> { handle[KEY_PHOTO_MODE] = MODE_STAGED; handle[KEY_STAGED_PATH] = p.file.path }
            is PhotoState.Saved -> { handle[KEY_PHOTO_MODE] = MODE_SAVED; handle.remove<String>(KEY_STAGED_PATH) }
            PhotoState.None -> { handle[KEY_PHOTO_MODE] = MODE_NONE; handle.remove<String>(KEY_STAGED_PATH) }
        }
    }

    private fun clearSavedForm() {
        listOf(KEY_FORM_SAVED, KEY_NAME, KEY_PHONE, KEY_ADDRESS, KEY_NOTES, KEY_AADHAAR, KEY_PHOTO_MODE, KEY_STAGED_PATH)
            .forEach { handle.remove<Any>(it) }
    }

    private companion object {
        const val KEY_FORM_SAVED = "form_saved"
        const val KEY_NAME = "name"
        const val KEY_PHONE = "phone"
        const val KEY_ADDRESS = "address"
        const val KEY_NOTES = "notes"
        const val KEY_AADHAAR = "aadhaar"
        const val KEY_PHOTO_MODE = "photo_mode"
        const val KEY_STAGED_PATH = "staged_path"
        const val KEY_PENDING_CAPTURE = "pending_capture"
        const val MODE_STAGED = "staged"
        const val MODE_SAVED = "saved"
        const val MODE_NONE = "none"
    }
}
