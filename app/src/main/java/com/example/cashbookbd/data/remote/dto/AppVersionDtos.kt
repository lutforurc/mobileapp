package com.example.cashbookbd.data.remote.dto

import com.google.gson.annotations.SerializedName

/** Body of the public `POST app-version/check`. */
data class AppVersionCheckRequest(
    val platform: String,
    @SerializedName("version_code") val versionCode: Int,
    @SerializedName("version_name") val versionName: String,
)

/** `{success, message, data:{data: AppVersionInfo}}` — the API's foundData() envelope. */
data class AppVersionCheckResponse(
    val success: Boolean = false,
    val message: String? = null,
    val data: AppVersionCheckData? = null,
)

data class AppVersionCheckData(val data: AppVersionInfo? = null)

/** Every field nullable: `{"update_available": false}` carries nothing else. */
data class AppVersionInfo(
    @SerializedName("update_available") val updateAvailable: Boolean? = null,
    @SerializedName("update_type") val updateType: String? = null,
    @SerializedName("latest_version_code") val latestVersionCode: Int? = null,
    @SerializedName("latest_version_name") val latestVersionName: String? = null,
    @SerializedName("notes_bn") val notesBn: String? = null,
    @SerializedName("notes_en") val notesEn: String? = null,
    @SerializedName("store_url") val storeUrl: String? = null,
)
