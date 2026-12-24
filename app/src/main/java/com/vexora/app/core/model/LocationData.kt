package com.vexora.app.core.model

import java.util.Locale

/**
 * Cascading location data for company registration:
 * Country (all ISO countries, flag + name) -> State/Province -> District.
 *
 * India and UAE are fully embedded (states/emirates + Indian districts).
 * Several other major countries have embedded states; everywhere else the
 * form falls back to free text so registration is never blocked.
 */
object LocationData {

    data class Country(val code: String, val name: String) {
        val flag: String get() = flagEmoji(code)
        val label: String get() = "$flag  $name"
    }

    private fun flagEmoji(code: String): String {
        if (code.length != 2) return ""
        val first = Character.codePointAt(code, 0) - 'A'.code + 0x1F1E6
        val second = Character.codePointAt(code, 1) - 'A'.code + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    /** UAE + India first ("Popular"), then every ISO country A-Z. */
    val countries: List<Country> by lazy {
        val all = Locale.getISOCountries().map { code ->
            Country(code, Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH))
        }.filter { it.name.isNotBlank() }.sortedBy { it.name }
        val popularCodes = listOf("AE", "IN")
        val popular = popularCodes.mapNotNull { code -> all.firstOrNull { it.code == code } }
        popular + all.filter { it.code !in popularCodes }
    }

    fun countryByName(name: String): Country? =
        countries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    /** Embedded states/provinces by ISO country code; empty = free text. */
    fun statesFor(countryCode: String): List<String> = STATES[countryCode.uppercase()] ?: emptyList()

    /** Embedded districts (India); empty = free text / manual entry. */
    fun districtsFor(countryCode: String, state: String): List<String> =
        if (countryCode.equals("IN", ignoreCase = true)) {
            INDIA_DISTRICTS[state]?.split("|") ?: emptyList()
        } else emptyList()

    fun isIndia(countryName: String): Boolean =
        countryName.equals("India", ignoreCase = true)

