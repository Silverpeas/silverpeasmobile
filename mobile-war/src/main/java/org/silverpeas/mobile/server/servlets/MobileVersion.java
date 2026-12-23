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

import jakarta.servlet.ServletContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.apache.commons.codec.binary.Hex;
import java.util.List;

/** Stable across restarts. Recompute only when deployed resources change. */
public final class MobileVersion {
  private static String snapshot;
  private static String version;

  private MobileVersion() {
  }

  public static synchronized String get(ServletContext context) throws IOException {
    Path root = Path.of(context.getRealPath("/spmobile"));
    List<Path> files;
    try (var paths = Files.list(root)) {
      // The mappings contain the content hashes of the current GWT permutations.
      files = new java.util.ArrayList<>(paths.filter(Files::isRegularFile)
          .filter(path -> path.toString().matches(".*\\.(css|js|jsp|json|txt)$"))
          .filter(path -> !path.toString().endsWith(".cache.js"))
          .sorted().collect(java.util.stream.Collectors.toList()));
    }
    for (String template : List.of("app-init", "app-sw", "manifest.json")) {
      files.add(Path.of(context.getRealPath("/WEB-INF/" + template + ".template")));
    }
    String release = String.valueOf(context.getInitParameter("SILVERPEAS_VERSION"));
    StringBuilder stamp = new StringBuilder(release);
    for (Path file : files) {
      stamp.append(file).append(Files.getLastModifiedTime(file)).append(Files.size(file));
    }
    if (!stamp.toString().equals(snapshot)) {
      try {
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        hash.update(release.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        for (Path file : files) {
          hash.update(file.getFileName().toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
          hash.update(Files.readAllBytes(file));
        }
        version = Hex.encodeHexString(hash.digest());
        snapshot = stamp.toString();
      } catch (NoSuchAlgorithmException e) {
        throw new IllegalStateException(e);
      }
    }
    return version;
  }
}
