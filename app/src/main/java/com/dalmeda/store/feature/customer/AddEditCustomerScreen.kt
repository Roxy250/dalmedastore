package com.dalmeda.store.feature.customer

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import com.dalmeda.store.ui.i18n.appString
import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dalmeda.store.R
import com.dalmeda.store.data.customer.Customer
import com.dalmeda.store.data.customer.CustomerName
import com.dalmeda.store.data.customer.NameError
import com.dalmeda.store.data.customer.Aadhaar
import com.dalmeda.store.data.customer.PhoneError
import com.dalmeda.store.di.AppViewModelProvider
import com.dalmeda.store.ui.components.AppTopBar
import com.dalmeda.store.ui.components.CustomerAvatar
import com.dalmeda.store.ui.components.EmptyState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person

@Composable
fun AddEditCustomerScreen(
    onBack: () -> Unit,
    /** Called after a successful save. isNew = a customer was just registered. */
    onSaved: (customerId: String, isNew: Boolean) -> Unit,
    onOpenExisting: (customerId: String) -> Unit,
    viewModel: AddEditCustomerViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state = viewModel.state
    val context = LocalContext.current
    var showDiscard by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.savedCustomerId) {
        val id = state.savedCustomerId ?: return@LaunchedEffect
        viewModel.onSavedHandled()
        onSaved(id, !state.isEdit)
    }

    val tryExit: () -> Unit = {
        if (viewModel.hasUnsavedChanges) showDiscard = true else onBack()
    }
    BackHandler(enabled = !state.isSaving) { tryExit() }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        viewModel.onCaptureResult(ok)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onPhotoPicked(uri)
    }
    val cameraUnavailable = appString(R.string.camera_unavailable)
    val takePhoto: () -> Unit = {
        try {
            cameraLauncher.launch(viewModel.prepareCapture())
        } catch (e: ActivityNotFoundException) {
            viewModel.onCaptureFailedToLaunch()
            Toast.makeText(context, cameraUnavailable, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = appString(if (state.isEdit) R.string.customer_edit_title else R.string.customer_new_title),
                onBack = tryExit,
            )
        },
    ) { padding ->
        when {
            state.notFound -> EmptyState(
                icon = Icons.Filled.Person,
                title = appString(R.string.customer_not_found),
                body = appString(R.string.customer_not_found_body),
                modifier = Modifier.padding(padding),
            )
            state.isLoading -> Unit
            else -> CustomerForm(
                state = state,
                viewModel = viewModel,
                onTakePhoto = takePhoto,
                onChoosePhoto = {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.padding(padding),
            )
        }
    }

    if (state.duplicates.isNotEmpty()) {
        DuplicateDialog(
            duplicates = state.duplicates,
            enteredPhone = state.phone,
            enteredName = state.name,
            isEdit = state.isEdit,
            onOpen = { id ->
                viewModel.dismissDuplicates()
                viewModel.discard()
                onOpenExisting(id)
            },
            onSaveAnyway = { viewModel.save(confirmDuplicates = true) },
            onDismiss = viewModel::dismissDuplicates,
        )
    }

    if (state.saveError) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSaveError,
            text = { Text(appString(R.string.error_save_failed)) },
            confirmButton = { TextButton(onClick = viewModel::dismissSaveError) { Text("OK") } },
        )
    }

    if (state.photoError) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPhotoError,
            text = { Text(appString(R.string.photo_error)) },
            confirmButton = { TextButton(onClick = viewModel::dismissPhotoError) { Text("OK") } },
        )
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text(appString(R.string.discard_title)) },
            text = { Text(appString(R.string.discard_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscard = false
                    viewModel.discard()
                    onBack()
                }) { Text(appString(R.string.discard_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscard = false }) { Text(appString(R.string.discard_keep)) }
            },
        )
    }
}

