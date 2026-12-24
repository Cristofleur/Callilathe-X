package com.example

import com.example.core.BuildEnvironmentProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BuildEnvironmentProviderRobolectricTest {

  @Test
  fun `current provider resolves permanent applicationId and runtime build fields`() {
    val info = BuildEnvironmentProvider.current()
    assertEquals("com.cristofleur.callilathe", info.applicationId)
    assertTrue(info.isOfflineFirst)
    assertEquals(24, info.minSdkVersion)
    assertEquals(36, info.targetSdkVersion)
    assertEquals(36, info.deviceSdkInt)
    assertTrue(info.deviceModel.isNotBlank())
    assertTrue(info.primaryAbi.isNotBlank())
  }
}
