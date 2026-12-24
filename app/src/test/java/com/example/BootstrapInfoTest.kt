package com.example

import com.example.core.BuildEnvironmentProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BootstrapInfoTest {
  @Test
  fun `pure jvm factory handles null runtime fields cleanly`() {
    val info =
      BuildEnvironmentProvider.fromRuntimeValues(
        applicationId = "com.cristofleur.callilathe",
        versionName = "1.0",
        versionCode = 1,
        manufacturer = null,
        model = null,
        sdkInt = 35,
        supportedAbis = null,
      )
    assertTrue(info.isOfflineFirst)
    assertEquals(24, info.minSdkVersion)
    assertEquals(36, info.targetSdkVersion)
    assertEquals("com.cristofleur.callilathe", info.applicationId)
    assertEquals("Unknown Android Device", info.deviceModel)
    assertEquals("unknown", info.primaryAbi)
  }

  @Test
  fun `pure jvm factory formats manufacturer model and primary abi`() {
    val info =
      BuildEnvironmentProvider.fromRuntimeValues(
        applicationId = "com.cristofleur.callilathe",
        versionName = "1.0",
        versionCode = 1,
        manufacturer = "Samsung",
        model = "SM-S911U",
        sdkInt = 35,
        supportedAbis = listOf("arm64-v8a", "armeabi-v7a"),
      )
    assertEquals("Samsung SM-S911U", info.deviceModel)
    assertEquals("arm64-v8a", info.primaryAbi)
  }
}
