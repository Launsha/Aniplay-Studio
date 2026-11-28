package com.example.di

import com.example.data.remote.JikanApiService
import com.example.data.remote.MalApiService
import com.example.data.remote.MalAuthApiService
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

  @Provides
  @Singleton
  fun provideOkHttpClient(): OkHttpClient {
    return OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .build()
  }

  @Provides
  @Singleton
  fun provideMoshi(): Moshi {
    return Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()
  }

  @Provides
  @Singleton
  fun provideJikanApiService(
    okHttpClient: OkHttpClient,
    moshi: Moshi
  ): JikanApiService {
    return Retrofit.Builder()
      .baseUrl("https://api.jikan.moe/v4/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(JikanApiService::class.java)
  }

  @Provides
  @Singleton
  fun provideMalAuthApiService(
    okHttpClient: OkHttpClient,
    moshi: Moshi
  ): MalAuthApiService {
    return Retrofit.Builder()
      .baseUrl("https://myanimelist.net/v1/oauth2/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(MalAuthApiService::class.java)
  }

  @Provides
  @Singleton
  fun provideMalApiService(
    okHttpClient: OkHttpClient,
    moshi: Moshi
  ): MalApiService {
    return Retrofit.Builder()
      .baseUrl("https://api.myanimelist.net/v2/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(MalApiService::class.java)
  }
}