    private val STATES: Map<String, List<String>> = mapOf(
        "IN" to listOf(
            // 28 states
            "Andhra Pradesh", "Arunachal Pradesh", "Assam", "Bihar", "Chhattisgarh",
            "Goa", "Gujarat", "Haryana", "Himachal Pradesh", "Jharkhand", "Karnataka",
            "Kerala", "Madhya Pradesh", "Maharashtra", "Manipur", "Meghalaya", "Mizoram",
            "Nagaland", "Odisha", "Punjab", "Rajasthan", "Sikkim", "Tamil Nadu",
            "Telangana", "Tripura", "Uttar Pradesh", "Uttarakhand", "West Bengal",
            // 8 union territories
            "Andaman and Nicobar Islands", "Chandigarh",
            "Dadra and Nagar Haveli and Daman and Diu", "Delhi", "Jammu and Kashmir",
            "Ladakh", "Lakshadweep", "Puducherry"
        ),
        "AE" to listOf(
            "Abu Dhabi", "Dubai", "Sharjah", "Ajman", "Umm Al Quwain",
            "Ras Al Khaimah", "Fujairah"
        ),
        "US" to listOf(
            "Alabama", "Alaska", "Arizona", "Arkansas", "California", "Colorado",
            "Connecticut", "Delaware", "District of Columbia", "Florida", "Georgia",
            "Hawaii", "Idaho", "Illinois", "Indiana", "Iowa", "Kansas", "Kentucky",
            "Louisiana", "Maine", "Maryland", "Massachusetts", "Michigan", "Minnesota",
            "Mississippi", "Missouri", "Montana", "Nebraska", "Nevada", "New Hampshire",
            "New Jersey", "New Mexico", "New York", "North Carolina", "North Dakota",
            "Ohio", "Oklahoma", "Oregon", "Pennsylvania", "Rhode Island",
            "South Carolina", "South Dakota", "Tennessee", "Texas", "Utah", "Vermont",
            "Virginia", "Washington", "West Virginia", "Wisconsin", "Wyoming"
        ),
        "GB" to listOf("England", "Scotland", "Wales", "Northern Ireland"),
        "PK" to listOf(
            "Punjab", "Sindh", "Khyber Pakhtunkhwa", "Balochistan",
            "Gilgit-Baltistan", "Azad Jammu and Kashmir", "Islamabad Capital Territory"
        ),
        "BD" to listOf(
            "Dhaka", "Chattogram", "Khulna", "Rajshahi", "Barishal", "Sylhet",
            "Rangpur", "Mymensingh"
        ),
        "LK" to listOf(
            "Central", "Eastern", "North Central", "Northern", "North Western",
            "Sabaragamuwa", "Southern", "Uva", "Western"
        ),
        "NP" to listOf(
            "Koshi", "Madhesh", "Bagmati", "Gandaki", "Lumbini", "Karnali", "Sudurpashchim"
        ),
        "SA" to listOf(
            "Riyadh", "Makkah", "Madinah", "Eastern Province", "Asir", "Tabuk", "Qassim",
            "Hail", "Northern Borders", "Jazan", "Najran", "Al Bahah", "Al Jouf"
        ),
        "QA" to listOf(
            "Doha", "Al Rayyan", "Al Wakrah", "Al Khor", "Umm Salal", "Al Daayen",
            "Al Shahaniya", "Al Shamal"
        ),
        "OM" to listOf(
            "Muscat", "Dhofar", "Musandam", "Al Buraimi", "Ad Dakhiliyah",
            "Al Batinah North", "Al Batinah South", "Ash Sharqiyah South",
            "Ash Sharqiyah North", "Ad Dhahirah", "Al Wusta"
        ),
        "KW" to listOf(
            "Capital", "Hawalli", "Farwaniya", "Mubarak Al-Kabeer", "Ahmadi", "Jahra"
        ),
        "BH" to listOf("Capital", "Muharraq", "Northern", "Southern"),
        "MY" to listOf(
            "Johor", "Kedah", "Kelantan", "Kuala Lumpur", "Labuan", "Malacca",
            "Negeri Sembilan", "Pahang", "Penang", "Perak", "Perlis", "Putrajaya",
            "Sabah", "Sarawak", "Selangor", "Terengganu"
        ),
        "SG" to listOf("Central", "East", "North", "North-East", "West"),
        "AU" to listOf(
            "New South Wales", "Victoria", "Queensland", "Western Australia",
            "South Australia", "Tasmania", "Australian Capital Territory",
            "Northern Territory"
        ),
        "CA" to listOf(
            "Ontario", "Quebec", "British Columbia", "Alberta", "Manitoba",
            "Saskatchewan", "Nova Scotia", "New Brunswick",
            "Newfoundland and Labrador", "Prince Edward Island", "Northwest Territories",
            "Yukon", "Nunavut"
        )
    )

