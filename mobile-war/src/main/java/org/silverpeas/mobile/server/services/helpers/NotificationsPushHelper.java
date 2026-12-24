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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.silverpeas.core.security.authorization.ForbiddenRuntimeException;
import org.silverpeas.kernel.exception.NotFoundException;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.user.model.User;
import org.silverpeas.core.notification.user.server.channel.silvermail.SILVERMAILPersistence;
import org.silverpeas.core.persistence.jdbc.DBUtil;
import org.silverpeas.core.util.ServiceProvider;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.mobile.server.services.helpers.WebPushSubscriptions.Subscription;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.util.Map;
import java.util.Set;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.jsoup.Jsoup;
import org.silverpeas.core.notification.user.server.channel.silvermail.SILVERMAILMessage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@ApplicationScoped
public class NotificationsPushHelper {
  private final ObjectMapper json = new ObjectMapper();
  private final Map<String,Long> tests = new ConcurrentHashMap<>();
  @Resource(lookup="java:comp/DefaultManagedScheduledExecutorService")
  private ManagedScheduledExecutorService executor;
  private WebPushSender sender;

  public static NotificationsPushHelper getInstance() {
    return ServiceProvider.getService(NotificationsPushHelper.class);
  }

  private static final Set<String> PREVIEWS = Set.of("private", "sender", "detailed");

  private boolean previewsEnabled() {
    return ResourceLocator.getSettingBundle("org.silverpeas.mobile.mobileSettings")
        .getBoolean("push.notification.preview.enabled", true);
  }

  static String effectivePreview(boolean allowed, String mode) {
    return allowed && mode != null && PREVIEWS.contains(mode) ? mode : "private";
  }

  private boolean enabled() {
    return ResourceLocator.getSettingBundle("org.silverpeas.mobile.mobileSettings")
        .getBoolean("push.notification.enabled", false);
  }

  static String validateContact(String value) {
    var contact = URI.create(value.trim());
    if (contact.getRawFragment() == null && contact.getRawUserInfo() == null &&
        (("https".equals(contact.getScheme()) && contact.getHost() != null) ||
        ("mailto".equals(contact.getScheme()) &&
            contact.getRawSchemeSpecificPart().matches("[^@?]+@[^@?]+")))) {
      return contact.toASCIIString();
    }
    throw new IllegalArgumentException("Invalid push.notification.contact");
  }

  private static String resolveContact(String configured) {
    if (!configured.isBlank()) return validateContact(configured);
    try {
      var admin = User.getMainAdministrator();
      String email = admin.getEmailAddress();
      String contact = automaticContact(email, null);
      if (contact != null) return contact;
      var domain = Administration.get().getDomain(admin.getDomainId());
      return automaticContact(null, domain.getSilverpeasServerURL());
    } catch (Exception unavailable) {
      SilverLogger.getLogger(NotificationsPushHelper.class)
          .warn("Web Push: unable to determine the optional VAPID contact");
      return null;
    }
  }

  static String mobileLink(String link) {
    if (link == null) return null;
    try {
      String path = java.net.URI.create(link).getRawPath();
      if (path == null) return link;
      var match = java.util.regex.Pattern.compile(
          "/silverpeas/Rdiscussion/(discussion[0-9]+)/(?:Main|channels/([a-zA-Z0-9-]{1,40})/Main|messages/([a-zA-Z0-9-]{1,40}))")
          .matcher(path);
      if (!match.matches()) return link;
      String type = match.group(3) == null ? "DiscussionChannel" : "DiscussionMessage";
      String target = match.group(3) == null ? java.util.Objects.requireNonNullElse(match.group(2), "main") : match.group(3);
      return "/silverpeas/spmobile/spmobil.jsp?shortcutAppId=" + match.group(1)
          + "&shortcutContentType=" + type + "&shortcutContentId=" + target;
    } catch (IllegalArgumentException invalid) {
      return link;
    }
  }

  static String automaticContact(String email, String serverUrl) {
    if (email != null && email.trim().matches(
        "[A-Za-z0-9_+-]+(?:[.][A-Za-z0-9_+-]+)*@(?:[A-Za-z0-9-]+[.])+[A-Za-z]{2,}")) {
      return "mailto:" + email.trim();
    }
    if (serverUrl == null || serverUrl.isBlank()) return null;
    try {
      String url = validateContact(serverUrl);
      URI uri = URI.create(url);
      String host = uri.getHost();
      if (host != null && uri.getRawQuery() == null && host.contains(".") &&
          !host.matches("[0-9.]+") && !host.matches("(?i).*[.](local|localhost|internal)")) {
        return url;
      }
    } catch (IllegalArgumentException ignored) {
      // A domain may only have an HTTP or local URL. VAPID permits omitting sub.
    }
    return null;
  }

