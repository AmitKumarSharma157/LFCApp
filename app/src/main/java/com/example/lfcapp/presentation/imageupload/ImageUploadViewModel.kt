package com.example.lfcapp.presentation.imageupload

import android.graphics.Bitmap
import androidx.annotation.WorkerThread
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.lfcapp.camera.ImageEncoder
import com.example.lfcapp.camera.PixelRect
import com.example.lfcapp.domain.model.ImageUploadRequest
import com.example.lfcapp.domain.usecase.ProcessImageUseCase
import com.example.lfcapp.domain.util.DomainResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

@HiltViewModel
class ImageUploadViewModel @Inject constructor(
    private val processImage: ProcessImageUseCase,
    private val imageEncoder: ImageEncoder,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ImageUploadUiState>(ImageUploadUiState.Idle)
    val uiState: StateFlow<ImageUploadUiState> = _uiState.asStateFlow()

    // Kept here (not in the screen) so the photo survives rotation while the camera is closed.
    private val _capturedPhoto = MutableStateFlow<Bitmap?>(null)
    val capturedPhoto: StateFlow<Bitmap?> = _capturedPhoto.asStateFlow()

    private var uploadJob: Job? = null

    /**
     * Must be called from a background thread (the camera callback executor). Prepares the photo
     * synchronously so it is ready before the screen closes the camera, then uploads it right away.
     */
    @WorkerThread
    fun onPhotoCaptured(frame: Bitmap, rotationDegrees: Int, sensorCrop: PixelRect) {
        try {
            _capturedPhoto.value = imageEncoder.prepare(frame, rotationDegrees, sensorCrop)
        } catch (e: Exception) {
            _uiState.value = ImageUploadUiState.Error("Could not process the photo: ${e.message}")
            return
        }
        uploadCapturedPhoto()
    }

    fun onCaptureFailed(message: String) {
        _uiState.value = ImageUploadUiState.Error("Could not take the photo: $message")
    }

    fun retake() {
        uploadJob?.cancel()
        _capturedPhoto.value = null
        _uiState.value = ImageUploadUiState.Idle
    }

    /** Encodes the captured photo off the main thread, then uploads it. Also used to retry. */
    fun uploadCapturedPhoto() {
        val photo = _capturedPhoto.value ?: return
        uploadJob?.cancel()
        _uiState.value = ImageUploadUiState.Loading
        uploadJob = viewModelScope.launch {
            val imageBase64 = try {
                withContext(Dispatchers.Default) { imageEncoder.toBase64Jpeg(photo) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ImageUploadUiState.Error(
                    "Could not process the photo: ${e.message}", canRetry = false,
                )
                return@launch
            }

            val request = ImageUploadRequest(
                Image = imageBase64,
                UnitId = UNIT_ID,
                PrinterName = PRINTER_NAME,
                UserData = USER_DATA,
                MessageId = UUID.randomUUID().toString(),
            )
            _uiState.value = when (val result = processImage(request)) {
                is DomainResult.Success -> ImageUploadUiState.Success(
                    status = result.data.Status,
                    parsedId = result.data.ParsedID,
                )
                is DomainResult.Failure -> ImageUploadUiState.Error(result.message)
            }
        }
    }

    // TODO: Replace with real values once the source for unit/printer/user data is decided.
    private companion object {
        const val UNIT_ID = "101261"
        const val PRINTER_NAME = "test123"
        const val USER_DATA = "BP STOCKHOLM HUB SESTH"
    }
}
