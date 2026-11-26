package com.example.core.phone

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.util.Locale

data class CountryOption(
    val isoCode: String,
    val name: String,
    val callingCode: String,
    val flagEmoji: String,
    val exampleNational: String
)

data class PhoneValidationResult(
    val isValid: Boolean,
    val e164: String = "",
    val internationalFormatted: String = "",
    val detectedRegionIso: String = "",
    val errorMessage: String? = null
)

object InternationalPhoneHelper {
    private val phoneUtil: PhoneNumberUtil by lazy { PhoneNumberUtil.getInstance() }

    private val cachedCountries: List<CountryOption> by lazy {
        val displayLocale = Locale.ENGLISH
        phoneUtil.supportedRegions
            .asSequence()
            .filter { iso -> iso.length == 2 && iso.all { it.isLetter() } }
            .mapNotNull { iso ->
                val dialCodeInt = phoneUtil.getCountryCodeForRegion(iso)
                if (dialCodeInt <= 0) return@mapNotNull null
                val name = Locale("", iso).getDisplayCountry(displayLocale).trim()
                if (name.isBlank() || name.equals(iso, ignoreCase = true)) return@mapNotNull null
                val example = runCatching {
                    val sample = phoneUtil.getExampleNumberForType(
                        iso,
                        PhoneNumberUtil.PhoneNumberType.MOBILE
                    ) ?: phoneUtil.getExampleNumber(iso)
                    if (sample != null) {
                        phoneUtil.format(sample, PhoneNumberUtil.PhoneNumberFormat.NATIONAL)
                    } else {
                        ""
                    }
                }.getOrDefault("")
                CountryOption(
                    isoCode = iso.uppercase(Locale.US),
                    name = name,
                    callingCode = "+$dialCodeInt",
                    flagEmoji = isoToFlagEmoji(iso),
                    exampleNational = example
                )
            }
            .sortedBy { it.name.lowercase(Locale.US) }
            .toList()
    }

    fun getAllCountries(): List<CountryOption> = cachedCountries

    fun findByIso(isoCode: String): CountryOption {
        val clean = isoCode.trim().uppercase(Locale.US)
        return cachedCountries.firstOrNull { it.isoCode == clean }
            ?: cachedCountries.firstOrNull { it.isoCode == "IN" }
            ?: CountryOption("IN", "India", "+91", "\uD83C\uDDEE\uD83C\uDDF3", "98765 43210")
    }

    fun searchCountries(query: String): List<CountryOption> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return cachedCountries
        val lower = trimmed.lowercase(Locale.US)
        val digitsOnly = trimmed.removePrefix("+")
        return cachedCountries.filter { country ->
            country.name.lowercase(Locale.US).contains(lower) ||
                country.isoCode.lowercase(Locale.US).contains(lower) ||
                country.callingCode.contains(trimmed) ||
                (digitsOnly.isNotEmpty() && country.callingCode.removePrefix("+").startsWith(digitsOnly))
        }
    }

    /**
     * Validate and format any international phone number using Google's libphonenumber.
     * Supports both national entry (using selectedCountryIso) and direct '+...' E.164 entry.
     */
    fun validateAndFormat(rawInput: String, selectedCountryIso: String): PhoneValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            return PhoneValidationResult(
                isValid = false,
                errorMessage = "Please enter your mobile phone number."
            )
        }
        val region = if (trimmed.startsWith("+")) null else selectedCountryIso.uppercase(Locale.US)
        return try {
            val parsed = phoneUtil.parse(trimmed, region)
            val possible = phoneUtil.isPossibleNumber(parsed)
            val valid = phoneUtil.isValidNumber(parsed)
            if (!possible || !valid) {
                PhoneValidationResult(
                    isValid = false,
                    errorMessage = "Please check the digits — this number is not valid for the selected country."
                )
            } else {
                val e164 = phoneUtil.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164)
                val intl = phoneUtil.format(parsed, PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL)
                val detected = phoneUtil.getRegionCodeForNumber(parsed) ?: selectedCountryIso.uppercase(Locale.US)
                PhoneValidationResult(
                    isValid = true,
                    e164 = e164,
                    internationalFormatted = intl,
                    detectedRegionIso = detected
                )
            }
        } catch (e: NumberParseException) {
            val message = when (e.errorType) {
                NumberParseException.ErrorType.INVALID_COUNTRY_CODE ->
                    "Unrecognized country calling code. Please choose your country from the list."
                NumberParseException.ErrorType.TOO_SHORT_NSN,
                NumberParseException.ErrorType.TOO_SHORT_AFTER_IDD ->
                    "Phone number is too short. Please enter all digits."
                NumberParseException.ErrorType.TOO_LONG ->
                    "Phone number has too many digits. Please check and try again."
                else ->
                    "Please enter a valid international mobile number."
            }
            PhoneValidationResult(isValid = false, errorMessage = message)
        }
    }

    private fun isoToFlagEmoji(isoCode: String): String {
        val upper = isoCode.uppercase(Locale.US)
        if (upper.length != 2) return "\uD83C\uDF10"
        val first = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}
