package com.example.core

import android.os.Build
import com.example.BuildConfig

data class AppBuildInfo(
  val applicationId: String,
  val versionName: String,
  val versionCode: Int,
  val isOfflineFirst: Boolean,
  val minSdkVersion: Int,
  val targetSdkVersion: Int,
  val deviceModel: String,
  val deviceSdkInt: Int,
  val primaryAbi: String,
)

object BuildEnvironmentProvider {
  fun fromRuntimeValues(
    applicationId: String,
    versionName: String,
    versionCode: Int,
    manufacturer: String?,
    model: String?,
    sdkInt: Int,
    supportedAbis: List<String>?,
    isOfflineFirst: Boolean = true,
    minSdkVersion: Int = 24,
    targetSdkVersion: Int = 36,
  ): AppBuildInfo {
    val cleanManufacturer = manufacturer.orEmpty().trim()
    val cleanModel = model.orEmpty().trim()
    val combinedModel =
      listOf(cleanManufacturer, cleanModel)
        .filter { it.isNotEmpty() }
        .joinToString(" ")
        .ifEmpty { "Unknown Android Device" }
    val primaryAbi = supportedAbis.orEmpty().firstOrNull { it.isNotBlank() } ?: "unknown"
    return AppBuildInfo(
      applicationId = applicationId,
      versionName = versionName,
      versionCode = versionCode,
      isOfflineFirst = isOfflineFirst,
      minSdkVersion = minSdkVersion,
      targetSdkVersion = targetSdkVersion,
      deviceModel = combinedModel,
      deviceSdkInt = sdkInt,
      primaryAbi = primaryAbi,
    )
  }

  fun current(): AppBuildInfo =
    fromRuntimeValues(
      applicationId = BuildConfig.APPLICATION_ID,
      versionName = BuildConfig.VERSION_NAME,
      versionCode = BuildConfig.VERSION_CODE,
      manufacturer = Build.MANUFACTURER,
      model = Build.MODEL,
      sdkInt = Build.VERSION.SDK_INT,
      supportedAbis = Build.SUPPORTED_ABIS?.toList(),
    )
}
