/*
 * Copyright (C) 2000 - 2026 Silverpeas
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

package org.silverpeas.mobile.shared.dto.documents;

import jsinterop.base.JsPropertyMap;

public class TopicDTO extends DocumentDTO implements Comparable<TopicDTO> {

    public static final int NAME_LIMIT = 60;
    public static final int DESCRIPTION_LIMIT = 200;
    public static final int COUNT_DISABLED = -1;

    private String name;

    private boolean terminal;
    private int pubCount;
    private boolean root = false;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    @Override
    public int compareTo(TopicDTO o) {
        return name.compareTo(o.getName());
    }

    public boolean isTerminal() {
        return terminal;
    }

    public void setTerminal(boolean terminal) {
        this.terminal = terminal;
    }

    public boolean isRoot() {
        return root;
    }

    public void setRoot(boolean root) {
        this.root = root;
    }

    public String displayName() {
        return pubCount == COUNT_DISABLED ? name : name + " (" + pubCount + ")";
    }

    public int getPubCount() {
        return pubCount;
    }

    public void setPubCount(final int pubCount) {
        this.pubCount = pubCount;
    }

    public TopicDTO() {
        setClassName(this.getClass().getSimpleName());
    }

    public static TopicDTO fromJSON(JsPropertyMap<Object> json) {
        TopicDTO dto = new TopicDTO();
        if (json == null) {
            return dto;
        }

        dto.setClassName(dto.getClass().getSimpleName());
        dto.fromSuperJSON(json);
        dto.setFolderCreationViaRest(Boolean.TRUE.equals(json.get("folderCreationViaRest")));
        dto.setFolderCreationAllowed(Boolean.TRUE.equals(json.get("folderCreationAllowed")));
        dto.setFolderEditionAllowed(Boolean.TRUE.equals(json.get("folderEditionAllowed")));
        dto.setDescription(json.get("description") == null ? "" : json.get("description").toString());
        dto.setRemovable(Boolean.TRUE.equals(json.get("removable")));

        dto.setName(json.get("name") != null ? json.get("name").toString() : null);

        dto.setTerminal(json.get("terminal") != null
                && Boolean.parseBoolean(json.get("terminal").toString()));

        dto.setRoot(json.get("root") != null
                && Boolean.parseBoolean(json.get("root").toString()));

        dto.setPubCount(json.get("pubCount") instanceof Number
                ? ((Number) json.get("pubCount")).intValue()
                : 0);

        return dto;
    }

    private boolean removable;

    public boolean isRemovable() { return removable; }

    public void setRemovable(boolean removable) { this.removable = removable; }

    private boolean folderCreationAllowed;
    private boolean folderCreationViaRest;

    public boolean isFolderCreationViaRest() { return folderCreationViaRest; }
    public void setFolderCreationViaRest(boolean enabled) { folderCreationViaRest = enabled; }
    private boolean folderEditionAllowed;
    private String description;

    public boolean isFolderCreationAllowed() { return folderCreationAllowed; }
    public void setFolderCreationAllowed(boolean allowed) { folderCreationAllowed = allowed; }
    public boolean isFolderEditionAllowed() { return folderEditionAllowed; }
    public void setFolderEditionAllowed(boolean allowed) { folderEditionAllowed = allowed; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
