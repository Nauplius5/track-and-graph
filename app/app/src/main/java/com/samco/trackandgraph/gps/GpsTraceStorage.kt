package com.samco.trackandgraph.gps

import android.content.Context
import com.samco.trackandgraph.data.di.IODispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

interface GpsTraceStorage {
    suspend fun read(): GpsTrace?
    suspend fun write(trace: GpsTrace)
    suspend fun delete()
}

@Singleton
class FileGpsTraceStorage @Inject constructor(
    @ApplicationContext context: Context,
    @IODispatcher private val io: CoroutineDispatcher,
) : GpsTraceStorage {
    private val file = File(context.filesDir, "gps/last_trace.json")
    private val temporaryFile = File(file.absolutePath + ".tmp")
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun read(): GpsTrace? = withContext(io) {
        if (!file.isFile) return@withContext null
        runCatching {
            json.decodeFromString(GpsTrace.serializer(), file.readText())
        }.getOrNull()
    }

    override suspend fun write(trace: GpsTrace) = withContext(io) {
        file.parentFile?.mkdirs()
        temporaryFile.writeText(json.encodeToString(GpsTrace.serializer(), trace))
        if (file.exists() && !file.delete()) {
            throw IOException("Unable to replace the stored GPS trace")
        }
        if (!temporaryFile.renameTo(file)) {
            temporaryFile.copyTo(file, overwrite = true)
            temporaryFile.delete()
        }
    }

    override suspend fun delete() = withContext(io) {
        file.delete()
        temporaryFile.delete()
        Unit
    }
}
