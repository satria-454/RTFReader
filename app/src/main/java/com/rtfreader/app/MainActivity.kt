package com.rtfreader.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.rtfreader.app.databinding.ActivityMainBinding
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val openDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            uri?.let { loadRtfUri(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnOpenRtf.setOnClickListener {
            openDocumentLauncher.launch(arrayOf("*/*"))
        }

        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { loadRtfUri(it) }
        }
    }

    private fun loadRtfUri(uri: Uri) {
        val fileName = queryFileName(uri) ?: uri.lastPathSegment ?: "dokumen.rtf"
        binding.tvFileInfo.text = "File: $fileName"

        val rawText = contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input)).use { reader ->
                reader.readText()
            }
        } ?: ""

        binding.tvRtfContent.text = extractPlainTextFromRtf(rawText)
    }

    private fun queryFileName(uri: Uri): String? {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex >= 0 && cursor.moveToFirst()) {
                return cursor.getString(nameIndex)
            }
        }
        return null
    }

    private fun extractPlainTextFromRtf(rtf: String): String {
        if (!rtf.trimStart().startsWith("{\\rtf")) {
            return rtf
        }
        val sb = StringBuilder()
        var i = 0
        val n = rtf.length
        var braceDepth = 0

        while (i < n) {
            when (val ch = rtf[i]) {
                '{' -> {
                    braceDepth++
                    i++
                }
                '}' -> {
                    if (braceDepth > 0) braceDepth--
                    i++
                }
                '\\' -> {
                    i++
                    if (i >= n) break
                    val next = rtf[i]
                    if (next == '\\' || next == '{' || next == '}') {
                        sb.append(next)
                        i++
                    } else if (next == '\n' || next == '\r') {
                        sb.append('\n')
                        i++
                    } else if (next == '\'') {
                        if (i + 2 < n) {
                            val hex = rtf.substring(i + 1, i + 3)
                            val code = hex.toIntOrNull(16)
                            if (code != null) {
                                sb.append(code.toChar())
                            }
                            i += 3
                        } else {
                            i = n
                        }
                    } else {
                        val wordStart = i
                        while (i < n && rtf[i].isLetter()) {
                            i++
                        }
                        val word = rtf.substring(wordStart, i)
                        var sign = 1
                        if (i < n && rtf[i] == '-') {
                            sign = -1
                            i++
                        }
                        val numStart = i
                        while (i < n && rtf[i].isDigit()) {
                            i++
                        }
                        val numVal = rtf.substring(numStart, i).toIntOrNull()?.times(sign)
                        if (i < n && rtf[i] == ' ') {
                            i++
                        }
                        when (word) {
                            "par", "line" -> sb.append('\n')
                            "tab" -> sb.append('\t')
                            "u" -> {
                                if (numVal != null) {
                                    sb.append(numVal.toChar())
                                }
                                if (i < n && rtf[i] != '\\' && rtf[i] != '{' && rtf[i] != '}') {
                                    i++
                                }
                            }
                        }
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    sb.append(ch)
                    i++
                }
            }
        }
        return sb.toString().trim()
    }
}
