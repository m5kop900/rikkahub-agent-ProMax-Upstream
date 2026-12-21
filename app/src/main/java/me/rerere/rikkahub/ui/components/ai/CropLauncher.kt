package me.rerere.rikkahub.ui.components.ai

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.common.android.Logging
import me.rerere.common.android.appTempFolder
import me.rerere.rikkahub.ui.context.LocalToaster
import me.rerere.ui.crop.ImageCropDialog
import me.rerere.ui.toast.ToastType
import java.io.File

/**
 * 返回一个打开裁剪对话框的函数。裁好的图片先写成临时的 JPEG 交给 [onCroppedImageReady]，回调结束后删除；
 * 不管裁剪完成还是取消，最后都会调用 [onCleanup]。
 *
 * @param aspectRatio 固定的宽高比（宽 / 高），为空时可以自由裁剪
 */
@Composable
internal fun useCropLauncher(
    onCroppedImageReady: (Uri) -> Unit,
    onCropError: (Throwable) -> Unit = {},
    onCleanup: (() -> Unit)? = null,
): Pair<ActivityResultLauncher<Intent>, (Uri) -> Unit> {
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf<Uri?>(null) }
    // 写文件期间对话框还开着，防止连点确认存出两张
    var saving by remember { mutableStateOf(false) }

    val cropActivityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val resultIntent = result.data
        val returnedOutput = resultIntent?.let(UCrop::getOutput)
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val error = resultIntent?.let(UCrop::getError)
            when {
                error != null -> onCropError(error)
                returnedOutput == null -> onCropError(IllegalStateException("Image crop returned no output"))
                !runCatching { returnedOutput.toFile().isFile }.getOrDefault(false) ->
                    onCropError(IllegalStateException("Image crop output is missing"))
                else -> onCroppedImageReady(returnedOutput)
            }
        } else if (result.resultCode == UCrop.RESULT_ERROR) {
            onCropError(
                resultIntent?.let(UCrop::getError)
                    ?: IllegalStateException("Image crop failed without an error detail"),
            )
        }
        cropOutputUri?.toFile()?.delete()
        if (returnedOutput != cropOutputUri) returnedOutput?.let { runCatching { it.toFile().delete() } }
        cropOutputUri = null
        onCleanup?.invoke()
    }

    val launchCrop: (Uri) -> Unit = { sourceUri ->
        val outputFile = File(context.appTempFolder, "crop_output_${System.currentTimeMillis()}.png")
        cropOutputUri = Uri.fromFile(outputFile)

        val cropIntent = UCrop.of(sourceUri, cropOutputUri!!).withOptions(UCrop.Options().apply {
            setFreeStyleCropEnabled(true)
            setAllowedGestures(
                UCropActivity.SCALE, UCropActivity.ROTATE, UCropActivity.NONE
            )
            setCompressionFormat(Bitmap.CompressFormat.PNG)
        }).withMaxResultSize(4096, 4096).getIntent(context)

        cropActivityLauncher.launch(cropIntent)
    }

    return { source = it }
}
