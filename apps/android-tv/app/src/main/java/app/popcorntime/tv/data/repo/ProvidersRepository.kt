package app.popcorntime.tv.data.repo

import app.popcorntime.tv.graphql.ProvidersQuery
import app.popcorntime.tv.graphql.SetFavoriteProviderMutation
import com.apollographql.apollo.ApolloClient

data class Provider(
    val key: String,
    val name: String,
    val logo: String?,
    val favorite: Boolean,
    val weight: Int,
    /** RENT, BUY, FLATRATE, FREE, CINEMA. */
    val priceTypes: List<String> = emptyList(),
)

interface ProviderSource {
    suspend fun providers(country: String): List<Provider>
    suspend fun setFavorite(country: String, key: String, favorite: Boolean)
}

class ProvidersRepository(private val apollo: ApolloClient) : ProviderSource {
    override suspend fun providers(country: String): List<Provider> {
        val response = apollo.query(ProvidersQuery(country)).execute()
        val providers = response.data?.providers
            ?: throw response.exception ?: IllegalStateException(response.errors?.firstOrNull()?.message ?: "No data")
        return providers.map { Provider(it.key, it.name, it.logo, it.favorite, it.weight ?: 0, it.priceTypes.map { type -> type.rawValue }) }
    }

    override suspend fun setFavorite(country: String, key: String, favorite: Boolean) {
        val ok = apollo.mutation(SetFavoriteProviderMutation(country, key, favorite)).execute().data?.setFavoriteProvider
        check(ok == true) { "Server didn't save the favorite" }
    }
}

