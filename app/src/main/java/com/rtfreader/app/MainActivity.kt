package com.rtfreader.app

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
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

        binding.tvRtfContent.text = parseRtfSpannable(rawText)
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

    private data class FormatState(
        var colorIndex: Int = 0,
        var bold: Boolean = false,
        var italic: Boolean = false
    ) {
        fun copyState() = FormatState(colorIndex, bold, italic)
    }

    private fun parseColorTable(rtf: String): List<Int?> {
        val startIdx = rtf.indexOf("{\\colortbl")
        if (startIdx == -1) return emptyList()

        var depth = 0
        var endIdx = -1
        for (idx in startIdx until rtf.length) {
            when (rtf[idx]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        endIdx = idx
                        break
                    }
                }
            }
        }
        if (endIdx == -1) return emptyList()

        val tableBody = rtf.substring(startIdx + "{\\colortbl".length, endIdx)
        val entries = tableBody.split(';')
        val colors = mutableListOf<Int?>()

        val redRegex = Regex("""\\red(\d+)""")
        val greenRegex = Regex("""\\green(\d+)""")
        val blueRegex = Regex("""\\blue(\d+)""")

        for (entry in entries) {
            val r = redRegex.find(entry)?.groupValues?.get(1)?.toIntOrNull()
            val g = greenRegex.find(entry)?.groupValues?.get(1)?.toIntOrNull()
            val b = blueRegex.find(entry)?.groupValues?.get(1)?.toIntOrNull()
            if (r != null && g != null && b != null) {
                colors.add(
                    Color.rgb(
                        r.coerceIn(0, 255),
                        g.coerceIn(0, 255),
                        b.coerceIn(0, 255)
                    )
                )
            } else {
                colors.add(null)
            }
        }
        return colors
    }

    private fun parseRtfSpannable(rtf: String): CharSequence {
        if (!rtf.trimStart().startsWith("{\\rtf")) {
            return rtf
        }

        val colorTable = parseColorTable(rtf)
        val out = SpannableStringBuilder()
        val stack = ArrayDeque<FormatState>()
        var current = FormatState()

        var activeColorStart: Int? = null
        var activeColorValue: Int? = null

        var activeBoldStart: Int? = null
        var activeItalicStart: Int? = null

        fun applyColorSpanIfNeeded() {
            val start = activeColorStart
            val color = activeColorValue
            if (start != null && color != null && out.length > start) {
                out.setSpan(
                    ForegroundColorSpan(color),
                    start,
                    out.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            activeColorStart = null
            activeColorValue = null
        }

        fun applyBoldSpanIfNeeded() {
            val start = activeBoldStart
            if (start != null && out.length > start) {
                out.setSpan(
                    StyleSpan(Typeface.BOLD),
                    start,
                    out.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            activeBoldStart = null
        }

        fun applyItalicSpanIfNeeded() {
            val start = activeItalicStart
            if (start != null && out.length > start) {
                out.setSpan(
                    StyleSpan(Typeface.ITALIC),
                    start,
                    out.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            activeItalicStart = null
        }

        fun syncSpansToCurrentState() {
            val newColor = if (current.colorIndex in colorTable.indices) {
                colorTable[current.colorIndex]
            } else {
                null
            }
            if (newColor != activeColorValue) {
                applyColorSpanIfNeeded()
                if (newColor != null) {
                    activeColorStart = out.length
                    activeColorValue = newColor
                }
            }

            if (current.bold && activeBoldStart == null) {
                activeBoldStart = out.length
            } else if (!current.bold && activeBoldStart != null) {
                applyBoldSpanIfNeeded()
            }

            if (current.italic && activeItalicStart == null) {
                activeItalicStart = out.length
            } else if (!current.italic && activeItalicStart != null) {
                applyItalicSpanIfNeeded()
            }
        }

        var i = 0
        val n = rtf.length
        var skipGroupDepth = 0

        while (i < n) {
            when (val ch = rtf[i]) {
                '{' -> {
                    if (skipGroupDepth > 0) {
                        skipGroupDepth++
                        i++
                        continue
                    }
                    // Lewati grup header/non-teks seperti {\colortbl...}, {\fonttbl...}, {\stylesheet...}, {\info...}
                    val lookahead = rtf.substring(i, minOf(n, i + 15))
                    if (
                        lookahead.startsWith("{\\colortbl") ||
                        lookahead.startsWith("{\\fonttbl") ||
                        lookahead.startsWith("{\\stylesheet") ||
                        lookahead.startsWith("{\\info")
                    ) {
                        skipGroupDepth = 1
                        i++
                        continue
                    }
                    stack.addLast(current.copyState())
                    i++
                }

                '}' -> {
                    if (skipGroupDepth > 0) {
                        skipGroupDepth--
                        i++
                        continue
                    }
                    if (stack.isNotEmpty()) {
                        current = stack.removeLast()
                        syncSpansToCurrentState()
                    }
                    i++
                }

                '\\' -> {
                    i++
                    if (i >= n) break
                    if (skipGroupDepth > 0) {
                        i++
                        continue
                    }
                    val next = rtf[i]
                    if (next == '\\' || next == '{' || next == '}') {
                        out.append(next)
                        i++
                    } else if (next == '\n' || next == '\r') {
                        out.append('\n')
                        i++
                    } else if (next == '\'') {
                        if (i + 2 < n) {
                            val hex = rtf.substring(i + 1, i + 3)
                            val code = hex.toIntOrNull(16)
                            if (code != null) {
                                out.append(code.toChar())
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
                            "par", "line" -> out.append('\n')
                            "tab" -> out.append('\t')
                            "cf" -> {
                                current.colorIndex = numVal ?: 0
                                syncSpansToCurrentState()
                            }
                            "b" -> {
                                current.bold = (numVal == null || numVal != 0)
                                syncSpansToCurrentState()
                            }
                            "i" -> {
                                current.italic = (numVal == null || numVal != 0)
                                syncSpansToCurrentState()
                            }
                            "plain" -> {
                                current = FormatState()
                                syncSpansToCurrentState()
                            }
                            "u" -> {
                                if (numVal != null) {
                                    out.append(numVal.toChar())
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
                    if (skipGroupDepth == 0) {
                        out.append(ch)
                    }
                    i++
                }
            }
        }

        applyColorSpanIfNeeded()
        applyBoldSpanIfNeeded()
        applyItalicSpanIfNeeded()

        return SpannableStringBuilder(out.toString().trimEnd().let { trimmed ->
            // Potong span jika ada spasi/enter berlebih di akhir
            val startTrim = out.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            val endTrim = (out.indexOfLast { !it.isWhitespace() } + 1).coerceAtLeast(startTrim)
            out.subSequence(startTrim, endTrim)
        })
    }
}
