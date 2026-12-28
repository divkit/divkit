package com.yandex.div.gradle

import com.luciad.imageio.webp.WebPImageWriterSpi
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

private const val PNG_SIGNATURE = "89504e470d0a1a0a"

/**
 * Re-encodes the `.webp` files of the [directory] that contain PNG data to lossless WebP.
 *
 * Roborazzi writes only PNG on iOS, which is several times larger.
 */
@OptIn(ExperimentalStdlibApi::class)
fun convertPngToWebP(directory: File) {
    directory.walk()
        .filter { it.isFile && it.extension == "webp" }
        .filter { file ->
            file.inputStream().use { it.readNBytes(PNG_SIGNATURE.length / 2) }.toHexString() == PNG_SIGNATURE
        }
        .forEach { it.convertToWebP() }
}

private fun File.convertToWebP() {
    val image = ImageIO.read(this)
    val writer = WebPImageWriterSpi().createWriterInstance()
    val parameters = writer.defaultWriteParam.apply {
        compressionMode = ImageWriteParam.MODE_EXPLICIT
        compressionType = "Lossless"
    }
    delete()
    ImageIO.createImageOutputStream(this).use { output ->
        writer.output = output
        writer.write(null, IIOImage(image, null, null), parameters)
    }
    writer.dispose()
}