    /**
     * Indian districts per state/UT, pipe-separated. Complete for the major
     * states; the form also offers manual entry so a missing/new district
     * never blocks registration.
     */
    private val INDIA_DISTRICTS: Map<String, String> = mapOf(
        "Tamil Nadu" to "Ariyalur|Chengalpattu|Chennai|Coimbatore|Cuddalore|Dharmapuri|Dindigul|Erode|Kallakurichi|Kanchipuram|Kanyakumari|Karur|Krishnagiri|Madurai|Mayiladuthurai|Nagapattinam|Namakkal|Nilgiris|Perambalur|Pudukkottai|Ramanathapuram|Ranipet|Salem|Sivagangai|Tenkasi|Thanjavur|Theni|Thoothukudi|Tiruchirappalli|Tirunelveli|Tirupathur|Tiruppur|Tiruvallur|Tiruvannamalai|Tiruvarur|Vellore|Viluppuram|Virudhunagar",
        "Kerala" to "Alappuzha|Ernakulam|Idukki|Kannur|Kasaragod|Kollam|Kottayam|Kozhikode|Malappuram|Palakkad|Pathanamthitta|Thiruvananthapuram|Thrissur|Wayanad",
        "Karnataka" to "Bagalkot|Ballari|Belagavi|Bengaluru Rural|Bengaluru Urban|Bidar|Chamarajanagar|Chikballapur|Chikkamagaluru|Chitradurga|Dakshina Kannada|Davanagere|Dharwad|Gadag|Hassan|Haveri|Kalaburagi|Kodagu|Kolar|Koppal|Mandya|Mysuru|Raichur|Ramanagara|Shivamogga|Tumakuru|Udupi|Uttara Kannada|Vijayanagara|Vijayapura|Yadgir",
        "Andhra Pradesh" to "Alluri Sitharama Raju|Anakapalli|Anantapur|Annamayya|Bapatla|Chittoor|East Godavari|Eluru|Guntur|Kakinada|Konaseema|Krishna|Kurnool|Nandyal|Nellore|NTR|Palnadu|Parvathipuram Manyam|Prakasam|Sri Sathya Sai|Srikakulam|Tirupati|Visakhapatnam|Vizianagaram|West Godavari|YSR Kadapa",
        "Telangana" to "Adilabad|Bhadradri Kothagudem|Hanumakonda|Hyderabad|Jagtial|Jangaon|Jayashankar Bhupalpally|Jogulamba Gadwal|Kamareddy|Karimnagar|Khammam|Komaram Bheem Asifabad|Mahabubabad|Mahabubnagar|Mancherial|Medak|Medchal-Malkajgiri|Mulugu|Nagarkurnool|Nalgonda|Narayanpet|Nirmal|Nizamabad|Peddapalli|Rajanna Sircilla|Rangareddy|Sangareddy|Siddipet|Suryapet|Vikarabad|Wanaparthy|Warangal|Yadadri Bhuvanagiri",
        "Maharashtra" to "Ahmednagar|Akola|Amravati|Aurangabad (Chhatrapati Sambhajinagar)|Beed|Bhandara|Buldhana|Chandrapur|Dhule|Gadchiroli|Gondia|Hingoli|Jalgaon|Jalna|Kolhapur|Latur|Mumbai City|Mumbai Suburban|Nagpur|Nanded|Nandurbar|Nashik|Osmanabad (Dharashiv)|Palghar|Parbhani|Pune|Raigad|Ratnagiri|Sangli|Satara|Sindhudurg|Solapur|Thane|Wardha|Washim|Yavatmal",
        "Delhi" to "Central Delhi|East Delhi|New Delhi|North Delhi|North East Delhi|North West Delhi|Shahdara|South Delhi|South East Delhi|South West Delhi|West Delhi",
        "Gujarat" to "Ahmedabad|Amreli|Anand|Aravalli|Banaskantha|Bharuch|Bhavnagar|Botad|Chhota Udaipur|Dahod|Dang|Devbhoomi Dwarka|Gandhinagar|Gir Somnath|Jamnagar|Junagadh|Kheda|Kutch|Mahisagar|Mehsana|Morbi|Narmada|Navsari|Panchmahal|Patan|Porbandar|Rajkot|Sabarkantha|Surat|Surendranagar|Tapi|Vadodara|Valsad",
        "Rajasthan" to "Ajmer|Alwar|Banswara|Baran|Barmer|Bharatpur|Bhilwara|Bikaner|Bundi|Chittorgarh|Churu|Dausa|Dholpur|Dungarpur|Hanumangarh|Jaipur|Jaisalmer|Jalore|Jhalawar|Jhunjhunu|Jodhpur|Karauli|Kota|Nagaur|Pali|Pratapgarh|Rajsamand|Sawai Madhopur|Sikar|Sirohi|Sri Ganganagar|Tonk|Udaipur",
        "Uttar Pradesh" to "Agra|Aligarh|Ambedkar Nagar|Amethi|Amroha|Auraiya|Ayodhya|Azamgarh|Bagpat|Bahraich|Ballia|Balrampur|Banda|Barabanki|Bareilly|Basti|Bhadohi|Bijnor|Budaun|Bulandshahr|Chandauli|Chitrakoot|Deoria|Etah|Etawah|Farrukhabad|Fatehpur|Firozabad|Gautam Buddha Nagar|Ghaziabad|Ghazipur|Gonda|Gorakhpur|Hamirpur|Hapur|Hardoi|Hathras|Jalaun|Jaunpur|Jhansi|Kannauj|Kanpur Dehat|Kanpur Nagar|Kasganj|Kaushambi|Kushinagar|Lakhimpur Kheri|Lalitpur|Lucknow|Maharajganj|Mahoba|Mainpuri|Mathura|Mau|Meerut|Mirzapur|Moradabad|Muzaffarnagar|Pilibhit|Pratapgarh|Prayagraj|Raebareli|Rampur|Saharanpur|Sambhal|Sant Kabir Nagar|Shahjahanpur|Shamli|Shravasti|Siddharthnagar|Sitapur|Sonbhadra|Sultanpur|Unnao|Varanasi",
        "West Bengal" to "Alipurduar|Bankura|Birbhum|Cooch Behar|Dakshin Dinajpur|Darjeeling|Hooghly|Howrah|Jalpaiguri|Jhargram|Kalimpong|Kolkata|Malda|Murshidabad|Nadia|North 24 Parganas|Paschim Bardhaman|Paschim Medinipur|Purba Bardhaman|Purba Medinipur|Purulia|South 24 Parganas|Uttar Dinajpur",
        "Punjab" to "Amritsar|Barnala|Bathinda|Faridkot|Fatehgarh Sahib|Fazilka|Ferozepur|Gurdaspur|Hoshiarpur|Jalandhar|Kapurthala|Ludhiana|Malerkotla|Mansa|Moga|Muktsar|Pathankot|Patiala|Rupnagar|Sangrur|SAS Nagar (Mohali)|SBS Nagar|Tarn Taran",
        "Haryana" to "Ambala|Bhiwani|Charkhi Dadri|Faridabad|Fatehabad|Gurugram|Hisar|Jhajjar|Jind|Kaithal|Karnal|Kurukshetra|Mahendragarh|Nuh|Palwal|Panchkula|Panipat|Rewari|Rohtak|Sirsa|Sonipat|Yamunanagar",
        "Madhya Pradesh" to "Agar Malwa|Alirajpur|Anuppur|Ashoknagar|Balaghat|Barwani|Betul|Bhind|Bhopal|Burhanpur|Chhatarpur|Chhindwara|Damoh|Datia|Dewas|Dhar|Dindori|Guna|Gwalior|Harda|Indore|Jabalpur|Jhabua|Katni|Khandwa|Khargone|Maihar|Mandla|Mandsaur|Mauganj|Morena|Narmadapuram|Narsinghpur|Neemuch|Niwari|Pandhurna|Panna|Raisen|Rajgarh|Ratlam|Rewa|Sagar|Satna|Sehore|Seoni|Shahdol|Shajapur|Sheopur|Shivpuri|Sidhi|Singrauli|Tikamgarh|Ujjain|Umaria|Vidisha",
        "Bihar" to "Araria|Arwal|Aurangabad|Banka|Begusarai|Bhagalpur|Bhojpur|Buxar|Darbhanga|East Champaran|Gaya|Gopalganj|Jamui|Jehanabad|Kaimur|Katihar|Khagaria|Kishanganj|Lakhisarai|Madhepura|Madhubani|Munger|Muzaffarpur|Nalanda|Nawada|Patna|Purnia|Rohtas|Saharsa|Samastipur|Saran|Sheikhpura|Sheohar|Sitamarhi|Siwan|Supaul|Vaishali|West Champaran",
        "Odisha" to "Angul|Balangir|Balasore|Bargarh|Bhadrak|Boudh|Cuttack|Deogarh|Dhenkanal|Gajapati|Ganjam|Jagatsinghpur|Jajpur|Jharsuguda|Kalahandi|Kandhamal|Kendrapara|Kendujhar|Khordha|Koraput|Malkangiri|Mayurbhanj|Nabarangpur|Nayagarh|Nuapada|Puri|Rayagada|Sambalpur|Subarnapur|Sundargarh",
        "Assam" to "Baksa|Barpeta|Biswanath|Bongaigaon|Cachar|Charaideo|Chirang|Darrang|Dhemaji|Dhubri|Dibrugarh|Dima Hasao|Goalpara|Golaghat|Hailakandi|Hojai|Jorhat|Kamrup|Kamrup Metropolitan|Karbi Anglong|Karimganj|Kokrajhar|Lakhimpur|Majuli|Morigaon|Nagaon|Nalbari|Sivasagar|Sonitpur|South Salmara-Mankachar|Tamulpur|Tinsukia|Udalguri|West Karbi Anglong",
        "Chhattisgarh" to "Balod|Baloda Bazar|Balrampur|Bastar|Bemetara|Bijapur|Bilaspur|Dantewada|Dhamtari|Durg|Gariaband|Gaurela-Pendra-Marwahi|Janjgir-Champa|Jashpur|Kabirdham|Kanker|Kondagaon|Korba|Koriya|Mahasamund|Manendragarh-Chirmiri-Bharatpur|Mohla-Manpur-Ambagarh Chowki|Mungeli|Narayanpur|Raigarh|Raipur|Rajnandgaon|Sakti|Sararangarh-Bilaigarh|Sukma|Surajpur|Surguja",
        "Jharkhand" to "Bokaro|Chatra|Deoghar|Dhanbad|Dumka|East Singhbhum|Garhwa|Giridih|Godda|Gumla|Hazaribagh|Jamtara|Khunti|Koderma|Latehar|Lohardaga|Pakur|Palamu|Ramgarh|Ranchi|Sahibganj|Seraikela Kharsawan|Simdega|West Singhbhum",
        "Uttarakhand" to "Almora|Bageshwar|Chamoli|Champawat|Dehradun|Haridwar|Nainital|Pauri Garhwal|Pithoragarh|Rudraprayag|Tehri Garhwal|Udham Singh Nagar|Uttarkashi",
        "Himachal Pradesh" to "Bilaspur|Chamba|Hamirpur|Kangra|Kinnaur|Kullu|Lahaul and Spiti|Mandi|Shimla|Sirmaur|Solan|Una",
        "Jammu and Kashmir" to "Anantnag|Bandipora|Baramulla|Budgam|Doda|Ganderbal|Jammu|Kathua|Kishtwar|Kulgam|Kupwara|Poonch|Pulwama|Rajouri|Ramban|Reasi|Samba|Shopian|Srinagar|Udhampur",
        "Goa" to "North Goa|South Goa",
        "Arunachal Pradesh" to "Anjaw|Changlang|Dibang Valley|East Kameng|East Siang|Kamle|Kra Daadi|Kurung Kumey|Lepa Rada|Lohit|Longding|Lower Dibang Valley|Lower Siang|Lower Subansiri|Namsai|Pakke Kessang|Papum Pare|Shi Yomi|Siang|Tawang|Tirap|Upper Siang|Upper Subansiri|West Kameng|West Siang",
        "Manipur" to "Bishnupur|Chandel|Churachandpur|Imphal East|Imphal West|Jiribam|Kakching|Kamjong|Kangpokpi|Noney|Pherzawl|Senapati|Tamenglong|Tengnoupal|Thoubal|Ukhrul",
        "Meghalaya" to "East Garo Hills|East Jaintia Hills|East Khasi Hills|Eastern West Khasi Hills|North Garo Hills|Ri Bhoi|South Garo Hills|South West Garo Hills|South West Khasi Hills|West Garo Hills|West Jaintia Hills|West Khasi Hills",
        "Mizoram" to "Aizawl|Champhai|Hnahthial|Khawzawl|Kolasib|Lawngtlai|Lunglei|Mamit|Saiha|Saitual|Serchhip",
        "Nagaland" to "Chumoukedima|Dimapur|Kiphire|Kohima|Longleng|Mokokchung|Mon|Niuland|Noklak|Peren|Phek|Shamator|Tseminyu|Tuensang|Wokha|Zunheboto",
        "Sikkim" to "Gangtok|Gyalshing|Mangan|Namchi|Pakyong|Soreng",
        "Tripura" to "Dhalai|Gomati|Khowai|North Tripura|Sepahijala|South Tripura|Unakoti|West Tripura",
        "Andaman and Nicobar Islands" to "Nicobar|North and Middle Andaman|South Andaman",
        "Chandigarh" to "Chandigarh",
        "Dadra and Nagar Haveli and Daman and Diu" to "Dadra and Nagar Haveli|Daman|Diu",
        "Ladakh" to "Kargil|Leh",
        "Lakshadweep" to "Lakshadweep",
        "Puducherry" to "Karaikal|Mahe|Puducherry|Yanam"
    )
}
