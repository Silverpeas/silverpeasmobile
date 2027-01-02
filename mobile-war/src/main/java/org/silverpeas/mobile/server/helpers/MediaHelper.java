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

import org.silverpeas.mobile.server.common.QtFastStart;

import java.io.File;

/**
 * @author: svu
 */
public class MediaHelper {

  public static File optimizeVideoForWeb(File file) {
    try {
      File directory = java.nio.file.Files.createTempDirectory(file.getParentFile().toPath(),
          "optimized-").toFile();
      File optimized = new File(directory, file.getName());
      if (QtFastStart.fastStart(file, optimized)) return optimized;
    } catch (Exception e) {
      org.silverpeas.kernel.logging.SilverLogger.getLogger(MediaHelper.class).warn(e);
    }
    return file;
  }
}
