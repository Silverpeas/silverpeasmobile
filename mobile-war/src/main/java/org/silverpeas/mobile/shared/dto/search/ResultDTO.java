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

package org.silverpeas.mobile.shared.dto.search;

import jsinterop.base.JsPropertyMap;

import java.io.Serializable;

public class ResultDTO implements Serializable{

  private static final long serialVersionUID = 5388415881024885835L;
  private String id;
  private String title;
  private String type;
  private String componentId;
  private String attachmentId;
  private String description;
  public String getDescription() { return description; }
  private String creationDate;
  public String getCreationDate() { return creationDate; }
  private String updateDate;
  public String getUpdateDate() { return updateDate; }
  private String thumbnailURL;
  public String getThumbnailURL() { return thumbnailURL; }



  public void setCreationDate(String value) { this.creationDate = value; }
  public void setUpdateDate(String value) { this.updateDate = value; }
  public void setDescription(String value) { this.description = value; }
  public void setThumbnailURL(String value) { this.thumbnailURL = value; }

  public String getTitle() {
    return title;
  }

  public void setTitle(final String title) {
    this.title = title;
  }

  public String getType() {
    return type;
  }

  public void setType(final String type) {
    this.type = type;
  }

  public void setId(final String id) {
    this.id = id;
  }

  public String getId() {
    return id;
  }

  public String getComponentId() {
    return componentId;
  }

  public void setComponentId(final String componentId) {
    this.componentId = componentId;
  }

  public String getAttachmentId() {
    return attachmentId;
  }

  public void setAttachmentId(final String attachmentId) {
    this.attachmentId = attachmentId;
  }

  public static ResultDTO fromJSON(JsPropertyMap<Object> json) {
    ResultDTO dto = new ResultDTO();
    dto.setId((String) json.get("id"));
    // Core search uses "name", mobile widget search serializes "title".
    dto.setTitle((String) (json.get("name") != null ? json.get("name") : json.get("title")));
    dto.description = (String) json.get("description");
    dto.creationDate = (String) json.get("creationDate");
    dto.updateDate = (String) json.get("updateDate");
    dto.thumbnailURL = (String) json.get("thumbnailURL");

    dto.setType((String) json.get("type"));
    dto.setComponentId((String) json.get("componentId"));
    dto.setAttachmentId((String) json.get("attachmentId"));
    return dto;
  }
}
