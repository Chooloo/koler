package com.chooloo.www.chooloolib.domain.model

import java.text.Normalizer

data class Contact(
    val id: Long,
    val name: String?,
    val photoUri: String? = null,
    val number: String? = null,
    val isFavorite: Boolean = false,
    val otherNumbers: List<String> = emptyList(),
) {
    fun matches(text: String): Boolean {
        if (text.isBlank()) return true
        val words = fold(text).split(WHITESPACE).filter { it.any(Char::isLetterOrDigit) }
        val foldedName = fold(name.orEmpty())
        val isNameMatch = words.isNotEmpty() && words.all { it in foldedName }
        if (isNameMatch || text.any(Char::isLetter)) return isNameMatch
        val digits = text.filter(Char::isDigit)
        return digits.isNotEmpty() && numberDigits().any { digits in it }
    }

    internal fun numberDigits(): List<String> =
        (listOfNotNull(number) + otherNumbers).map { it.filter(Char::isDigit) }

    internal companion object {
        private val COMBINING_MARKS = Regex("\\p{Mn}+")
        private const val GREEK_FINAL_SIGMA = 'ς'
        private const val GREEK_SIGMA = 'σ'
        private val WHITESPACE = Regex("[\\s\\p{Z}]+")

        fun fold(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(COMBINING_MARKS, "")
            .lowercase()
            .replace(GREEK_FINAL_SIGMA, GREEK_SIGMA)
    }
}
