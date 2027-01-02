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

package org.silverpeas.mobile.server.servlets;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.ws.rs.WebApplicationException;
import org.apache.commons.io.FileUtils;
import org.silverpeas.core.util.file.FileItem;
import org.silverpeas.core.util.file.FileUploadSizeLimitException;
import org.silverpeas.core.util.file.FileUploadUtil;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.mobile.server.helpers.UploadPolicy;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

/** Shared multipart lifecycle for the GED, gallery and workflow servlets. */
abstract class UploadServlet extends AbstractSilverpeasMobileServlet {
  @Inject private UploadPolicy policy;

  @Override
  protected final void doPost(HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    if (getUserInSession(request) == null) {
      response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
      return;
    }
    File directory = null;
    List<FileItem> items = List.of();
    try {
      items = FileUploadUtil.parseRequest(request);
      policy.check(items);
      directory = Files.createTempDirectory("spmobile-upload-").toFile();
      store(request, response, items, directory);
    } catch (FileUploadSizeLimitException e) {
      response.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
    } catch (WebApplicationException e) {
      String reason = e.getResponse().getHeaderString(UploadPolicy.REJECTION_HEADER);
      if (reason != null) response.setHeader(UploadPolicy.REJECTION_HEADER, reason);
      response.setStatus(e.getResponse().getStatus());
    } catch (Exception e) {
      SilverLogger.getLogger(this).error(e);
      response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    } finally {
      if (directory != null) FileUtils.deleteQuietly(directory);
      for (FileItem item : items) {
        try {
          item.delete();
        } catch (IOException e) {
          SilverLogger.getLogger(this).warn(e);
        }
      }
    }
  }

  protected static File stage(File directory, FileItem item) throws IOException {
    // Two selections can contain different files with the same basename.
    File file = Files.createTempDirectory(directory.toPath(), "item-")
        .resolve(item.getFileName()).toFile();
    item.saveTo(file);
    return file;
  }

  protected abstract void store(HttpServletRequest request, HttpServletResponse response,
      List<FileItem> items, File directory) throws Exception;
}
