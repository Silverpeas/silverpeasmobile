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

package org.silverpeas.mobile.server.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.activation.DataHandler;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.mail.engine.SmtpConfiguration;
import org.silverpeas.core.util.MailSettings;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.kernel.bundle.LocalizationBundle;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.kernel.logging.SilverLogger;

@WebService
@Authorized
@Path(ServiceErrorReport.PATH)
public class ServiceErrorReport extends AbstractRestWebService {
  static final String PATH = "mobile/error-report";
  private static final int MAX_BYTES = 98304;
  private static final ConcurrentMap<String, Long> NEXT = new ConcurrentHashMap<>();
  private static final ObjectMapper JSON = new ObjectMapper();

  @POST
  @Consumes(MediaType.APPLICATION_JSON)
  public Response report(InputStream stream) throws IOException {
    String recipient = getSettings().getString("error.report.email", "").trim();
    if (recipient.isEmpty() || !getSettings().getBoolean("error.report.enabled", false)
        || getUser().isAnonymous()) {
      return Response.status(403).build();
    }
    byte[] body = stream.readNBytes(MAX_BYTES + 1);
    if (body.length > MAX_BYTES) return Response.status(413).build();
    JsonNode report;
    try {
      report = JSON.readTree(body);
      if (!valid(report)) return Response.status(400).build();
    } catch (IOException e) {
      return Response.status(400).build();
    }

    long now = System.currentTimeMillis();
    NEXT.values().removeIf(until -> until <= now);
    String user = getUser().getId();
    if (NEXT.putIfAbsent(user, now + 30000) != null) return Response.status(429).build();
    try {
      send(report, recipient);
      return Response.noContent().build();
    } catch (Exception e) {
      SilverLogger.getLogger(this).error("SPMobile report " + report.path("errorId").asText()
          + " failed: " + e.getClass().getSimpleName());
      return Response.status(503).build();
    }
  }

  static boolean valid(JsonNode report) {
    return report != null && report.path("schemaVersion").asText().equals("1.0")
        && report.path("errorId").asText().matches("[a-f0-9]{16}")
        && report.path("context").isObject() && report.path("application").isObject()
        && report.path("error").isObject() && report.path("history").isArray()
        && report.path("history").size() <= 50 && report.path("userComment").isTextual()
        && report.path("userComment").asText().length() <= 1000;
  }

  private static MimeMultipart content(JsonNode report, LocalizationBundle labels) throws Exception {
    String id = report.path("errorId").asText();
    JsonNode context = report.path("context");
    MimeBodyPart summary = new MimeBodyPart();
    summary.setText(String.format(labels.getString("error.report.mail.body"), id,
        report.at("/application/version").asText(), report.at("/application/commit").asText(),
        context.path("page").asText(), context.path("componentId").asText(),
        context.path("action").asText(), report.at("/error/type").asText(),
        report.path("userComment").asText()), "UTF-8");
    MimeBodyPart file = new MimeBodyPart();
    file.setDataHandler(new DataHandler(new ByteArrayDataSource(
        JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(report), "application/json")));
    file.setFileName("spmobile-error-" + id + ".json");
    MimeMultipart parts = new MimeMultipart();
    parts.addBodyPart(summary);
    parts.addBodyPart(file);
    return parts;
  }

  // Core's asynchronous mail queue cannot confirm acceptance by the SMTP server.
  private void send(JsonNode report, String recipient) throws Exception {
    SmtpConfiguration smtp = SmtpConfiguration.fromDefaultSettings();
    String protocol = smtp.isSecure() ? "smtps" : "smtp";
    Properties props = new Properties();
    String prefix = "mail." + protocol + ".";
    props.setProperty(prefix + "connectiontimeout", "5000");
    props.setProperty(prefix + "timeout", "10000");
    props.setProperty(prefix + "writetimeout", "10000");
    props.setProperty(prefix + "ssl.checkserveridentity", "true");
    props.setProperty(prefix + "auth", String.valueOf(smtp.isAuthenticate()));
    Session session = Session.getInstance(props);
    MimeMessage message = new MimeMessage(session);
    message.setFrom(new InternetAddress(MailSettings.configuration.getString("NotificationAddress"), true));
    message.setRecipient(Message.RecipientType.TO, new InternetAddress(recipient, true));
    LocalizationBundle labels = ResourceLocator.getLocalizationBundle(
        "org.silverpeas.mobile.multilang.mobileBundle", getUser().getUserPreferences().getLanguage());
    message.setSubject(String.format(labels.getString("error.report.mail.subject"),
        report.path("errorId").asText()), "UTF-8");
    message.setContent(content(report, labels));
    message.saveChanges();
    try (Transport transport = session.getTransport(protocol)) {
      transport.connect(smtp.getServer(), smtp.getPort(),
          smtp.isAuthenticate() ? smtp.getUsername() : null,
          smtp.isAuthenticate() ? smtp.getPassword() : null);
      transport.sendMessage(message, message.getAllRecipients());
    }
  }

  @Override
  protected String getResourceBasePath() { return PATH; }

  @Override
  public String getComponentId() { return null; }

  @Override
  public void validateUserAuthorization(UserPrivilegeValidation validation) {
    // All authenticated users may report their own client errors.
  }
}
