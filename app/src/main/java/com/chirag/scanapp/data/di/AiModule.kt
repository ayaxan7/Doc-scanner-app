package com.chirag.scanapp.data.di

import com.chirag.scanapp.BuildConfig
import com.chirag.scanapp.data.ai.AzureOpenAiConfig
import com.chirag.scanapp.data.ai.AzureOpenAiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object AiModule {

    @Provides
    @Singleton
    fun provideAzureOpenAiConfig(): AzureOpenAiConfig = AzureOpenAiConfig(
        apiKey = BuildConfig.AZURE_OPENAI_API_KEY,
        endpoint = BuildConfig.AZURE_OPENAI_ENDPOINT,
        deployment = BuildConfig.AZURE_OPENAI_DEPLOYMENT,
    )

    @Provides
    @Singleton
    fun provideHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    /** Only the transport envelope is converted; message content stays a String. */
    @Provides
    @Singleton
    fun provideAzureOpenAiService(
        config: AzureOpenAiConfig,
        httpClient: OkHttpClient,
    ): AzureOpenAiService = Retrofit.Builder()
        .baseUrl(config.baseUrl())
        .client(httpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(AzureOpenAiService::class.java)

    private const val CONNECT_TIMEOUT_SECONDS = 15L
    private const val READ_TIMEOUT_SECONDS = 60L
}
