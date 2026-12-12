package org.soberania.app.transport

/** User-provided metadata only. Country is a label, not a geolocation guarantee.
 * No embedded provider, server, credentials, or implicit connection.
 */
data class ExitLocation(val id: String, val countryCode: String, val label: String) {
    init {
        require(id.matches(Regex("[A-Za-z0-9_-]{1,64}")))
        require(countryCode.matches(Regex("[A-Z]{2}")))
        require(label.isNotBlank() && label.length <= 80 && label.none { it.isISOControl() })
    }
}

class ExitCatalog(locations: List<ExitLocation>) {
    private val entries = locations.toList()
    init { require(entries.map { it.id }.distinct().size == entries.size) }
    fun countries(): List<String> = entries.map { it.countryCode }.distinct().sorted()
    fun inCountry(countryCode: String): List<ExitLocation> = entries.filter { it.countryCode == countryCode }
    fun requireSelection(id: String): ExitLocation =
        entries.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Exit profile not configured")
}
