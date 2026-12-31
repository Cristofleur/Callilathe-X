package com.example.domain.typeatelier

import java.text.BreakIterator
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** Occurrences, not characters: the two O's in MOON are independently editable. */
data class AlchemyLetter(
  val text: String,
  val width: Float = 1f,
  val height: Float = 1f,
  val rotation: Float = 0f,
  val skew: Float = 0f,
  val x: Float = 0f,
  val y: Float = 0f,
  val mirrored: Boolean = false,
) {
  fun normalized() = copy(
    width = width.safe(0.2f, 3f, 1f),
    height = height.safe(0.2f, 3f, 1f),
    rotation = rotation.safe(-180f, 180f, 0f),
    skew = skew.safe(-45f, 45f, 0f),
    x = x.safe(-300f, 300f, 0f),
    y = y.safe(-200f, 200f, 0f),
  )
}

private fun Float.safe(min: Float, max: Float, fallback: Float): Float =
  if (isFinite()) coerceIn(min, max) else fallback

data class AlchemyDraft(val letters: List<AlchemyLetter>, val fontSha: String? = null) {
  val text: String get() = letters.joinToString("") { it.text }

  fun edit(index: Int, transform: (AlchemyLetter) -> AlchemyLetter): AlchemyDraft =
    if (index !in letters.indices) this else copy(letters = letters.mapIndexed { i, letter ->
      if (i == index) transform(letter).copy(text = letter.text).normalized() else letter
    })

  fun duplicate(index: Int): AlchemyDraft =
    if (index !in letters.indices || letters.size >= MAX_LETTERS) this else
      copy(letters = letters.toMutableList().apply { add(index + 1, letters[index]) })

  fun remove(index: Int): AlchemyDraft =
    if (index !in letters.indices || letters.size <= 1) this else
      copy(letters = letters.filterIndexed { i, _ -> i != index })

  companion object {
    const val MAX_LETTERS = 48
    const val MAX_INPUT = 256

    fun fromText(text: String, fontSha: String? = null): AlchemyDraft {
      val singleLine = text.replace(Regex("[\\r\\n\\t]"), " ")
      val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
      iterator.setText(singleLine)
      val entries = mutableListOf<AlchemyLetter>()
      var start = iterator.first()
      var end = iterator.next()
      while (end != BreakIterator.DONE && entries.size < MAX_LETTERS && end <= MAX_INPUT) {
        entries.add(AlchemyLetter(singleLine.substring(start, end)))
        start = end
        end = iterator.next()
      }
      return AlchemyDraft(entries, fontSha)
    }
  }
}

/** Immutable, bounded undo; a complete gesture is committed as one operation. */
data class AlchemyHistory(
  val current: AlchemyDraft,
  val past: List<AlchemyDraft> = emptyList(),
  val future: List<AlchemyDraft> = emptyList(),
) {
  fun commit(next: AlchemyDraft): AlchemyHistory =
    if (next == current) this else AlchemyHistory(next, (past + current).takeLast(40))
  fun undo(): AlchemyHistory =
    if (past.isEmpty()) this else AlchemyHistory(past.last(), past.dropLast(1), listOf(current) + future)
  fun redo(): AlchemyHistory =
    if (future.isEmpty()) this else AlchemyHistory(future.first(), (past + current).takeLast(40), future.drop(1))
}

/** Isolated draft persistence; never touches existing font studies or document schemas. */
object AlchemyDraftCodec {
  fun encode(draft: AlchemyDraft): String = JSONObject().apply {
    put("version", 1)
    put("font", draft.fontSha ?: JSONObject.NULL)
    put("letters", JSONArray().apply {
      draft.letters.forEach { l ->
        put(JSONObject().apply {
          put("text", l.text)
          put("width", l.width.toDouble()); put("height", l.height.toDouble())
          put("rotation", l.rotation.toDouble()); put("skew", l.skew.toDouble())
          put("x", l.x.toDouble()); put("y", l.y.toDouble()); put("mirror", l.mirrored)
        })
      }
    })
  }.toString()

  fun decode(raw: String): AlchemyDraft? = runCatching {
    val root = JSONObject(raw)
    require(root.getInt("version") == 1)
    val array = root.getJSONArray("letters")
    require(array.length() in 1..AlchemyDraft.MAX_LETTERS)
    val letters = (0 until array.length()).map { i ->
      val o = array.getJSONObject(i)
      val text = o.getString("text")
      require(text.isNotEmpty() && text.length <= AlchemyDraft.MAX_INPUT)
      AlchemyLetter(
        text, o.optDouble("width", 1.0).toFloat(), o.optDouble("height", 1.0).toFloat(),
        o.optDouble("rotation", 0.0).toFloat(), o.optDouble("skew", 0.0).toFloat(),
        o.optDouble("x", 0.0).toFloat(), o.optDouble("y", 0.0).toFloat(),
        o.optBoolean("mirror", false),
      ).normalized()
    }
    AlchemyDraft(letters, if (root.isNull("font")) null else root.getString("font"))
  }.getOrNull()
}
