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
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationSettingsTest {
    private static ApplicationInstanceDTO application(ApplicationSettings batch, String type, String id) {
        ApplicationInstanceDTO app = new ApplicationInstanceDTO();
        app.setId(id);
        app.setType(type);
        batch.applyTo(app);
        return app;
    }

    @Test
    void keepsProfilesSeparateAndPreservesConfiguredSharingValues() {
        Map<String, String> values = Map.of("TABcomments", "yes", "tabcontent", "yes",
                "useFolderSharing", "2", "usePublicationSharing", "1", "useFileSharing", "1");
        ApplicationSettings batch = new ApplicationSettings(
                Map.of("kmelia1", Set.of("admin"), "kmelia2", Set.of("user", "writer")),
                Map.of("kmelia1", values, "kmelia2", values));
        ApplicationInstanceDTO admin = application(batch, "kmelia", "kmelia1");
        assertTrue(admin.getRights().getManager());
        assertTrue(admin.getCommentable());
        assertTrue(admin.getAbleToStoreContent());
        assertEquals(1, admin.getPublicationSharing());
        assertEquals(1, admin.getFileSharing());
        ApplicationInstanceDTO writer = application(batch, "kmelia", "kmelia2");
        assertFalse(writer.getRights().getManager());
        assertTrue(writer.getRights().getReader());
        assertTrue(writer.getRights().getWriter());
        assertEquals(2, writer.getFolderSharing());
        assertEquals(1, writer.getPublicationSharing());
        assertEquals(1, writer.getFileSharing());
    }

    @Test
    void missingRoleOrInvalidSharingDoesNotGrantAccess() {
        ApplicationSettings batch = new ApplicationSettings(Map.of(), Map.of("kmelia1",
                Map.of("useFolderSharing", "2", "usePublicationSharing", "2", "useFileSharing", "bad")));
        ApplicationInstanceDTO dto = application(batch, "kmelia", "kmelia1");
        assertFalse(dto.getRights().getManager());
        assertEquals(0, dto.getPublicationSharing());
        assertEquals(0, dto.getFolderSharing());
        assertEquals(0, dto.getFileSharing());
        assertFalse(dto.getNotifiable());
    }

    @Test
    void onlyExposesThumbnailParametersForQuickInfo() {
        ApplicationSettings batch = new ApplicationSettings(Map.of(), Map.of("quickinfo3",
                Map.of("thumbnailWidthSize", "72", "internal", "private", "comments", "yes")));
        ApplicationInstanceDTO dto = application(batch, "quickinfo", "quickinfo3");
        assertEquals(Map.of("thumbnailWidthSize", "72", "thumbnailMandatory", "",
                "thumbnailHeightSize", ""), dto.getParameters());
        assertTrue(dto.getCommentable());
        assertTrue(dto.getNotifiable());
        assertTrue(application(batch, "blog", "blog4").getParameters().isEmpty());
    }
}
