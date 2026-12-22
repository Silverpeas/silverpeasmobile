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

import com.fasterxml.jackson.databind.JsonNode;
import nl.martijndwars.webpush.Notification;
import org.silverpeas.core.persistence.jdbc.DBUtil;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

final class WebPushSubscriptions {
  record Subscription(String endpoint, String p256dh, String auth) {
    static Subscription parse(JsonNode node) throws Exception {
      var subscription = new Subscription(node.path("endpoint").asText(),
          node.path("keys").path("p256dh").asText(), node.path("keys").path("auth").asText());
      subscription.validate();
      return subscription;
    }

    String id() throws Exception {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest(endpoint.getBytes(StandardCharsets.UTF_8)));
    }

    private void validate() {
      WebPushSender.endpoint(endpoint);
      byte[] pub = Base64.getUrlDecoder().decode(p256dh);
      byte[] secret = Base64.getUrlDecoder().decode(auth);
      if (pub.length != 65 || pub[0] != 4 || secret.length != 16) {
        throw new IllegalArgumentException("Invalid Web Push subscription");
      }
    }

    Notification message(String payload) throws Exception {
      validate();
      byte[] pub = Base64.getUrlDecoder().decode(p256dh);
      byte[] secret = Base64.getUrlDecoder().decode(auth);
      return Notification.builder().endpoint(WebPushSender.endpoint(endpoint)).ttl(3600)
          .userPublicKey(pub).userAuth(secret).payload(payload).build();
    }
  }

  static List<Subscription> find(String user) throws SQLException {
    try (var connection = DBUtil.openConnection()) {
      return find(connection, user);
    }
  }

  static List<Subscription> find(Connection connection, String user) throws SQLException {
    try (var query = connection.prepareStatement(
        "SELECT endpoint,p256dh,authkey FROM st_webpush_subscription WHERE userid=?")) {
      query.setString(1, user);
      var subscriptions = new ArrayList<Subscription>();
      try (var rows = query.executeQuery()) {
        while (rows.next()) {
          subscriptions.add(new Subscription(rows.getString(1), rows.getString(2), rows.getString(3)));
        }
      }
      return subscriptions;
    }
  }

  static void store(Connection connection, String user, Subscription sub) throws Exception {
    // An endpoint can only be updated by its owner. A new account must re-subscribe.
    try (var update = connection.prepareStatement("UPDATE st_webpush_subscription SET " +
        "p256dh=?,authkey=?,savedate=CURRENT_TIMESTAMP WHERE endpointid=? AND userid=?")) {
      update.setString(1, sub.p256dh());
      update.setString(2, sub.auth());
      update.setString(3, sub.id());
      update.setString(4, user);
      if (update.executeUpdate() != 0) return;
    }
    try (var insert = connection.prepareStatement("INSERT INTO st_webpush_subscription " +
        "(endpointid,userid,endpoint,p256dh,authkey,savedate) VALUES(?,?,?,?,?,CURRENT_TIMESTAMP)")) {
      insert.setString(1, sub.id());
      insert.setString(2, user);
      insert.setString(3, sub.endpoint());
      insert.setString(4, sub.p256dh());
      insert.setString(5, sub.auth());
      insert.executeUpdate();
    }
  }

  static void remove(Connection connection, String user, Subscription sub) throws Exception {
    try (var delete = connection.prepareStatement(
        "DELETE FROM st_webpush_subscription WHERE endpointid=? AND userid=? AND authkey=? AND p256dh=?")) {
      delete.setString(1, sub.id());
      delete.setString(2, user);
      delete.setString(3, sub.auth());
      delete.setString(4, sub.p256dh());
      delete.executeUpdate();
    }
  }
}
