package com.qalam.booxplanner.ai

import android.util.Base64
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.ExtractedItem
import com.qalam.booxplanner.model.MeetingAiResult
import com.qalam.booxplanner.model.OcrResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class GeminiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(240, TimeUnit.SECONDS)
        .writeTimeout(240, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            requireKey(apiKey)
            val body = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", "Reply with OK only."))
                        )
                    )
                )
            }
            val raw = postGenerateContent(apiKey, model, body)
            GeminiJsonParser.extractCandidateText(raw).ifBlank { "OK" }
        }
    }

    suspend fun generateMorningPlan(
        apiKey: String,
        model: String,
        dateIso: String,
        eventsSummary: String,
        openTasksSummary: String,
        peopleFollowUpsSummary: String,
        uiLanguage: AppLanguage
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            requireKey(apiKey)
            val langInstruction = if (uiLanguage == AppLanguage.AR)
                "اكتب الرد بالعربية الواضحة والمختصرة وبنقاط مرتبة."
            else
                "Write a concise, well-structured morning briefing in English."
            val prompt = """
                You are a personal executive planning assistant for a user in Jordan.
                Date: $dateIso.
                $langInstruction
                Produce a short crisp Morning Plan with these sections:
                1. أهم 3 أولويات اليوم / Top 3 Priorities
                2. جدول اليوم والمواعيد / Today's Schedule (including Outlook/device calendar events)
                3. مهام مفتوحة ومتابعات أشخاص (#) / Open Tasks & People Follow-ups
                4. نصيحة سريعة لتنظيم الوقت / Quick Focus Tip

                Data:
                - Schedule: $eventsSummary
                - Open tasks: $openTasksSummary
                - People follow-ups: $peopleFollowUpsSummary
            """.trimIndent()
            val body = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    )
                )
            }
            val raw = postGenerateContent(apiKey, model, body)
            GeminiJsonParser.extractCandidateText(raw).trim()
        }
    }

    suspend fun recognizeHandwriting(
        apiKey: String,
        model: String,
        pngBytes: ByteArray,
        referenceDateIso: String,
        uiLanguage: AppLanguage
    ): Result<OcrResult> = withContext(Dispatchers.IO) {
        runCatching {
            requireKey(apiKey)
            val b64 = Base64.encodeToString(pngBytes, Base64.NO_WRAP)
            val prompt = """
                You are an expert OCR assistant for bilingual Arabic (including Jordanian/Levantine Arabic) and English handwritten notes.
                The note is from date: $referenceDateIso.
                1. Accurately transcribe ALL handwritten text in the image, preserving the original language (Arabic, English, or mixed), line breaks, and bullet lists.
                2. Also detect any appointments, meetings, deadlines, reminders, or actionable tasks mentioned in the handwriting. Resolve relative dates like "tomorrow" / "بكرة" / "الأحد القادم" relative to $referenceDateIso.
                Return ONLY a valid JSON object matching this exact schema:
                {
                  "text": "Full transcribed text preserving Arabic and English",
                  "extracted_items": [
                    {
                      "title": "Short clear title in the note's language",
                      "date_iso": "YYYY-MM-DD",
                      "start_time": "HH:mm or null",
                      "end_time": "HH:mm or null",
                      "location": "string or null",
                      "notes": "string or null",
                      "is_task": false
                    }
                  ]
                }
                UI language hint: ${if (uiLanguage == AppLanguage.AR) "Arabic" else "English"}.
            """.trimIndent()

            val parts = JSONArray()
                .put(JSONObject().put("text", prompt))
                .put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/png")
                            .put("data", b64)
                    )
                )

            val requestJson = buildGenerateRequest(parts, temperature = 0.1)
            val rawResponse = postGenerateContent(apiKey, model, requestJson)
            val candidateText = GeminiJsonParser.extractCandidateText(rawResponse)
            GeminiJsonParser.parseOcrResult(candidateText, referenceDateIso)
        }
    }

    suspend fun extractAppointmentsFromText(
        apiKey: String,
        model: String,
        text: String,
        referenceDateIso: String
    ): Result<List<ExtractedItem>> = withContext(Dispatchers.IO) {
        runCatching {
            requireKey(apiKey)
            val prompt = """
                Extract all appointments, meetings, deadlines, and actionable tasks from the following bilingual (Arabic/English) notes.
                Reference date is $referenceDateIso. Resolve relative dates (e.g., tomorrow, بكرة, next Tuesday, الخميس) into exact YYYY-MM-DD dates.
                Return ONLY a valid JSON object:
                {
                  "extracted_items": [
                    {
                      "title": "Clear title in original language",
                      "date_iso": "YYYY-MM-DD",
                      "start_time": "HH:mm or null",
                      "end_time": "HH:mm or null",
                      "location": "string or null",
                      "notes": "string or null",
                      "is_task": false
                    }
                  ]
                }

                NOTES:
                $text
            """.trimIndent()

            val parts = JSONArray().put(JSONObject().put("text", prompt))
            val requestJson = buildGenerateRequest(parts, temperature = 0.1)
            val rawResponse = postGenerateContent(apiKey, model, requestJson)
            val candidateText = GeminiJsonParser.extractCandidateText(rawResponse)
            GeminiJsonParser.parseExtractedItems(candidateText, referenceDateIso)
        }
    }

    /**
     * Multi-speaker transcription, diarization, summarization, and appointment extraction.
     * Automatically chooses inline base64 for audio <= 14 MB, and Gemini Resumable Files API for > 14 MB.
     */
    suspend fun analyzeMeetingAudio(
        apiKey: String,
        model: String,
        audioFile: File,
        referenceDateIso: String,
        uiLanguage: AppLanguage,
        onStatus: (String) -> Unit = {}
    ): Result<MeetingAiResult> = withContext(Dispatchers.IO) {
        runCatching {
            requireKey(apiKey)
            require(audioFile.exists() && audioFile.length() > 0L) {
                "Audio file is missing or empty."
            }

            val mimeType = detectAudioMimeType(audioFile.name)
            val summaryLangHint = if (uiLanguage == AppLanguage.AR) {
                "Write summary, key_points, decisions, and action_items in Arabic if the meeting is predominantly Arabic (or match the primary spoken language)."
            } else {
                "Write summary, key_points, decisions, and action_items matching the primary spoken language (Arabic or English)."
            }

            val prompt = """
                You are an expert bilingual meeting assistant supporting Modern Standard Arabic, Jordanian/Levantine Arabic dialect, English, and mixed Arabic-English code-switching.
                Meeting date: $referenceDateIso.
                Analyze the attached audio recording and produce complete structured meeting minutes:
                1. A concise suggested meeting title.
                2. A timestamped multi-speaker diarized transcript using consistent labels ("Speaker 1", "Speaker 2", "Speaker 3", ...). Keep every utterance in the exact language/dialect spoken.
                3. Executive summary (overall meeting notes), key points discussed, agreed decisions ("المتفق عليه"), and concrete action items attributed individually to each responsible speaker/person in the format "Name/Speaker X: Task description (due date if mentioned)".
                4. Extracted appointments/meetings/tasks mentioned in the audio with dates resolved relative to $referenceDateIso.
                $summaryLangHint

                Return ONLY a valid JSON object matching this exact schema:
                {
                  "title_suggestion": "Short meeting title",
                  "segments": [
                    {"speaker_id": "Speaker 1", "timestamp": "00:00", "text": "Spoken utterance..."}
                  ],
                  "summary": "Concise executive summary and meeting notes",
                  "key_points": ["Point 1", "Point 2"],
                  "decisions": ["Agreed decision 1"],
                  "action_items": ["Speaker 1 / Name: Assigned task 1", "Speaker 2 / Name: Assigned task 2"],
                  "extracted_items": [
                    {
                      "title": "Follow-up meeting or task",
                      "date_iso": "YYYY-MM-DD",
                      "start_time": "HH:mm or null",
                      "end_time": "HH:mm or null",
                      "location": "string or null",
                      "notes": "string or null",
                      "is_task": false
                    }
                  ]
                }
            """.trimIndent()

            var uploadedFileName: String? = null
            try {
                val parts = JSONArray().put(JSONObject().put("text", prompt))

                if (audioFile.length() <= INLINE_LIMIT_BYTES) {
                    onStatus(
                        if (uiLanguage == AppLanguage.AR) "جارٍ إرسال التسجيل الصوتي إلى Gemini..."
                        else "Sending audio inline to Gemini..."
                    )
                    val bytes = audioFile.readBytes()
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    parts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", mimeType)
                                .put("data", b64)
                        )
                    )
                } else {
                    onStatus(
                        if (uiLanguage == AppLanguage.AR) "جارٍ رفع ملف الصوت الكبير عبر واجهة Gemini Files..."
                        else "Uploading large audio via Gemini Resumable Files API..."
                    )
                    val uploaded = uploadFileResumable(apiKey, audioFile, mimeType)
                    uploadedFileName = uploaded.name

                    onStatus(
                        if (uiLanguage == AppLanguage.AR) "جارٍ معالجة ملف الصوت على خوادم Gemini..."
                        else "Waiting for Gemini to process audio file..."
                    )
                    waitForFileActive(apiKey, uploaded.name)

                    parts.put(
                        JSONObject().put(
                            "file_data",
                            JSONObject()
                                .put("mime_type", mimeType)
                                .put("file_uri", uploaded.uri)
                        )
                    )
                }

                onStatus(
                    if (uiLanguage == AppLanguage.AR) "جارٍ التفريغ الصوتي وتحديد المتحدثين والتلخيص..."
                    else "Transcribing speakers & summarizing meeting..."
                )
                val requestJson = buildGenerateRequest(parts, temperature = 0.15)
                val rawResponse = postGenerateContent(apiKey, model, requestJson)
                val candidateText = GeminiJsonParser.extractCandidateText(rawResponse)
                GeminiJsonParser.parseMeetingResult(candidateText, referenceDateIso)
            } finally {
                if (uploadedFileName != null) {
                    runCatching { deleteUploadedFile(apiKey, uploadedFileName) }
                }
            }
        }
    }

    private fun buildGenerateRequest(parts: JSONArray, temperature: Double): JSONObject {
        return JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts)
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", temperature)
                    .put("responseMimeType", "application/json")
            )
        }
    }

    private fun postGenerateContent(apiKey: String, model: String, bodyJson: JSONObject): String {
        val cleanModel = model.trim().ifBlank { "gemini-2.5-flash" }.removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey.trim())
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = extractErrorMessage(respBody) ?: "HTTP ${resp.code}"
                throw IllegalStateException("Gemini API error (${resp.code}): $msg")
            }
            return respBody
        }
    }

    private data class UploadedFile(val name: String, val uri: String)

    private fun uploadFileResumable(apiKey: String, file: File, mimeType: String): UploadedFile {
        // Step 1: Initiate resumable upload session
        val startUrl = "https://generativelanguage.googleapis.com/upload/v1beta/files"
        val metaJson = JSONObject().put("file", JSONObject().put("display_name", file.name))
        val startReq = Request.Builder()
            .url(startUrl)
            .header("x-goog-api-key", apiKey.trim())
            .header("X-Goog-Upload-Protocol", "resumable")
            .header("X-Goog-Upload-Command", "start")
            .header("X-Goog-Upload-Header-Content-Length", file.length().toString())
            .header("X-Goog-Upload-Header-Content-Type", mimeType)
            .post(metaJson.toString().toRequestBody(jsonMediaType))
            .build()

        val uploadUrl = client.newCall(startReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Upload start failed (${resp.code}): ${resp.body?.string().orEmpty()}")
            }
            resp.header("X-Goog-Upload-URL")
                ?: resp.header("x-goog-upload-url")
                ?: throw IllegalStateException("Missing X-Goog-Upload-URL header from Gemini Files API")
        }

        // Step 2: Stream file bytes with upload, finalize
        val streamingBody = object : RequestBody() {
            override fun contentType() = mimeType.toMediaType()
            override fun contentLength() = file.length()
            override fun writeTo(sink: BufferedSink) {
                file.source().use { source ->
                    sink.writeAll(source)
                }
            }
        }

        val uploadReq = Request.Builder()
            .url(uploadUrl)
            .header("x-goog-api-key", apiKey.trim())
            .header("X-Goog-Upload-Offset", "0")
            .header("X-Goog-Upload-Command", "upload, finalize")
            .post(streamingBody)
            .build()

        client.newCall(uploadReq).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Audio upload failed (${resp.code}): ${extractErrorMessage(respBody) ?: respBody}")
            }
            val fileObj = JSONObject(respBody).optJSONObject("file")
                ?: throw IllegalStateException("Missing file object in upload response")
            val name = fileObj.getString("name")
            val uri = fileObj.getString("uri")
            return UploadedFile(name = name, uri = uri)
        }
    }

    private suspend fun waitForFileActive(apiKey: String, fileName: String) {
        val statusUrl = "https://generativelanguage.googleapis.com/v1beta/$fileName"
        repeat(45) {
            val req = Request.Builder()
                .url(statusUrl)
                .header("x-goog-api-key", apiKey.trim())
                .get()
                .build()
            val state = client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("File status check failed (${resp.code})")
                }
                JSONObject(body).optString("state", "ACTIVE")
            }
            when (state.uppercase()) {
                "ACTIVE" -> return
                "FAILED" -> throw IllegalStateException("Gemini failed to process the audio file.")
                else -> delay(2000L)
            }
        }
        throw IllegalStateException("Timed out waiting for Gemini audio processing.")
    }

    private fun deleteUploadedFile(apiKey: String, fileName: String) {
        val url = "https://generativelanguage.googleapis.com/v1beta/$fileName"
        val req = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey.trim())
            .delete()
            .build()
        client.newCall(req).execute().close()
    }

    private fun extractErrorMessage(body: String): String? {
        return try {
            JSONObject(body).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun requireKey(apiKey: String) {
        if (apiKey.isBlank()) {
            throw IllegalStateException("Missing Gemini API key. Please add your API key in Settings.")
        }
    }

    private fun detectAudioMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "m4a", "mp4" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg", "opus" -> "audio/ogg"
            "webm" -> "audio/webm"
            "aac" -> "audio/aac"
            "flac" -> "audio/flac"
            "3gp" -> "audio/3gpp"
            else -> "audio/mp4"
        }
    }

    companion object {
        const val INLINE_LIMIT_BYTES: Long = 14L * 1024L * 1024L
    }
}
