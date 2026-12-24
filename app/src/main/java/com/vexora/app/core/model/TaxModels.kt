package com.vexora.app.core.model

/**
 * Global tax dataset + tax rules (v1.4.0) - pure logic, unit-tested.
 *
 * Standard-rate suggestions for 100+ countries so a new company starts with
 * the right tax name (VAT / GST / SST / Sales Tax) and rate for its country.
 * These are suggestions only, never a legal guarantee: the rate is always
 * editable in Settings, and item tax rates can differ (e.g. India 5/18/40%).
 * Countries with no general consumption tax, or a complex system (Brazil,
 * USA state sales tax), default to 0 and stay fully editable.
 */
data class CountryTax(val taxName: String, val standardRate: Double)

object TaxLogic {

    private fun vat(rate: Double) = CountryTax("VAT", rate)
    private fun gst(rate: Double) = CountryTax("GST", rate)
    private fun tax(rate: Double) = CountryTax("Tax", rate)
    private val none = CountryTax("Tax", 0.0)

    /** Keyed by lowercase English country name (as stored on the tenant). */
    private val DATASET: Map<String, CountryTax> = mapOf(
        // ---- Middle East ----
        "united arab emirates" to vat(5.0), "saudi arabia" to vat(15.0),
        "oman" to vat(5.0), "bahrain" to vat(10.0), "qatar" to none,
        "kuwait" to none, "israel" to vat(18.0), "jordan" to vat(16.0),
        "lebanon" to vat(11.0), "egypt" to vat(14.0), "iraq" to none,
        "iran" to vat(10.0), "yemen" to vat(5.0), "syria" to none,
        // ---- South & Central Asia ----
        "india" to gst(18.0), "pakistan" to gst(18.0), "bangladesh" to vat(15.0),
        "sri lanka" to vat(18.0), "nepal" to vat(13.0), "bhutan" to none,
        "maldives" to gst(8.0), "afghanistan" to tax(10.0),
        "kazakhstan" to vat(12.0), "uzbekistan" to vat(12.0),
        "kyrgyzstan" to vat(12.0), "tajikistan" to vat(14.0),
        "turkmenistan" to vat(15.0), "azerbaijan" to vat(18.0),
        "georgia" to vat(18.0), "armenia" to vat(20.0),
        // ---- East & South-East Asia ----
        "china" to vat(13.0), "japan" to CountryTax("Consumption Tax", 10.0),
        "south korea" to vat(10.0), "north korea" to none,
        "taiwan" to vat(5.0), "hong kong" to none, "mongolia" to vat(10.0),
        "indonesia" to vat(11.0), "malaysia" to CountryTax("SST", 10.0),
        "singapore" to gst(9.0), "thailand" to vat(7.0), "vietnam" to vat(10.0),
        "philippines" to vat(12.0), "myanmar" to tax(5.0), "cambodia" to vat(10.0),
        "laos" to vat(10.0), "brunei" to none, "timor-leste" to tax(10.0),
        // ---- Europe ----
        "united kingdom" to vat(20.0), "ireland" to vat(23.0),
        "france" to vat(20.0), "germany" to vat(19.0), "italy" to vat(22.0),
        "spain" to vat(21.0), "portugal" to vat(23.0), "netherlands" to vat(21.0),
        "belgium" to vat(21.0), "luxembourg" to vat(17.0), "austria" to vat(20.0),
        "switzerland" to vat(8.1), "poland" to vat(23.0), "czechia" to vat(21.0),
        "slovakia" to vat(23.0), "hungary" to vat(27.0), "romania" to vat(21.0),
        "bulgaria" to vat(20.0), "croatia" to vat(25.0), "slovenia" to vat(22.0),
        "greece" to vat(24.0), "cyprus" to vat(19.0), "malta" to vat(18.0),
        "denmark" to vat(25.0), "sweden" to vat(25.0), "norway" to vat(25.0),
        "finland" to vat(25.5), "iceland" to vat(24.0), "estonia" to vat(24.0),
        "latvia" to vat(21.0), "lithuania" to vat(21.0),
        "turkey" to vat(20.0), "russia" to vat(20.0), "ukraine" to vat(20.0),
        "belarus" to vat(20.0), "moldova" to vat(20.0), "serbia" to vat(20.0),
        "bosnia and herzegovina" to vat(17.0), "albania" to vat(20.0),
        "north macedonia" to vat(18.0), "montenegro" to vat(21.0),
        // ---- Africa ----
        "south africa" to vat(15.0), "kenya" to vat(16.0), "nigeria" to vat(7.5),
        "ghana" to vat(15.0), "ethiopia" to vat(15.0), "tanzania" to vat(18.0),
        "uganda" to vat(18.0), "rwanda" to vat(18.0), "zambia" to vat(16.0),
        "zimbabwe" to vat(15.5), "mozambique" to vat(16.0), "angola" to vat(14.0),
        "cameroon" to vat(19.25), "senegal" to vat(18.0),
        "ivory coast" to vat(18.0), "morocco" to vat(20.0), "algeria" to vat(19.0),
        "tunisia" to vat(19.0), "libya" to none, "sudan" to vat(17.0),
        "mauritius" to vat(15.0), "botswana" to vat(14.0), "namibia" to vat(15.0),
        "madagascar" to vat(20.0), "mali" to vat(18.0), "burkina faso" to vat(18.0),
        "niger" to vat(19.0), "chad" to vat(18.0),
        "democratic republic of the congo" to vat(16.0), "gabon" to vat(18.0),
        "congo" to vat(18.0), "malawi" to vat(16.5), "lesotho" to vat(15.0),
        "eswatini" to vat(15.0), "sierra leone" to gst(15.0), "liberia" to gst(10.0),
        // ---- Americas ----
        "united states" to CountryTax("Sales Tax", 0.0), "canada" to gst(5.0),
        "mexico" to vat(16.0), "brazil" to none, "argentina" to vat(21.0),
        "chile" to vat(19.0), "colombia" to vat(19.0), "peru" to vat(18.0),
        "ecuador" to vat(15.0), "venezuela" to vat(16.0), "bolivia" to vat(13.0),
        "paraguay" to vat(10.0), "uruguay" to vat(22.0), "guatemala" to vat(12.0),
        "honduras" to tax(15.0), "el salvador" to vat(13.0),
        "nicaragua" to vat(15.0), "costa rica" to vat(13.0), "panama" to tax(7.0),
        "dominican republic" to tax(18.0), "cuba" to none,
        "jamaica" to CountryTax("GCT", 15.0),
        "trinidad and tobago" to vat(12.5), "bahamas" to vat(10.0),
        "barbados" to vat(17.5), "guyana" to vat(14.0), "belize" to gst(12.5),
        // ---- Oceania ----
        "australia" to gst(10.0), "new zealand" to gst(15.0),
        "fiji" to vat(15.0), "papua new guinea" to gst(10.0),
        "samoa" to vat(15.0), "tonga" to tax(15.0), "vanuatu" to vat(15.0),
        "solomon islands" to gst(10.0)
    )

