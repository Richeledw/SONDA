package com.ytmrs.android.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.IOException
import kotlin.math.min

/**
 * DataSource personalizado de Media3 respaldado por [StreamBuffer]
 * para replicar la descarga progresiva por bloques y el seek de `ytm-rs`.
 */
@OptIn(UnstableApi::class)
class StreamBufferDataSource(
    private val buffer: StreamBuffer,
) : BaseDataSource(/* isNetwork = */ true) {

    class Factory(private val buffer: StreamBuffer) : DataSource.Factory {
        override fun createDataSource(): DataSource = StreamBufferDataSource(buffer)
    }

    private var uri: Uri? = null
    private var position: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        buffer.liftLimit()
        buffer.start()

        position = dataSpec.position
        val total = buffer.totalBytes
        if (position > total) {
            throw IOException("Posición fuera de rango: $position > $total")
        }
        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            min(dataSpec.length, total - position)
        } else {
            total - position
        }
        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(target: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val toRead = min(length.toLong(), bytesRemaining).toInt()
        val read = buffer.readAt(position, target, offset, toRead)
        if (read <= 0) return C.RESULT_END_OF_INPUT

        position += read
        bytesRemaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        if (opened) {
            opened = false
            transferEnded()
        }
        uri = null
    }
}