@Composable
private fun CustomerForm(
    state: AddEditCustomerUiState,
    viewModel: AddEditCustomerViewModel,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PhotoSection(state, onTakePhoto, onChoosePhoto, onRemove = viewModel::removePhoto)

        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::onNameChange,
            label = { Text(appString(R.string.field_name)) },
            isError = state.errors.name != null,
            supportingText = { state.errors.name?.let { Text(nameErrorText(it)) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.phone,
            onValueChange = viewModel::onPhoneChange,
            label = { Text(appString(R.string.field_phone)) },
            isError = state.errors.phone != null,
            supportingText = {
                Text(
                    if (state.errors.phone == PhoneError.INVALID) appString(R.string.error_phone_invalid)
                    else appString(R.string.field_phone_help)
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        var aadhaarFocused by remember { mutableStateOf(false) }
        val aadhaarIncomplete = state.aadhaar.isNotEmpty() && state.aadhaar.length != Aadhaar.LENGTH && !aadhaarFocused
        OutlinedTextField(
            value = state.aadhaar,
            onValueChange = viewModel::onAadhaarChange,
            label = { Text(appString(R.string.field_aadhaar)) },
            isError = state.errors.aadhaar != null || aadhaarIncomplete,
            supportingText = {
                Text(
                    if (state.errors.aadhaar != null || aadhaarIncomplete) appString(R.string.error_aadhaar_invalid)
                    else appString(R.string.field_aadhaar_help)
                )
            },
            visualTransformation = AadhaarVisualTransformation,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { aadhaarFocused = it.isFocused },
        )
        OutlinedTextField(
            value = state.address,
            onValueChange = viewModel::onAddressChange,
            label = { Text(appString(R.string.field_address)) },
            maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.notes,
            onValueChange = viewModel::onNotesChange,
            label = { Text(appString(R.string.field_notes)) },
            minLines = 2,
            maxLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = { viewModel.save() },
            enabled = !state.isSaving && !state.isProcessingPhoto,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(appString(R.string.action_save))
            }
        }
    }
}

/** The photo, centred. Tapping it opens a small menu: take a photo, choose from the gallery, or remove it. */
@Composable
private fun PhotoSection(
    state: AddEditCustomerUiState,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    onRemove: () -> Unit,
) {
    val photoFile = when (val p = state.photo) {
        is PhotoState.Saved -> p.file
        is PhotoState.Staged -> p.file
        PhotoState.None -> null
    }
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .clickable(enabled = !state.isProcessingPhoto) { menu = true },
            ) {
                CustomerAvatar(initials = state.initials, photoFile = photoFile, size = 112.dp)
            }
            if (state.isProcessingPhoto) CircularProgressIndicator(modifier = Modifier.size(44.dp))
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(appString(R.string.photo_take)) }, onClick = { menu = false; onTakePhoto() })
                DropdownMenuItem(text = { Text(appString(R.string.photo_choose)) }, onClick = { menu = false; onChoosePhoto() })
                if (state.photo != PhotoState.None) {
                    DropdownMenuItem(
                        text = { Text(appString(R.string.photo_remove), color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onRemove() },
                    )
                }
            }
        }
        Text(
            appString(R.string.photo_tap_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun nameErrorText(error: NameError): String = when (error) {
    NameError.REQUIRED -> appString(R.string.error_name_required)
    NameError.TOO_SHORT -> appString(R.string.error_name_short)
    NameError.TOO_LONG -> appString(R.string.error_name_long, CustomerName.MAX_LENGTH)
}

@Composable
private fun DuplicateDialog(
    duplicates: List<Customer>,
    enteredPhone: String,
    enteredName: String,
    isEdit: Boolean,
    onOpen: (String) -> Unit,
    onSaveAnyway: () -> Unit,
    onDismiss: () -> Unit,
) {
    val enteredDigits = com.dalmeda.store.data.customer.PhoneNumber.normalize(enteredPhone)
    val enteredNormalized = CustomerName.normalize(enteredName)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appString(R.string.dup_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(appString(R.string.dup_body))
                duplicates.take(5).forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CustomerAvatar(initials = c.initials, photoFile = c.photoFile, size = 36.dp, colorKey = c.id)
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge)
                            val reason = when {
                                enteredDigits != null && c.phone == enteredDigits -> appString(R.string.dup_same_phone)
                                CustomerName.normalize(c.name) == enteredNormalized -> appString(R.string.dup_same_name)
                                else -> null
                            }
                            Text(
                                listOfNotNull(c.phoneDisplay, reason).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { onOpen(c.id) }) { Text(appString(R.string.dup_open)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSaveAnyway) {
                Text(appString(if (isEdit) R.string.dup_save_anyway else R.string.dup_save_new))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(appString(R.string.action_cancel)) }
        },
    )
}

/** Shows digits as "1234 5678 9012" while the stored value stays 12 plain digits. */
private val AadhaarVisualTransformation = VisualTransformation { text ->
    val digits = text.text
    val formatted = Aadhaar.format(digits)
    val mapping = object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int =
            (if (offset > 0) offset + (offset - 1) / 4 else 0).coerceIn(0, formatted.length)

        override fun transformedToOriginal(offset: Int): Int =
            (offset - offset / 5).coerceIn(0, digits.length)
    }
    TransformedText(AnnotatedString(formatted), mapping)
}
