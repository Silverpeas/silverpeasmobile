package org.silverpeas.mobile.server.services;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ServiceNotificationsTest {
  @Test void plainMessageKeepsLineBreaksAndDecodesEntitiesOnce() {
    assertEquals("Bonjour à tous\nA & B", ServiceNotifications.plainText(
        "<p>Bonjour à tous<br>A &amp; B</p>"));
    assertEquals("Ligne 1\nLigne 2", ServiceNotifications.plainText("Ligne 1\nLigne 2"));
    assertEquals("", ServiceNotifications.plainText(null));
  }

  @Test void dropsActiveMarkupAndKeepsLinkText() {
    assertEquals("Voir le document", ServiceNotifications.plainText(
        "<script>ignored</script><style>body{}</style>Voir <a href='/doc'>le document</a>"));
  }
}