  private synchronized WebPushSender sender() throws Exception {
    if (sender == null) {
      var settings = ResourceLocator.getSettingBundle("org.silverpeas.mobile.mobileSettings");
      String contact = resolveContact(settings.getString("push.notification.contact", ""));
      var systemSettings = ResourceLocator.getSettingBundle("org.silverpeas.systemSettings");
      var dir = Path.of(systemSettings.getString("SILVERPEAS_DATA_HOME"), "spmobile");
      var file = dir.resolve("vapid.pk8");
      if (Files.notExists(file)) {
        Files.createDirectories(dir);
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        var temp = Files.createTempFile(dir, "vapid-", ".tmp",
            PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        try {
          Files.write(temp, generator.generateKeyPair().getPrivate().getEncoded());
          Files.move(temp, file);
        } finally {
          Files.deleteIfExists(temp);
        }
      }
      sender = new WebPushSender(Files.readAllBytes(file), contact);
    }
    return sender;
  }

  void onStartup(@jakarta.enterprise.event.Observes
      @jakarta.enterprise.context.Initialized(ApplicationScoped.class) Object event) {
    if (enabled()) {
      try {
        sender().publicKey();
        SilverLogger.getLogger(this).info("SPMobile Web Push ready");
      } catch (Exception e) {
        SilverLogger.getLogger(this).error(e);
      }
    }
  }

  @PreDestroy
  synchronized void shutdown() {
    try {
      if (sender != null) sender.close();
    } finally {
      WebPushSender.releaseProvider();
    }
  }

  private long count(String user) {
    return SILVERMAILPersistence.countNotReadMessagesOfFolder(user, "INBOX");
  }

  public String handle(String user, String body) {
    if (body == null || body.length() > 5000) throw new WebApplicationException(400);
    try {
      JsonNode input;
      try {
        input = json.readTree(body);
      } catch (JsonProcessingException invalid) {
        throw new WebApplicationException(400);
      }
      if (input == null || !input.isObject()) throw new WebApplicationException(400);
      String action = input.path("action").asText();
      if (!enabled() && !"unsubscribe".equals(action)) throw new WebApplicationException(404);
      boolean previews = previewsEnabled();
      var result = json.createObjectNode().put("previews", previews);
      if ("status".equals(action)) {
        result.put("key", sender().publicKey()).put("count", count(user)).put("user",user);
      } else if ("open".equals(action)) {
        long id = input.path("id").asLong();
        if (id <= 0) throw new WebApplicationException(400);
        var message = SILVERMAILPersistence.getMessageAndMarkAsRead(user, id);
        result.put("url", NotificationLink.forMobile(mobileLink(message.getUrl()))).put("count",count(user));
      } else {
        if (!"unsubscribe".equals(action)) sender();
        Subscription sub;
        try {
          sub = Subscription.parse(input.path("subscription"));
          if (!"unsubscribe".equals(action)) sub.message("{}");
        } catch (Exception invalid) {
          throw new WebApplicationException(400);
        }
        String testMode = "private";
        try (var connection = DBUtil.openConnection()) {
          switch (action) {
            case "preview" -> {
              String mode = input.path("preview").asText();
              if (!PREVIEWS.contains(mode)) throw new WebApplicationException(400);
              if (!previews && !"private".equals(mode)) throw new WebApplicationException(403);
              WebPushSubscriptions.setPreview(connection, user, sub, mode);
              result.put("preview", mode);
            }
            case "subscribe" -> {
              var list = WebPushSubscriptions.devices(connection, user);
              var existing = list.stream().filter(d -> d.subscription().endpoint().equals(sub.endpoint())).findFirst();
              if (list.size() >= 20 && existing.isEmpty()) throw new WebApplicationException(429);
              String initial = ResourceLocator.getSettingBundle("org.silverpeas.mobile.mobileSettings")
                  .getString("push.notification.preview.default", "private");
              String mode = effectivePreview(previews, existing.map(WebPushSubscriptions.Device::preview).orElse(initial));
              WebPushSubscriptions.store(connection, user, sub, mode);
              result.put("preview", mode);
            }
            case "unsubscribe" -> WebPushSubscriptions.remove(connection,user,sub);
            case "test" -> {
              var target = WebPushSubscriptions.devices(connection, user).stream()
                  .filter(d -> d.subscription().equals(sub)).findFirst()
                  .orElseThrow(() -> new WebApplicationException(404));
              testMode = effectivePreview(previews, target.preview());
              long now = System.currentTimeMillis();
              tests.compute(user, (key, previous) -> {
                if (previous != null && now - previous < 5000) throw new WebApplicationException(429);
                return now;
              });
              executor.schedule(() -> tests.remove(user, now), 5, TimeUnit.SECONDS);
            }
            default -> throw new WebApplicationException(400);
          }
        }
        if ("test".equals(action)) {
          ObjectNode sample = payload(user, null);
          if (!"private".equals(testMode)) {
            sample.put("sender", text(User.getById(user).getDisplayedName(), 64));
            sample.put("detailed", "detailed".equals(testMode));
          }
          result.put("status", deliver(user, sub, sample.toString(), -1));
        }
      }
      return result.toString();
    } catch (NotFoundException | ForbiddenRuntimeException unavailable) {
      throw new WebApplicationException(404);
    } catch (WebApplicationException e) {
      throw e;
    } catch (Exception e) {
      SilverLogger.getLogger(this).error("Web Push: " + e.getClass().getName());
      throw new WebApplicationException(500);
    }
  }

  private ObjectNode payload(String user, String id) {
    return json.createObjectNode().put("notificationId",id).put("count",count(user))
        .put("test",id == null);
  }

  private static String text(String value, int limit) {
    if (value == null || value.isBlank()) return "";
    String plain = Jsoup.parseBodyFragment(value).text()
        .replaceAll("[\\p{Cc}\\u202A-\\u202E\\u2066-\\u2069]", " ").strip();
    return plain.codePointCount(0, plain.length()) <= limit ? plain :
        plain.substring(0, plain.offsetByCodePoints(0, limit - 1)) + "…";
  }

  static ObjectNode preview(ObjectNode base, String mode, SILVERMAILMessage message) {
    if (message == null || "private".equals(effectivePreview(true, mode))) return base;
    ObjectNode result = base.deepCopy();
    String from = text(message.getSenderName(), 64);
    if (!from.isEmpty()) result.put("sender", from);
    if ("detailed".equals(mode)) {
      result.put("subject", text(message.getSubject(), 100));
      result.put("excerpt", text(message.getBody(), 180));
    }
    return result;
  }

  private SILVERMAILMessage readMessage(String user, String id) {
    try {
      return SILVERMAILPersistence.getMessage(user, Long.parseLong(id));
    } catch (RuntimeException unavailable) {
      // A deleted or inaccessible message must never prevent the generic notification.
      return null;
    }
  }

  public void sendNotification(String user, String id) {
    if (!enabled() || id == null) return;
    executor.execute(() -> {
      try {
        var devices = WebPushSubscriptions.devices(user);
        if (devices.isEmpty()) return;
        ObjectNode base = payload(user,id);
        boolean allowed = previewsEnabled();
        boolean needsMessage = devices.stream().anyMatch(d ->
            !"private".equals(effectivePreview(allowed, d.preview())));
        var message = needsMessage ? readMessage(user, id) : null;
        for (var device : devices) {
          try {
            String mode = effectivePreview(allowed, device.preview());
            deliver(user, device.subscription(), preview(base, mode, message).toString(), 0);
          } catch (Exception e) {
            SilverLogger.getLogger(this).warn("Web Push: " + e.getClass().getName());
          }
        }
      } catch (Exception e) {
        SilverLogger.getLogger(this).error("Web Push: " + e.getClass().getName());
      }
    });
  }

  private int deliver(String user, Subscription sub, String data, int attempt) throws Exception {
    int status;
    String retryAfter = "";
    var service = sender();
    var message = sub.message(data);
    try {
      var response = service.send(message);
      status = response.statusCode();
      retryAfter = response.headers().firstValue("Retry-After").orElse("");
    } catch (IOException failure) {
      // Manual tests report the failure immediately and never send a delayed test.
      if (attempt < 0) throw failure;
      status = 503;
    }
    if (status == 404 || status == 410) {
      try (var connection = DBUtil.openConnection()) {
        WebPushSubscriptions.remove(connection,user,sub);
      }
    } else if ((status == 429 || status >= 500) && attempt >= 0 && attempt < 2) {
      long delay = retryDelay(attempt, retryAfter, Instant.now());
      if (delay < 3600) executor.schedule(() -> {
        try {
          if (!enabled()) return;
          for (var device : WebPushSubscriptions.devices(user)) {
            if (!device.subscription().equals(sub)) continue;
            // A retry can only reduce the original disclosure.
            ObjectNode retry = (ObjectNode) json.readTree(data);
            String mode = effectivePreview(previewsEnabled(), device.preview());
            if (!"detailed".equals(mode)) retry.remove(java.util.List.of("subject", "excerpt"));
            if ("private".equals(mode)) retry.remove("sender");
            deliver(user, sub, retry.toString(), attempt + 1);
          }
        } catch (Exception e) {
          SilverLogger.getLogger(this).warn("Web Push retry: " + e.getClass().getName());
        }
      }, delay, TimeUnit.SECONDS);
    }
    if (status >= 400) SilverLogger.getLogger(this).warn("Web Push HTTP " + status);
    return status;
  }

  static long retryDelay(int attempt, String header, Instant now) {
    long minimum = 60L << attempt;
    if (header.matches("[0-9]+")) {
      return header.length() > 8 ? 3600 : Math.max(minimum, Long.parseLong(header));
    }
    try {
      var date = ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME);
      return Math.max(minimum, date.toEpochSecond() - now.getEpochSecond());
    } catch (DateTimeParseException ignored) {
      return minimum;
    }
  }
}
