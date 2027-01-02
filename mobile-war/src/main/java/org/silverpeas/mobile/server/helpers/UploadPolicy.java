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

package org.silverpeas.mobile.server.helpers;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import org.silverpeas.core.util.file.FileUploadSizeLimitException;
import jakarta.ws.rs.core.Response;
import org.silverpeas.core.util.file.FileItem;
import org.silverpeas.core.util.file.FileRepositoryManager;
import org.silverpeas.core.webapi.antivirus.AntivirusClient;
import org.silverpeas.core.webapi.antivirus.AntivirusClientProvider;
import org.silverpeas.core.webapi.antivirus.AntivirusResult;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/** Validate the entire batch before performing the first business operation. */
@Dependent
public class UploadPolicy {
  private final AntivirusClientProvider provider;

  @Inject
  public UploadPolicy(AntivirusClientProvider provider) {
    this.provider = provider;
  }

  public enum Rejection {
    INVALID(400), TOO_LARGE(413), INFECTED(403), UNVERIFIED(403), READ_ERROR(500);
    public final int status;
    Rejection(int status) { this.status = status; }
    public String reason() { return name().toLowerCase(java.util.Locale.ROOT); }
  }

  public static final String REJECTION_HEADER = "X-Upload-Rejection";

  public List<FileItem> checkedItems(org.silverpeas.core.web.http.HttpRequest request) {
    try {
      List<FileItem> items = request.getFileItems();
      check(items);
      return items;
    } catch (FileUploadSizeLimitException e) {
      throw new WebApplicationException(e, Response.Status.REQUEST_ENTITY_TOO_LARGE);
    }
  }

  public void check(List<FileItem> items) {
    var files = items.stream().filter(item -> !item.isFormField()).toList();
    if (!files.isEmpty()) {
      Rejection error = checkFiles(files, FileRepositoryManager.getUploadMaximumFileSize(),
          provider.getAntivirusClient());
      if (error != null) {
        throw new WebApplicationException(Response.status(error.status)
            .header(REJECTION_HEADER, error.reason()).build());
      }
    }
  }

  static Rejection checkFiles(List<FileItem> files, long maximum, Optional<AntivirusClient> client) {
    for (FileItem item : files) {
      String name = item.getFileName();
      if (name == null || name.isBlank() || name.contains("/") || name.contains("\\") ||
          name.equals(".") || name.equals("..")) {
        return Rejection.INVALID;
      }
      if (item.getSize() > maximum) {
        return Rejection.TOO_LARGE;
      }
    }
    if (client.isEmpty()) return null;
    for (FileItem item : files) {
      try (var input = item.getInputStream()) {
        AntivirusResult result = client.get().checkVirus(input);
        if (result.isSafe()) continue;
        if (!result.isError() || !result.isAllowUnverifiedFiles()) {
          return result.isError() ? Rejection.UNVERIFIED : Rejection.INFECTED;
        }
      } catch (IOException e) {
        org.silverpeas.kernel.logging.SilverLogger.getLogger(UploadPolicy.class).error(e);
        return Rejection.READ_ERROR;
      }
    }
    return null;
  }
}
