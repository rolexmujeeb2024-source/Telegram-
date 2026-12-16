package com.example.data

import com.example.i18n.AppLanguage

data class CountryOption(
    val isoCode: String,
    val flag: String,
    val dialCode: String,
    val nameEn: String,
    val nameFa: String,
    val namePs: String,
    val sampleHint: String = "70 123 4567",
) {
    fun localizedName(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> nameEn
        AppLanguage.DARI -> nameFa
        AppLanguage.PASHTO -> namePs
    }
}

object CountryCatalog {
    val defaultCountry: CountryOption = CountryOption(
        isoCode = "AF",
        flag = "🇦🇫",
        dialCode = "+93",
        nameEn = "Afghanistan",
        nameFa = "افغانستان",
        namePs = "افغانستان",
        sampleHint = "70 123 4567",
    )

    val all: List<CountryOption> = listOf(
        defaultCountry,
        CountryOption("IR", "🇮🇷", "+98", "Iran", "ایران", "ایران", "912 345 6789"),
        CountryOption("PK", "🇵🇰", "+92", "Pakistan", "پاکستان", "پاکستان", "301 234 5678"),
        CountryOption("AE", "🇦🇪", "+971", "United Arab Emirates", "امارات متحده عربی", "متحده عربي امارات", "50 123 4567"),
        CountryOption("TR", "🇹🇷", "+90", "Turkey", "ترکیه", "ترکیه", "532 123 4567"),
        CountryOption("TJ", "🇹🇯", "+992", "Tajikistan", "تاجیکستان", "تاجیکستان", "91 123 4567"),
        CountryOption("UZ", "🇺🇿", "+998", "Uzbekistan", "ازبکستان", "ازبکستان", "90 123 4567"),
        CountryOption("SA", "🇸🇦", "+966", "Saudi Arabia", "عربستان سعودی", "سعودي عربستان", "50 123 4567"),
        CountryOption("QA", "🇶🇦", "+974", "Qatar", "قطر", "قطر", "5512 3456"),
        CountryOption("DE", "🇩🇪", "+49", "Germany", "آلمان", "جرمني", "151 2345 6789"),
        CountryOption("GB", "🇬🇧", "+44", "United Kingdom", "بریتانیا", "برتانیا", "7400 123456"),
        CountryOption("US", "🇺🇸", "+1", "United States", "ایالات متحده", "متحده ایالات", "202 555 0148"),
        CountryOption("CA", "🇨🇦", "+1", "Canada", "کانادا", "کاناډا", "416 555 0198"),
        CountryOption("AU", "🇦🇺", "+61", "Australia", "استرالیا", "آسټرالیا", "412 345 678"),
        CountryOption("FR", "🇫🇷", "+33", "France", "فرانسه", "فرانسه", "6 12 34 56 78"),
        CountryOption("NL", "🇳🇱", "+31", "Netherlands", "هالند", "هالینډ", "6 12345678"),
        CountryOption("SE", "🇸🇪", "+46", "Sweden", "سویدن", "سویډن", "70 123 45 67"),
        CountryOption("NO", "🇳🇴", "+47", "Norway", "ناروی", "ناروې", "412 34 567"),
        CountryOption("AT", "🇦🇹", "+43", "Austria", "اتریش", "اتریش", "664 123456"),
        CountryOption("CH", "🇨🇭", "+41", "Switzerland", "سویس", "سویس", "78 123 45 67"),
        CountryOption("IT", "🇮🇹", "+39", "Italy", "ایتالیا", "ایټالیا", "312 345 6789"),
        CountryOption("ES", "🇪🇸", "+34", "Spain", "اسپانیا", "هسپانیه", "612 34 56 78"),
        CountryOption("RU", "🇷🇺", "+7", "Russia", "روسیه", "روسیه", "912 345 67 89"),
        CountryOption("KZ", "🇰🇿", "+7", "Kazakhstan", "قزاقستان", "قزاقستان", "701 234 56 78"),
        CountryOption("IN", "🇮🇳", "+91", "India", "هند", "هند", "98765 43210"),
        CountryOption("CN", "🇨🇳", "+86", "China", "چین", "چین", "131 2345 6789"),
        CountryOption("JP", "🇯🇵", "+81", "Japan", "جاپان", "جاپان", "90 1234 5678"),
        CountryOption("KR", "🇰🇷", "+82", "South Korea", "کوریای جنوبی", "سویلي کوریا", "10 1234 5678"),
        CountryOption("MY", "🇲🇾", "+60", "Malaysia", "مالیزیا", "مالیزیا", "12 345 6789"),
        CountryOption("ID", "🇮🇩", "+62", "Indonesia", "اندونیزیا", "اندونیزیا", "812 3456 7890"),
        CountryOption("EG", "🇪🇬", "+20", "Egypt", "مصر", "مصر", "100 123 4567"),
        CountryOption("IQ", "🇮🇶", "+964", "Iraq", "عراق", "عراق", "770 123 4567"),
        CountryOption("KW", "🇰🇼", "+965", "Kuwait", "کویت", "کوېټ", "5012 3456"),
        CountryOption("OM", "🇴🇲", "+968", "Oman", "عمان", "عمان", "9123 4567"),
        CountryOption("BH", "🇧🇭", "+973", "Bahrain", "بحرین", "بحرین", "3600 1234"),
        CountryOption("JO", "🇯🇴", "+962", "Jordan", "اردن", "اردن", "7 9012 3456"),
        CountryOption("AZ", "🇦🇿", "+994", "Azerbaijan", "آذربایجان", "آذربایجان", "40 123 45 67"),
        CountryOption("KG", "🇰🇬", "+996", "Kyrgyzstan", "قرغیزستان", "قرغیزستان", "700 123 456"),
        CountryOption("TM", "🇹🇲", "+993", "Turkmenistan", "ترکمنستان", "ترکمنستان", "65 123456"),
        CountryOption("UA", "🇺🇦", "+380", "Ukraine", "اوکراین", "اوکراین", "50 123 4567"),
        CountryOption("PL", "🇵🇱", "+48", "Poland", "پولند", "پولنډ", "512 345 678"),
        CountryOption("BR", "🇧🇷", "+55", "Brazil", "برازیل", "برازیل", "11 91234 5678"),
        CountryOption("MX", "🇲🇽", "+52", "Mexico", "مکسیکو", "مکسیکو", "55 1234 5678"),
        CountryOption("ZA", "🇿🇦", "+27", "South Africa", "افریقای جنوبی", "سویلي افریقا", "71 123 4567"),
        CountryOption("NG", "🇳🇬", "+234", "Nigeria", "نایجیریا", "نایجیریا", "802 123 4567"),
        CountryOption("NZ", "🇳🇿", "+64", "New Zealand", "نیوزیلند", "نیوزیلنډ", "21 123 4567"),
        CountryOption("SG", "🇸🇬", "+65", "Singapore", "سنگاپور", "سنګاپور", "8123 4567"),
    )

    fun filter(query: String): List<CountryOption> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all
        return all.filter { country ->
            country.nameEn.lowercase().contains(q) ||
                country.nameFa.contains(q) ||
                country.namePs.contains(q) ||
                country.dialCode.contains(q) ||
                country.isoCode.lowercase().contains(q)
        }
    }
}
