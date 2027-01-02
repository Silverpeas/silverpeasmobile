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

import org.silverpeas.mobile.server.helpers.UploadPolicy.Rejection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.silverpeas.core.util.file.FileItem;
import org.silverpeas.core.webapi.antivirus.AntivirusClient;
import org.silverpeas.core.webapi.antivirus.AntivirusResult;
import org.silverpeas.mobile.server.common.LocalDiskFileItem;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class UploadPolicyTest {
  @TempDir Path temp;
  private int calls;

  private FileItem file(int length) throws IOException {
    return new LocalDiskFileItem(Files.write(temp.resolve(length + ".txt"),
        new byte[length]).toFile(), "text/plain");
  }

  private Optional<AntivirusClient> scanner(AntivirusResult result) {
    return Optional.of(new AntivirusClient() {
      public String getName() { return "test"; }
      public AntivirusResult checkVirus(InputStream input) {
        calls++;
        return result;
      }
    });
  }

  @Test void limitIsPerFileAndCheckedBeforeAnyScan() throws IOException {
    var batch = List.of(file(3), file(4));
    var scanner = scanner(AntivirusResult.safeResult());
    assertEquals(Rejection.TOO_LARGE, UploadPolicy.checkFiles(batch, 3, scanner));
    assertEquals(0, calls);
    assertNull(UploadPolicy.checkFiles(batch, 4, scanner));
    assertEquals(2, calls);
  }

  @Test void disabledScannerAllowsFilesWithinLimit() throws IOException {
    assertNull(UploadPolicy.checkFiles(List.of(file(4)), 4, Optional.empty()));
  }

  @Test void honorsCorePolicyOnUnverifiedFilesButNeverAllowsInfectedFiles() throws IOException {
    var batch = List.of(file(4));
    var result = new AntivirusResult();
    result.setSafe(false);
    result.setError(true);
    result.setAllowUnverifiedFiles(false);
    assertEquals(Rejection.UNVERIFIED, UploadPolicy.checkFiles(batch, 4, scanner(result)));
    result.setAllowUnverifiedFiles(true);
    assertNull(UploadPolicy.checkFiles(batch, 4, scanner(result)));
    result.setError(false);
    assertEquals(Rejection.INFECTED, UploadPolicy.checkFiles(batch, 4, scanner(result)));
  }
}
