package com.example.data.remote

import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface PastebinApiService {

    @FormUrlEncoded
    @POST("api/api_login.php")
    suspend fun login(
        @Field("api_dev_key") apiDevKey: String,
        @Field("api_user_name") username: String,
        @Field("api_user_password") password: String
    ): Response<ResponseBody>

    @FormUrlEncoded
    @POST("api/api_post.php")
    suspend fun createPaste(
        @Field("api_dev_key") apiDevKey: String,
        @Field("api_option") option: String = "paste",
        @Field("api_paste_code") pasteCode: String,
        @Field("api_paste_name") pasteName: String,
        @Field("api_paste_format") pasteFormat: String,
        @Field("api_paste_private") pastePrivate: String,
        @Field("api_paste_expire_date") pasteExpireDate: String,
        @Field("api_user_key") apiUserKey: String? = null
    ): Response<ResponseBody>

    @FormUrlEncoded
    @POST("api/api_post.php")
    suspend fun listUserPastes(
        @Field("api_dev_key") apiDevKey: String,
        @Field("api_user_key") apiUserKey: String,
        @Field("api_option") option: String = "list",
        @Field("api_results_limit") resultsLimit: Int = 100
    ): Response<ResponseBody>

    @FormUrlEncoded
    @POST("api/api_post.php")
    suspend fun deleteUserPaste(
        @Field("api_dev_key") apiDevKey: String,
        @Field("api_user_key") apiUserKey: String,
        @Field("api_paste_key") pasteKey: String,
        @Field("api_option") option: String = "delete"
    ): Response<ResponseBody>

    @FormUrlEncoded
    @POST("api/api_post.php")
    suspend fun getUserDetails(
        @Field("api_dev_key") apiDevKey: String,
        @Field("api_user_key") apiUserKey: String,
        @Field("api_option") option: String = "userdetails"
    ): Response<ResponseBody>

    @FormUrlEncoded
    @POST("api/api_raw.php")
    suspend fun getPrivateOrOwnedRawPaste(
        @Field("api_dev_key") apiDevKey: String,
        @Field("api_user_key") apiUserKey: String,
        @Field("api_paste_key") pasteKey: String,
        @Field("api_option") option: String = "show_paste"
    ): Response<ResponseBody>

    @GET("raw/{pasteKey}")
    suspend fun getPublicRawPaste(
        @Path("pasteKey") pasteKey: String
    ): Response<ResponseBody>

    companion object {
        private const val BASE_URL = "https://pastebin.com/"

        fun create(): PastebinApiService {
            // Never log request/response bodies to protect api_dev_key, api_user_key, and passwords.
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }

            val client = OkHttpClient.Builder()
                .addInterceptor(logging)
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .build()
                .create(PastebinApiService::class.java)
        }
    }
}
