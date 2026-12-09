package com.kagzio.doc.data.di

import com.google.gson.Gson
import com.kagzio.doc.BuildConfig
import com.kagzio.doc.data.auth.AuthApi
import com.kagzio.doc.data.auth.PersistentCookieJar
import com.kagzio.doc.data.auth.SessionAuthenticator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AuthModule {
    @Provides @Singleton fun gson(): Gson = Gson()
    @Provides @Singleton fun authApi(cookieJar: PersistentCookieJar, sessionAuthenticator: SessionAuthenticator, gson: Gson, deviceIdentity: com.kagzio.doc.data.auth.GuestDeviceIdentity): AuthApi = Retrofit.Builder()
        .baseUrl(BuildConfig.AUTH_BASE_URL)
        .client(
            OkHttpClient.Builder()
                .cookieJar(cookieJar)
                .authenticator(sessionAuthenticator)
                .addInterceptor(Interceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("X-Requested-With", "XMLHttpRequest")
                            .header("X-Kagzio-Device-ID", deviceIdentity.id)
                            .build(),
                    )
                })
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build(),
        )
        .addConverterFactory(GsonConverterFactory.create(gson)).build().create(AuthApi::class.java)
}
