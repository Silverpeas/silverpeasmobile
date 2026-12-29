package org.silverpeas.mobile.client.components;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SelectionDelayTest {
  @Test void honorsPositiveDelay() {
    assertEquals(725, SelectionDelay.parse(" 725 ", 300));
  }

  @Test void fallsBackForMissingOrInvalidDelay() {
    for (String value : new String[]{null, "", " ", "0", "-1", "3ms", "99999999999"}) {
      assertEquals(300, SelectionDelay.parse(value, 300));
    }
  }
}
