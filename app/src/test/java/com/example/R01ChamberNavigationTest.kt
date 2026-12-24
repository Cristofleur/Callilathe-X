package com.example

import com.example.domain.manual.FieldManualContent
import com.example.ui.AppScreen
import com.example.ui.ChamberNavigation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class R01ChamberNavigationTest {
  @Test fun nestedChambersReturnToTheirCaller() {
    val first = ChamberNavigation.advance(emptyList(), AppScreen.WORKSTATION, AppScreen.MATERIAL_VAULT)
    val second = ChamberNavigation.advance(first, AppScreen.MATERIAL_VAULT, AppScreen.FORM_PHANTOM)
    val back = ChamberNavigation.retreat(second, AppScreen.FORM_PHANTOM, true)
    assertEquals(AppScreen.MATERIAL_VAULT, back.destination)
    assertEquals(AppScreen.WORKSTATION, ChamberNavigation.retreat(back.remaining, back.destination, true).destination)
  }

  @Test fun helpNeverEntersChamberHistory() {
    val history = listOf(AppScreen.ARCHIVE)
    assertEquals(history, ChamberNavigation.advance(history, AppScreen.FONT_FOUNDRY, AppScreen.FIELD_MANUAL))
    assertFalse(ChamberNavigation.advance(emptyList(), AppScreen.FIELD_MANUAL, AppScreen.VESTIARY).contains(AppScreen.FIELD_MANUAL))
  }

  @Test fun returnWithoutProjectSkipsWorkstation() {
    assertEquals(AppScreen.ARCHIVE, ChamberNavigation.retreat(listOf(AppScreen.ARCHIVE, AppScreen.WORKSTATION), AppScreen.FORM_PHANTOM, false).destination)
  }

  @Test fun rootNavigationResetsHistoryAndRevisitUnwinds() {
    val trail = listOf(AppScreen.THRESHOLD, AppScreen.VESTIARY)
    assertTrue(ChamberNavigation.advance(trail, AppScreen.PERSONALIZATION, AppScreen.ARCHIVE).isEmpty())
    assertEquals(listOf(AppScreen.THRESHOLD), ChamberNavigation.advance(trail, AppScreen.PERSONALIZATION, AppScreen.VESTIARY))
  }

  @Test fun everyNewHelpLinkHasUniqueTopic() {
    val ids = FieldManualContent.TOPICS.map { it.id }
    assertEquals(ids.size, ids.distinct().size)
    assertTrue(ids.containsAll(listOf("blend", "batch", "multiplication", "experimental", "specimen", "identity", "workflow", "personalization")))
  }
}