    /** Common alternate spellings / Locale display names -> dataset key. */
    private val ALIASES: Map<String, String> = mapOf(
        "uae" to "united arab emirates", "emirates" to "united arab emirates",
        "usa" to "united states", "united states of america" to "united states",
        "america" to "united states", "uk" to "united kingdom",
        "great britain" to "united kingdom", "england" to "united kingdom",
        "korea" to "south korea", "republic of korea" to "south korea",
        "korea, south" to "south korea", "korea, north" to "north korea",
        "russian federation" to "russia", "viet nam" to "vietnam",
        "türkiye" to "turkey", "turkiye" to "turkey",
        "iran (islamic republic of)" to "iran",
        "syrian arab republic" to "syria",
        "lao people's democratic republic" to "laos",
        "moldova, republic of" to "moldova",
        "tanzania, united republic of" to "tanzania",
        "venezuela (bolivarian republic of)" to "venezuela",
        "bolivia (plurinational state of)" to "bolivia",
        "czech republic" to "czechia",
        "côte d'ivoire" to "ivory coast", "cote d'ivoire" to "ivory coast",
        "congo, democratic republic of the" to "democratic republic of the congo",
        "hong kong sar" to "hong kong", "hong kong sar china" to "hong kong",
        "taiwan, province of china" to "taiwan",
        "brunei darussalam" to "brunei", "swaziland" to "eswatini",
        "burma" to "myanmar"
    )

