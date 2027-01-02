package com.ezanalarm.app

data class District(val name: String, val lat: Double, val lon: Double)

object Districts {
    val LIST = listOf(
        District("Sancaktepe (Yenidoğan)", 41.0082, 29.2610),
        District("Adalar", 40.8763, 29.0908),
        District("Arnavutköy", 41.1847, 28.7412),
        District("Ataşehir", 40.9923, 29.1244),
        District("Avcılar", 40.9792, 28.7214),
        District("Bağcılar", 41.0390, 28.8567),
        District("Bahçelievler", 41.0001, 28.8602),
        District("Bakırköy", 40.9792, 28.8722),
        District("Başakşehir", 41.0931, 28.8020),
        District("Bayrampaşa", 41.0468, 28.9022),
        District("Beşiktaş", 41.0422, 29.0067),
        District("Beykoz", 41.1342, 29.1011),
        District("Beylikdüzü", 41.0014, 28.6419),
        District("Beyoğlu", 41.0370, 28.9776),
        District("Büyükçekmece", 41.0214, 28.5844),
        District("Çatalca", 41.1436, 28.4614),
        District("Çekmeköy", 41.0342, 29.1764),
        District("Esenler", 41.0439, 28.8764),
        District("Esenyurt", 41.0343, 28.6801),
        District("Eyüpsultan", 41.0480, 28.9336),
        District("Fatih", 41.0186, 28.9497),
        District("Gaziosmanpaşa", 41.0575, 28.9125),
        District("Güngören", 41.0214, 28.8794),
        District("Kadıköy", 40.9901, 29.0292),
        District("Kağıthane", 41.0794, 28.9675),
        District("Kartal", 40.8998, 29.1856),
        District("Küçükçekmece", 41.0005, 28.7806),
        District("Maltepe", 40.9357, 29.1551),
        District("Pendik", 40.8796, 29.2581),
        District("Sarıyer", 41.1669, 29.0500),
        District("Silivri", 41.0736, 28.2464),
        District("Sultanbeyli", 40.9607, 29.2618),
        District("Sultangazi", 41.1066, 28.8672),
        District("Şile", 41.1753, 29.6133),
        District("Şişli", 41.0602, 28.9877),
        District("Tuzla", 40.8167, 29.3000),
        District("Ümraniye", 41.0164, 29.1248),
        District("Üsküdar", 41.0235, 29.0152),
        District("Zeytinburnu", 40.9944, 28.9044)
    )
}
