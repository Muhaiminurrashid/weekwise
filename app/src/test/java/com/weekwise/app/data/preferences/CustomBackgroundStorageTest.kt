package com.weekwise.app.data.preferences

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
class CustomBackgroundStorageTest {

    private lateinit var context: Context
    private lateinit var storage: CustomBackgroundStorage
    private lateinit var tempSourceDir: File

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        storage = CustomBackgroundStorage(context)
        tempSourceDir = File(context.cacheDir, "test_sources").apply { mkdirs() }
    }

    @Test
    fun `resolveExtension handles supported mimes and filename fallback`() {
        assertThat(storage.resolveExtension("image/png", null)).isEqualTo("png")
        assertThat(storage.resolveExtension("image/gif", null)).isEqualTo("gif")
        assertThat(storage.resolveExtension("image/jpeg", null)).isEqualTo("jpg")
        assertThat(storage.resolveExtension("image/webp", null)).isEqualTo("webp")
        assertThat(storage.resolveExtension("application/octet-stream", "wall.gif")).isEqualTo("gif")
        assertThat(storage.resolveExtension("application/pdf", "doc.pdf")).isNull()
    }

    @Test
    fun `replaceFromUri saves valid PNG and cleans up previous file after commit`() = runTest {
        storage.clearAll()

        val firstPng = createValidPngFile("first.png")
        var committedName: String? = null
        val firstResult = storage.replaceFromUri(Uri.fromFile(firstPng)) { name ->
            committedName = name
        }
        assertThat(firstResult.isSuccess).isTrue()
        val firstSaved = storage.resolveFile(committedName)
        assertThat(firstSaved).isNotNull()
        assertThat(firstSaved!!.exists()).isTrue()

        val secondPng = createValidPngFile("second.png")
        var secondCommitted: String? = null
        val secondResult = storage.replaceFromUri(Uri.fromFile(secondPng)) { name ->
            secondCommitted = name
        }
        assertThat(secondResult.isSuccess).isTrue()
        assertThat(secondCommitted).isNotEqualTo(committedName)
        assertThat(storage.resolveFile(secondCommitted)?.exists()).isTrue()
        // Old file should now be cleaned up
        assertThat(storage.resolveFile(committedName)).isNull()
    }

    @Test
    fun `replaceFromUri rejects corrupt image and preserves previous background`() = runTest {
        storage.clearAll()

        val validPng = createValidPngFile("valid.png")
        var committedName: String? = null
        storage.replaceFromUri(Uri.fromFile(validPng)) { committedName = it }
        val existingFile = storage.resolveFile(committedName)!!

        val corruptPng = File(tempSourceDir, "corrupt.png").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6))
        }
        val result = storage.replaceFromUri(Uri.fromFile(corruptPng)) {
            error("onCommit should not be called for corrupt image")
        }

        assertThat(result.isFailure).isTrue()
        assertThat(existingFile.exists()).isTrue()
        assertThat(existingFile.parentFile?.listFiles()?.map { it.name })
            .containsExactly(existingFile.name)
    }

    @Test
    fun `replaceFromUri rejects empty file and invalid gif header`() = runTest {
        storage.clearAll()

        val emptyPng = File(tempSourceDir, "empty.png").apply { writeBytes(ByteArray(0)) }
        val emptyResult = storage.replaceFromUri(Uri.fromFile(emptyPng)) {}
        assertThat(emptyResult.isFailure).isTrue()

        val fakeGif = File(tempSourceDir, "fake.gif").apply {
            writeText("NOT_A_GIF_HEADER")
        }
        val fakeGifResult = storage.replaceFromUri(Uri.fromFile(fakeGif)) {}
        assertThat(fakeGifResult.isFailure).isTrue()
        assertThat(File(context.filesDir, "backgrounds").listFiles().orEmpty()).isEmpty()
    }

    @Test
    fun `replaceFromUri preserves previous file when commit throws`() = runTest {
        storage.clearAll()

        val firstPng = createValidPngFile("first.png")
        var firstName: String? = null
        storage.replaceFromUri(Uri.fromFile(firstPng)) { firstName = it }

        val secondPng = createValidPngFile("second.png")
        val failResult = storage.replaceFromUri(Uri.fromFile(secondPng)) {
            throw IllegalStateException("Simulated DataStore write failure")
        }

        assertThat(failResult.isFailure).isTrue()
        val files = File(context.filesDir, "backgrounds").listFiles().orEmpty()
        assertThat(files.map { it.name }).containsExactly(firstName)
    }

    @Test
    fun `clearAll deletes stored background files`() = runTest {
        val png = createValidPngFile("clear_test.png")
        var name: String? = null
        storage.replaceFromUri(Uri.fromFile(png)) { name = it }
        assertThat(storage.resolveFile(name)).isNotNull()

        storage.clearAll()
        assertThat(storage.resolveFile(name)).isNull()
    }

    private fun createValidPngFile(name: String): File {
        val file = File(tempSourceDir, name)
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        return file
    }
}
