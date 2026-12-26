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

import org.silverpeas.core.admin.component.model.ComponentInstLight;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.service.OrganizationController;

import org.silverpeas.mobile.shared.dto.RightDTO;
import org.silverpeas.mobile.shared.dto.navigation.ApplicationInstanceDTO;

import java.util.*;

/** One batch per page. Only explicitly selected parameters are exposed to the client. */
final class ApplicationSettings {
    private final Map<String, Set<String>> profiles;
    private final Map<String, Map<String, String>> parameters = new HashMap<>();

    static ApplicationSettings load(String userId, List<ComponentInstLight> apps) {
        List<String> ids = apps.stream().map(ComponentInstLight::getId).distinct().toList();
        return new ApplicationSettings(
                OrganizationController.get().getUserProfilesByComponentId(userId, ids),
                Administration.get().getParameterValuesByComponentIdThenByParamName(ids, List.of()));
    }

    ApplicationSettings(Map<String, Set<String>> profiles, Map<String, Map<String, String>> values) {
        this.profiles = profiles;
        // Core's single-parameter lookup ignores case, whereas the bulk SQL filter does not.
        values.forEach((id, params) -> {
            Map<String, String> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            byName.putAll(params);
            parameters.put(id, byName);
        });
    }

    private Set<String> roles(String id) {
        return profiles.getOrDefault(id, Set.of());
    }

    private String value(String id, String name) {
        return parameters.getOrDefault(id, Map.of()).getOrDefault(name, "");
    }

    private Map<String, String> thumbnails(String id, String type) {
        Map<String, String> result = new HashMap<>();
        if ("quickinfo".equals(type)) {
            for (String key : List.of("thumbnailMandatory", "thumbnailWidthSize", "thumbnailHeightSize")) {
                result.put(key, value(id, key));
            }
        }
        return result;
    }

    void applyTo(ApplicationInstanceDTO dto) {
        String id = dto.getId();
        String type = dto.getType();
        RightDTO rights = new RightDTO();
        Set<String> roles = roles(id);
        rights.setManager(roles.contains("admin"));
        rights.setPublisher(roles.contains("publisher"));
        rights.setWriter(roles.contains("writer"));
        rights.setReader(roles.contains("user"));
        dto.setRights(rights);

        dto.setNotifiable("yes".equals(value(id, "notifications")));
        if ("kmelia".equals(type)) {
            dto.setCommentable("yes".equals(value(id, "tabComments")));
            dto.setAbleToStoreContent("yes".equals(value(id, "tabContent")));
            try {
                int folder = Integer.parseInt(value(id, "useFolderSharing"));
                int publication = Integer.parseInt(value(id, "usePublicationSharing"));
                int file = Integer.parseInt(value(id, "useFileSharing"));
                dto.setFolderSharing(folder);
                dto.setPublicationSharing(publication == 1 && !rights.getManager() ? 0 : publication);
                dto.setFileSharing(file == 1 && !rights.getManager() ? 0 : file);
            } catch (NumberFormatException e) {
                dto.setFolderSharing(0);
                dto.setPublicationSharing(0);
                dto.setFileSharing(0);
            }
        } else {
            if ("gallery".equals(type) || "blog".equals(type)) {
                dto.setCommentable(true);
                dto.setNotifiable(true);
            } else if ("quickinfo".equals(type)) {
                dto.setCommentable("yes".equals(value(id, "comments")));
                dto.setNotifiable(true);
            }
            dto.setParameters(thumbnails(id, type));
        }
    }
}
