package com.example.booking_app.core.location

import com.example.booking_app.core.catalog.District
import java.text.Normalizer
import java.util.Locale

internal sealed interface DistrictComparison {
    data class Match(val name: String) : DistrictComparison
    data class Mismatch(val selected: String, val mapped: String) : DistrictComparison
    data class Unavailable(val mapped: String? = null) : DistrictComparison
}

internal fun compareDistrict(selectedId: String, catalogue: List<District>, names: List<String>): DistrictComparison {
    val selected = catalogue.firstOrNull { it.id == selectedId }
        ?: return DistrictComparison.Unavailable()
    val normalized = names.map(::districtName).filter { it.isNotEmpty() }.toSet()
    val mapped = catalogue.filter { district ->
        (district.aliases + district.name + district.id).any { districtName(it) in normalized }
    }.singleOrNull() ?: return DistrictComparison.Unavailable(names.firstOrNull())
    return if (mapped.id == selected.id) DistrictComparison.Match(selected.name)
    else DistrictComparison.Mismatch(selected.name, mapped.name)
}

private val combiningMarks = Regex("\\p{M}+")
private val punctuation = Regex("[^a-z0-9]+")
private val areaPrefix = Regex("^(quan|huyen|district|county|thi xa|thanh pho|tp) ")
private val numericDistrict = Regex("^q ?0*([1-9][0-9]*)$")

private fun districtName(raw: String): String {
    val name = Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(combiningMarks, "")
        .replace('đ', 'd')
        .replace(punctuation, " ")
        .trim()
        .replace(areaPrefix, "")
        .removeSuffix(" district")
    val number = numericDistrict.matchEntire(name)?.groupValues?.get(1) ?: name
    return if (number.all { it in '0'..'9' }) number.trimStart('0') else number
}