    private fun key(country: String): String {
        val normalized = country.trim().lowercase()
        return ALIASES[normalized] ?: normalized
    }

    /** Tax name + standard rate for [country]; unknown -> "Tax", 0%. */
    fun countryTax(country: String): CountryTax =
        DATASET[key(country)] ?: CountryTax("Tax", 0.0)

    fun taxName(country: String): String = countryTax(country).taxName

    fun defaultRate(country: String): Double = countryTax(country).standardRate

    fun isKnownCountry(country: String): Boolean = DATASET.containsKey(key(country))

    /** How many countries the built-in dataset covers. */
    val datasetSize: Int get() = DATASET.size

    /** Label for the company/customer tax registration number. */
    fun taxIdLabel(country: String): String = when (key(country)) {
        "united arab emirates" -> "TRN"
        "india" -> "GSTIN"
        else -> "Tax ID"
    }

    fun isIndia(country: String): Boolean = key(country) == "india"

    data class IndiaSplit(val cgst: Double, val sgst: Double, val igst: Double)

    /**
     * India GST split: same state (or unknown customer state) -> CGST+SGST
     * half each; different state -> IGST full. Non-India -> all zero.
     */
    fun indiaSplit(
        taxAmount: Double, companyCountry: String,
        companyState: String, customerState: String
    ): IndiaSplit {
        if (!isIndia(companyCountry) || taxAmount <= 0.0) return IndiaSplit(0.0, 0.0, 0.0)
        val sameState = customerState.isBlank() ||
            customerState.trim().equals(companyState.trim(), ignoreCase = true)
        return if (sameState) IndiaSplit(taxAmount / 2, taxAmount / 2, 0.0)
        else IndiaSplit(0.0, 0.0, taxAmount)
    }

    /**
     * Tax rows for receipt / share text / sale detail, e.g.
     * [("VAT 5%", 8.0)] or India [("CGST", 9.0), ("SGST", 9.0)].
     * Empty when the sale has no tax. Old sales (single manual tax %) keep
     * the old "Tax (5%)" label.
     */
    fun taxBreakupLines(sale: Sale, tenant: Tenant): List<Pair<String, Double>> =
        taxBreakupLines(
            sale.taxApplied, sale.taxAmount, sale.cgstAmount, sale.sgstAmount,
            sale.igstAmount, sale.lines, sale.taxName, tenant, sale.taxPercent
        )

    /** Same tax rows for a purchase (v1.6.0). */
    fun taxBreakupLines(purchase: Purchase, tenant: Tenant): List<Pair<String, Double>> =
        taxBreakupLines(
            purchase.taxApplied, purchase.taxAmount, purchase.cgstAmount,
            purchase.sgstAmount, purchase.igstAmount, purchase.lines,
            purchase.taxName, tenant, 0.0
        )

    private fun taxBreakupLines(
        taxApplied: Boolean, taxAmount: Double, cgst: Double, sgst: Double,
        igst: Double, lines: List<SaleLine>, storedTaxName: String,
        tenant: Tenant, legacyTaxPercent: Double
    ): List<Pair<String, Double>> {
        if (!taxApplied || taxAmount <= 0.0) return emptyList()
        if (cgst > 0 || sgst > 0) {
            return listOf("CGST" to cgst, "SGST" to sgst).filter { it.second > 0 }
        }
        if (igst > 0) return listOf("IGST" to igst)
        val rates = lines.map { it.taxRate }.filter { it > 0 }.distinct()
        val name = storedTaxName.ifBlank { taxName(tenant.country) }
        val label = when {
            rates.size == 1 ->
                "$name ${InventoryLogic.formatQuantity(rates.single())}%"
            rates.size > 1 -> name
            legacyTaxPercent > 0 ->
                "Tax (${InventoryLogic.formatQuantity(legacyTaxPercent)}%)"
            else -> name
        }
        return listOf(label to taxAmount)
    }

    /** "VAT 5%" style label for forms and lists. */
    fun rateLabel(country: String, rate: Double): String =
        "${taxName(country)} ${InventoryLogic.formatQuantity(rate)}%"
}
