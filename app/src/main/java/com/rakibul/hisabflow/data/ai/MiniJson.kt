package com.rakibul.hisabflow.data.ai

/**
 * Tiny JSON parser — just enough to read model lists and chat replies.
 * No new dependency: the app has no JSON library and the task forbids
 * adding one. Supports objects, arrays, strings (with escapes incl. \u),
 * numbers, booleans and null. Throws [JsonParseException] on bad input.
 */
object MiniJson {

    class JsonParseException(message: String) : Exception(message)

    sealed class Value {
        data class Obj(val map: Map<String, Value>) : Value() {
            fun str(key: String): String? = (map[key] as? Str)?.v
            fun obj(key: String): Obj? = map[key] as? Obj
            fun arr(key: String): Arr? = map[key] as? Arr
        }
        data class Arr(val items: List<Value>) : Value()
        data class Str(val v: String) : Value()
        data class Num(val raw: String) : Value()
        data class Bool(val v: Boolean) : Value()
        object Null : Value()
    }

    fun parse(text: String): Value {
        val p = Parser(text)
        val v = p.value()
        p.skipWs()
        if (!p.atEnd()) throw JsonParseException("Trailing content after JSON value")
        return v
    }

    /** Extracts the first JSON object/array substring from model reply text. */
    fun extractJson(text: String): String? {
        val startObj = text.indexOf('{')
        val startArr = text.indexOf('[')
        val start = when {
            startObj < 0 -> startArr
            startArr < 0 -> startObj
            else -> minOf(startObj, startArr)
        }
        if (start < 0) return null
        val open = text[start]
        val close = if (open == '{') '}' else ']'
        var depth = 0
        var inStr = false
        var esc = false
        for (i in start until text.length) {
            val c = text[i]
            if (inStr) {
                if (esc) esc = false else if (c == '\\') esc = true else if (c == '"') inStr = false
            } else {
                when (c) {
                    '"' -> inStr = true
                    open -> depth++
                    close -> {
                        depth--
                        if (depth == 0) return text.substring(start, i + 1)
                    }
                }
            }
        }
        return null
    }

    private class Parser(private val s: String) {
        private var i = 0
        fun atEnd(): Boolean = i >= s.length
        fun skipWs() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        fun value(): Value {
            skipWs()
            if (atEnd()) throw JsonParseException("Unexpected end of input")
            return when (s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> Value.Str(string())
                't' -> { expect("true"); Value.Bool(true) }
                'f' -> { expect("false"); Value.Bool(false) }
                'n' -> { expect("null"); Value.Null }
                else -> num()
            }
        }

        private fun expect(word: String) {
            if (!s.startsWith(word, i)) throw JsonParseException("Expected $word at $i")
            i += word.length
        }

        private fun obj(): Value.Obj {
            i++ // {
            val map = LinkedHashMap<String, Value>()
            skipWs()
            if (!atEnd() && s[i] == '}') { i++; return Value.Obj(map) }
            while (true) {
                skipWs()
                if (atEnd() || s[i] != '"') throw JsonParseException("Expected object key at $i")
                val key = string()
                skipWs()
                if (atEnd() || s[i] != ':') throw JsonParseException("Expected ':' at $i")
                i++
                map[key] = value()
                skipWs()
                if (atEnd()) throw JsonParseException("Unterminated object")
                when (s[i]) {
                    ',' -> { i++; continue }
                    '}' -> { i++; return Value.Obj(map) }
                    else -> throw JsonParseException("Expected ',' or '}' at $i")
                }
            }
        }

        private fun arr(): Value.Arr {
            i++ // [
            val items = mutableListOf<Value>()
            skipWs()
            if (!atEnd() && s[i] == ']') { i++; return Value.Arr(items) }
            while (true) {
                items += value()
                skipWs()
                if (atEnd()) throw JsonParseException("Unterminated array")
                when (s[i]) {
                    ',' -> { i++; continue }
                    ']' -> { i++; return Value.Arr(items) }
                    else -> throw JsonParseException("Expected ',' or ']' at $i")
                }
            }
        }

        private fun string(): String {
            // s[i] == '"'
            i++
            val sb = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) break
                        when (val e = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = s.substring(i, minOf(i + 4, s.length))
                                i += hex.length
                                val code = hex.toIntOrNull(16)
                                if (code != null) sb.append(String(Character.toChars(code)))
                                else sb.append('?')
                            }
                            else -> sb.append(e)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw JsonParseException("Unterminated string")
        }

        private fun num(): Value.Num {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "-+.eE")) i++
            if (start == i) throw JsonParseException("Expected value at $i")
            return Value.Num(s.substring(start, i))
        }
    }
}
