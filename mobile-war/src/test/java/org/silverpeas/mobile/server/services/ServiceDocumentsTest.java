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

import org.junit.jupiter.api.Test;
import org.silverpeas.core.node.model.NodePK;
import org.silverpeas.core.contribution.publication.model.PublicationDetail;
import org.silverpeas.mobile.shared.dto.documents.TopicDTO;

import static org.junit.jupiter.api.Assertions.*;

class ServiceDocumentsTest {
  @Test
  void distinguishesDisabledCountersFromEmptyFolders() {
    TopicDTO folder = new TopicDTO();
    folder.setName("Contrats");
    folder.setPubCount(TopicDTO.COUNT_DISABLED);
    assertEquals("Contrats", folder.displayName());
    folder.setPubCount(0);
    assertEquals("Contrats (0)", folder.displayName());
    folder.setPubCount(23);
    assertEquals("Contrats (23)", folder.displayName());
  }

  private PublicationDetail publication(String status, boolean visible) {
    PublicationDetail pub = new PublicationDetail() {
      @Override
      public boolean isVisible() {
        return visible;
      }
    };
    pub.setStatus(status);
    pub.setUpdaterId("42");
    return pub;
  }

  @Test
  void onlyTheLastEditorSeesADraftEvenForManagers() {
    PublicationDetail draft = publication(PublicationDetail.DRAFT_STATUS, true);
    assertFalse(ServiceDocuments.isListed(draft, "9", true, true));
    assertTrue(ServiceDocuments.isListed(draft, "42", false, true));
  }

  @Test
  void restrictedStatusesRequireAContributor() {
    for (String status : new String[]{PublicationDetail.TO_VALIDATE_STATUS, PublicationDetail.REFUSED_STATUS}) {
      assertFalse(ServiceDocuments.isListed(publication(status, true), "42", false, false));
      assertTrue(ServiceDocuments.isListed(publication(status, false), "42", false, true));
    }
  }

  @Test
  void onlyManagersCanSeeValidPublicationsOutsideTheVisibilityPeriod() {
    PublicationDetail hidden = publication(PublicationDetail.VALID_STATUS, false);
    assertFalse(ServiceDocuments.isListed(hidden, "42", false, true));
    assertTrue(ServiceDocuments.isListed(hidden, "42", true, true));
    assertTrue(ServiceDocuments.isListed(publication(PublicationDetail.VALID_STATUS, true),
        "42", false, false));
  }

  @Test
  void protectsSystemFoldersAndEntireTrashTree() {
    for (String id : new String[]{"-1", "0", "1", "2", "01"}) {
      assertFalse(ServiceDocuments.isRegularFolder(new NodePK(id, "kmelia1"), "/0/"));
    }
    NodePK folder = new NodePK("12", "kmelia1");
    assertFalse(ServiceDocuments.isRegularFolder(folder, null));
    assertFalse(ServiceDocuments.isRegularFolder(folder, "/0/1/"));
    assertFalse(ServiceDocuments.isRegularFolder(folder, "/0/1/51/"));
    assertTrue(ServiceDocuments.isRegularFolder(folder, "/0/11/51/"));
  }

  @Test
  void requiresPublicationNameButAllowsClearingFileTitle() {
    assertFalse(ServiceDocuments.validMetadata("  ", "Summary", false, "1"));
    assertTrue(ServiceDocuments.validMetadata("", "Summary", true, "1"));
    assertFalse(ServiceDocuments.validMetadata(null, "", true, "1"));
    assertFalse(ServiceDocuments.validMetadata("Two\nlines", "", false, "1"));
  }

  @Test
  void respectsDescriptionModeAndSizeLimits() {
    assertFalse(ServiceDocuments.validMetadata("Name", "  ", false, "2"));
    assertTrue(ServiceDocuments.validMetadata("Name", "", false, "1"));
    assertTrue(ServiceDocuments.validMetadata("Name", "", false, "0"));
    assertTrue(ServiceDocuments.validMetadata("a".repeat(400), "b".repeat(2000), false, "2"));
    assertFalse(ServiceDocuments.validMetadata("a".repeat(401), "", false, "1"));
    assertFalse(ServiceDocuments.validMetadata("Name", "b".repeat(2001), true, "1"));
  }

  @Test
  void validatesFolderNameAndDescriptionUsingKmeliaLimits() {
    assertTrue(ServiceDocuments.validFolderMetadata("Documents", ""));
    assertTrue(ServiceDocuments.validFolderMetadata("a".repeat(60), "b".repeat(200)));
    assertFalse(ServiceDocuments.validFolderMetadata("a".repeat(61), ""));
    assertFalse(ServiceDocuments.validFolderMetadata("Documents", "a".repeat(201)));
    assertFalse(ServiceDocuments.validFolderMetadata("  ", ""));
    assertFalse(ServiceDocuments.validFolderMetadata("a\nb", ""));
    assertFalse(ServiceDocuments.validFolderMetadata(null, ""));
    assertFalse(ServiceDocuments.validFolderMetadata("Documents", null));
  }
}
