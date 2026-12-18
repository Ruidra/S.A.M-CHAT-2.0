package com.example.domain.phone

import java.security.MessageDigest

data class CountryCodeOption(
    val code: String,
    val label: String,
)

val SUPPORTED_COUNTRY_CODES = listOf(
    CountryCodeOption("+880", "BD (+880)"),
    CountryCodeOption("+1", "US/CA (+1)"),
    CountryCodeOption("+44", "UK (+44)"),
    CountryCodeOption("+91", "IN (+91)"),
    CountryCodeOption("+971", "UAE (+971)"),
    CountryCodeOption("+966", "SA (+966)"),
    CountryCodeOption("+60", "MY (+60)"),
    CountryCodeOption("+65", "SG (+65)"),
)

sealed interface PhoneNormalizationResult {
    data class Valid(val e164: String) : PhoneNormalizationResult
    data class Invalid(val reason: String) : PhoneNormalizationResult
}

object PhoneNumberUtils {
    private val E164_REGEX = Regex("^\\+[1-9]\\d{6,14}$")
    private val BD_E164_REGEX = Regex("^\\+8801[3-9]\\d{8}$")

    fun normalizeToE164(
        rawInput: String,
        defaultCountryCode: String = "+880",
    ): PhoneNormalizationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return PhoneNormalizationResult.Invalid("Enter a phone number.")
        }

        val cleaned = buildString {
            trimmed.forEachIndexed { index, ch ->
                when {
                    ch == '+' && index == 0 -> append('+')
                    ch.isDigit() -> append(ch)
                }
            }
        }

        if (cleaned.isEmpty() || cleaned == "+") {
            return PhoneNormalizationResult.Invalid("Phone number must contain digits.")
        }

        val candidate = when {
            cleaned.startsWith("+") -> normalizeInternationalPrefix(cleaned)
            cleaned.startsWith("00") && cleaned.length > 2 ->
                normalizeInternationalPrefix("+" + cleaned.substring(2))
            defaultCountryCode == "+880" -> normalizeBangladeshLocal(cleaned)
            else -> {
                val cc = defaultCountryCode.trim().let { if (it.startsWith("+")) it else "+$it" }
                val local = cleaned.trimStart('0')
                normalizeInternationalPrefix("$cc$local")
            }
        }

        if (!E164_REGEX.matches(candidate)) {
            return PhoneNormalizationResult.Invalid(
                "Invalid phone number format. Use E.164 format (e.g. +8801712345678)."
            )
        }

        if (candidate.startsWith("+880") && !BD_E164_REGEX.matches(candidate)) {
            return PhoneNormalizationResult.Invalid(
                "Invalid Bangladesh number. Expected +8801XXXXXXXXX (10 digits after +880)."
            )
        }

        return PhoneNormalizationResult.Valid(candidate)
    }

    private fun normalizeInternationalPrefix(rawPlus: String): String {
        val digits = rawPlus.removePrefix("+")
        return if (digits.startsWith("88001") && digits.length == 14) {
            // Handle common user input +880 01XXXXXXXXX -> +8801XXXXXXXXX
            "+880" + digits.substring(4)
        } else {
            "+$digits"
        }
    }

    private fun normalizeBangladeshLocal(digitsOnly: String): String {
        return when {
            digitsOnly.startsWith("88001") && digitsOnly.length == 14 ->
                "+880" + digitsOnly.substring(4)
            digitsOnly.startsWith("880") -> "+$digitsOnly"
            digitsOnly.startsWith("01") -> "+880" + digitsOnly.substring(1)
            digitsOnly.startsWith("1") && digitsOnly.length == 10 -> "+880$digitsOnly"
            else -> "+880${digitsOnly.trimStart('0')}"
        }
    }

    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
