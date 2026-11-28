package com.example.data.remote

import com.squareup.moshi.Json
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface MalAuthApiService {
  @FormUrlEncoded
  @POST("token")
  suspend fun exchangeAuthorizationCode(
    @Field("client_id") clientId: String,
    @Field("code") code: String,
    @Field("code_verifier") codeVerifier: String,
    @Field("grant_type") grantType: String = "authorization_code",
    @Field("redirect_uri") redirectUri: String = MalPkceHelper.REDIRECT_URI
  ): MalTokenResponseDto

  @FormUrlEncoded
  @POST("token")
  suspend fun refreshToken(
    @Field("client_id") clientId: String,
    @Field("refresh_token") refreshToken: String,
    @Field("grant_type") grantType: String = "refresh_token"
  ): MalTokenResponseDto
}

interface MalApiService {
  @GET("users/@me")
  suspend fun getMyProfile(
    @Header("Authorization") bearerToken: String,
    @Query("fields") fields: String = "picture"
  ): MalUserProfileDto

  @GET("users/@me/animelist")
  suspend fun getMyAnimeList(
    @Header("Authorization") bearerToken: String,
    @Query("fields") fields: String = "list_status",
    @Query("limit") limit: Int = 500,
    @Query("offset") offset: Int = 0,
    @Query("nsfw") nsfw: Boolean = true
  ): MalUserAnimeListResponseDto

  @FormUrlEncoded
  @PATCH("anime/{animeId}/my_list_status")
  suspend fun updateMyListStatus(
    @Header("Authorization") bearerToken: String,
    @Path("animeId") animeId: Int,
    @Field("status") status: String,
    @Field("score") score: Int? = null,
    @Field("num_watched_episodes") numWatchedEpisodes: Int
  ): MalListStatusDto
}

data class MalTokenResponseDto(
  @Json(name = "token_type") val tokenType: String = "Bearer",
  @Json(name = "expires_in") val expiresIn: Long = 3600L,
  @Json(name = "access_token") val accessToken: String = "",
  @Json(name = "refresh_token") val refreshToken: String = ""
)

data class MalUserProfileDto(
  val id: Long = 0L,
  val name: String = "",
  val picture: String? = null
)

data class MalUserAnimeListResponseDto(
  val data: List<MalUserAnimeListItemDto> = emptyList(),
  val paging: MalPagingDto? = null
)

data class MalPagingDto(
  val next: String? = null
)

data class MalUserAnimeListItemDto(
  val node: MalUserAnimeNodeDto,
  @Json(name = "list_status") val listStatus: MalListStatusDto? = null
)

data class MalUserAnimeNodeDto(
  val id: Int,
  val title: String = ""
)

data class MalListStatusDto(
  val status: String = "watching",
  val score: Int = 0,
  @Json(name = "num_watched_episodes") val numWatchedEpisodes: Int = 0
)
