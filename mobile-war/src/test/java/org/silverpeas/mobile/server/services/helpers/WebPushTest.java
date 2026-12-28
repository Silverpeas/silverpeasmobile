/*
 * Copyright (C) 2000 - 2025 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.silverpeas.mobile.server.services.helpers;

import nl.martijndwars.webpush.Encoding;
import org.junit.jupiter.api.Test;
import org.silverpeas.mobile.server.services.helpers.WebPushSubscriptions.Subscription;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.silverpeas.core.notification.user.server.channel.silvermail.SILVERMAILMessage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.security.Security;
import java.security.spec.ECGenParameterSpec;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WebPushTest {
  @Test
  void reloadKeepsTheVapidIdentityAndReleasesOnlyOurProvider() throws Exception {
    WebPushSender.releaseProvider();
    var initial = Security.getProvider("BC");
    var generator = KeyPairGenerator.getInstance("EC");
    generator.initialize(new ECGenParameterSpec("secp256r1"));
    byte[] key = generator.generateKeyPair().getPrivate().getEncoded();
    String identity;
    try (var first = new WebPushSender(key, null)) {
      identity = first.publicKey();
    } finally {
      WebPushSender.releaseProvider();
    }
    assertSame(initial, Security.getProvider("BC"));
    try (var second = new WebPushSender(key, null)) {
      assertEquals(identity, second.publicKey());
    } finally {
      WebPushSender.releaseProvider();
    }
    assertSame(initial, Security.getProvider("BC"));
  }

  @Test
  void previewIsFilteredBeforeDeliveryAndLeavesTheSharedPayloadPrivate() {
    var base = new ObjectMapper().createObjectNode().put("notificationId", "7");
    var message = new SILVERMAILMessage();
    message.setSenderName("Alice");
    message.setSubject("Réunion &amp; projet");
    message.setBody("<script>secret</script><p>Bonjour <b>ici</b></p>");
    assertEquals("private", NotificationsPushHelper.effectivePreview(false, "detailed"));
    assertEquals("private", NotificationsPushHelper.effectivePreview(true, "invalid"));
    var detailed = NotificationsPushHelper.preview(base, "detailed", message);
    assertEquals("Réunion & projet", detailed.get("subject").asText());
    assertEquals("Bonjour ici", detailed.get("excerpt").asText());
    var sender = NotificationsPushHelper.preview(base, "sender", message);
    assertEquals("Alice", sender.get("sender").asText());
    assertEquals(2, sender.size());
    assertEquals(1, NotificationsPushHelper.preview(base, "private", message).size());
    assertEquals(1, NotificationsPushHelper.preview(base, "detailed", null).size());
    message.setBody("🟢".repeat(220));
    assertTrue(NotificationsPushHelper.preview(base, "detailed", message)
        .get("excerpt").asText().endsWith("…"));
  }

  @Test
  void rejectUntrustedRelays() {
    for (String endpoint : List.of("https://localhost/test", "http://web.push.apple.com/test",
        "https://fcm.googleapis.com:443/a", "https://user@web.push.apple.com/a",
        "https://web.push.apple.com.example.org/test")) {
      assertThrows(IllegalArgumentException.class, () -> WebPushSender.endpoint(endpoint));
    }
  }

  @Test
  void preparesEncryptedRequestsAndReusesAuthorizationPerOrigin() throws Exception {
    var generator = KeyPairGenerator.getInstance("EC");
    generator.initialize(new ECGenParameterSpec("secp256r1"));
    byte[] key = generator.generateKeyPair().getPrivate().getEncoded();
    try (var sender = new WebPushSender(key, "mailto:push@example.org");
         var device = new WebPushSender(generator.generateKeyPair().getPrivate().getEncoded(),
             "mailto:push@example.org")) {
      String previous = "";
      for (String url : List.of("https://fcm.googleapis.com/fcm/send/test",
          "https://web.push.apple.com/test","https://updates.push.services.mozilla.com/test")) {
        var sub = new Subscription(url,device.publicKey(),
            Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[16]));
        var request = sender.prepare(sub.message("{}"), Encoding.AES_128_GCM);
        assertEquals(url, request.uri().toString());
        var auth = request.headers().firstValue("Authorization").orElseThrow();
        assertTrue(auth.startsWith("vapid t="));
        assertNotEquals(previous,auth);
        assertEquals("aes128gcm",request.headers().firstValue("Content-Encoding").orElseThrow());
        assertEquals(auth,sender.prepare(sub.message("{}"), Encoding.AES_128_GCM)
            .headers().firstValue("Authorization").orElseThrow());
        previous = auth;
      }
    }
  }

  @Test
  void subscriptionsAreIsolatedAndIdempotent() throws Exception {
    var directory = Path.of("../mobile-configuration/src/main/config/migrations/db/h2/spmobile");
    for (String path : List.of("004/create_table.sql", "003/create_table.sql", "up002/update_table.sql")) {
      try (var db = DriverManager.getConnection("jdbc:h2:mem:"); var sql = db.createStatement()) {
        sql.execute(Files.readString(directory.resolve(path)));
        if (!path.startsWith("004")) sql.execute(Files.readString(directory.resolve("up003/update_table.sql")));
        if (path.startsWith("00")) {
          sql.execute("SELECT user_id FROM sc_spmobil_loginevents");
        }
        var sub = new Subscription("https://web.push.apple.com/a","pk","auth");
        var other = new Subscription("https://web.push.apple.com/b","pk2","auth2");
        WebPushSubscriptions.store(db,"1",sub);
        WebPushSubscriptions.store(db,"1",sub);
        WebPushSubscriptions.setPreview(db, "1", sub, "sender");
        WebPushSubscriptions.store(db, "1", sub, "detailed");
        assertEquals("sender", WebPushSubscriptions.devices(db,"1").get(0).preview());
        WebPushSubscriptions.store(db,"1",other);
        assertThrows(SQLException.class,()->WebPushSubscriptions.store(db,"2",sub));
        WebPushSubscriptions.remove(db,"2",sub);
        assertEquals(2,WebPushSubscriptions.find(db,"1").size());
        var renewed = new Subscription(sub.endpoint(),"renewed",sub.auth());
        WebPushSubscriptions.store(db,"1",renewed);
        WebPushSubscriptions.remove(db,"1",sub);
        assertTrue(WebPushSubscriptions.find(db,"1").contains(renewed));
        WebPushSubscriptions.remove(db,"1",renewed);
        assertEquals(List.of(other), WebPushSubscriptions.find(db,"1"));
      }
    }
  }

  @Test
  void validatesOperatorContact() {
    for (String contact : List.of("mailto:ops@example.org", "https://example.org/contact")) {
      assertEquals(contact, NotificationsPushHelper.validateContact(contact));
    }
    for (String contact : List.of("", "mailto:ops", "http://example.org", "https://a:b@example.org")) {
      assertThrows(IllegalArgumentException.class, () -> NotificationsPushHelper.validateContact(contact));
    }
  }

  @Test
  void automaticContactPrefersAdministratorThenHttpsAndAllowsNeither() {
    String url = "https://portal.example.org/silverpeas";
    assertEquals("mailto:admin@example.org",
        NotificationsPushHelper.automaticContact(" admin@example.org ", url));
    for (String invalid : List.of("", "invalid", "admin@localhost", "a@b.org?cc=c@d.org")) {
      assertEquals(url, NotificationsPushHelper.automaticContact(invalid, url));
    }
    for (String invalid : List.of("", "http://example.org", "https://localhost",
        "https://192.168.1.93:8443", "https://example.org/?private=1", "invalid")) {
      assertNull(NotificationsPushHelper.automaticContact(null, invalid));
    }
    assertNull(NotificationsPushHelper.automaticContact(null, null));
  }

  @Test
  void preparesVapidWithoutSubjectWhenNoContactIsAvailable() throws Exception {
    var generator = KeyPairGenerator.getInstance("EC");
    generator.initialize(new ECGenParameterSpec("secp256r1"));
    try (var sender = new WebPushSender(generator.generateKeyPair().getPrivate().getEncoded(), null)) {
      var sub = new Subscription("https://web.push.apple.com/test", sender.publicKey(),
          Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[16]));
      var request = sender.prepare(sub.message("{}"), Encoding.AES_128_GCM);
      String token = request.headers().firstValue("Authorization").orElseThrow();
      var claims = new com.fasterxml.jackson.databind.ObjectMapper()
          .readTree(Base64.getUrlDecoder().decode(token.split("[.]")[1]));
      assertFalse(claims.has("sub"));
      assertEquals("https://web.push.apple.com", claims.path("aud").asText());
    }
  }

  @Test
  void retriesRespectBothRetryAfterFormats() {
    var now = java.time.Instant.EPOCH;
    assertEquals(60, NotificationsPushHelper.retryDelay(0, "", now));
    assertEquals(120, NotificationsPushHelper.retryDelay(1, "bad", now));
    assertEquals(300, NotificationsPushHelper.retryDelay(0, "300", now));
    assertEquals(600, NotificationsPushHelper.retryDelay(0, "Thu, 1 Jan 1970 00:10:00 GMT", now));
    assertTrue(NotificationsPushHelper.retryDelay(0, "999999999999", now) >= 3600);
  }
}
