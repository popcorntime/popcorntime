package app.popcorntime.tv.ui

import app.popcorntime.tv.data.repo.Provider
import app.popcorntime.tv.data.repo.ProviderSource

class FakeProviders : ProviderSource {
    val requested = mutableListOf<String>()
    val favorites = mutableListOf<Pair<String, Boolean>>()
    var fails = false
    override suspend fun providers(country: String): List<Provider> {
        requested += country
        return listOf(
            Provider("b", "Beta", null, favorite = false, weight = 5),
            Provider("a", "Alpha", null, favorite = true, weight = 5),
            Provider("z", "Zed", null, favorite = false, weight = 9),
        )
    }
    override suspend fun setFavorite(country: String, key: String, favorite: Boolean) {
        if (fails) error("offline")
        favorites += key to favorite
    }
}
