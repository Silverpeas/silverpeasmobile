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

package org.silverpeas.mobile.shared.dto;

import jsinterop.base.JsPropertyMap;

public class TaskDTO {


  private Integer level;

  public Integer getLevel() { return level; }
  public void setLevel(Integer value) { level = value; }

  private String classification;

  public String getClassification() { return classification; }
  public void setClassification(String value) { classification = value; }

  private Boolean owner;

  public Boolean getOwner() { return owner; }
  public void setOwner(Boolean value) { owner = value; }

  private String[] attendeeIds;

  public String[] getAttendeeIds() { return attendeeIds; }
  public void setAttendeeIds(String[] value) { attendeeIds = value; }

  private String[] attendeeNames;

  public String[] getAttendeeNames() { return attendeeNames; }
  public void setAttendeeNames(String[] value) { attendeeNames = value; }

  private Boolean complete;

  public Boolean getComplete() { return complete; }
  public void setComplete(Boolean value) { complete = value; }

  private String id;
  private int percentCompleted;
  private String priority;
  private String name = "";
  private String delegator = "";
  // Null leaves the deadline unchanged in a batch. Empty clears it.
  private String endDate;
  private String externalId;

  public String getId() {
    return id;
  }

  public void setId(final String id) {
    this.id = id;
  }

  @Override
  public boolean equals(Object obj) {
    return ((TaskDTO) obj).getId().equals(getId());
  }

  public String getName() {
    return name;
  }

  public void setName(final String name) {
    this.name = name;
  }

  public void setPercentCompleted(final int percentCompleted) {
    this.percentCompleted = percentCompleted;
  }

  public void setPriority(final String priority) {
    this.priority = priority;
  }

  public void setDelegator(final String delegator) {
    this.delegator = delegator;
  }

  public String getDelegator() {
    return delegator;
  }

  public void setEndDate(final String endDate) {
    this.endDate = endDate;
  }

  public String getEndDate() {
    return endDate;
  }

  public int getPercentCompleted() {
    return percentCompleted;
  }

  public String getPriority() {
    return priority;
  }

  public void setExternalId(final String externalId) {
    this.externalId = externalId;
  }

  public String getExternalId() {
    return externalId;
  }

    public static TaskDTO fromJSON(JsPropertyMap<Object> json) {
      TaskDTO dto = new TaskDTO();
      dto.setId((String) json.get("id"));
      dto.setName((String) json.get("name"));
      Object percentObj = json.get("percentCompleted");
      if (percentObj != null) {
        dto.setPercentCompleted(((Number) percentObj).intValue());
      }

      dto.setPriority((String) json.get("priority"));
      dto.setDelegator((String) json.get("delegator"));
      dto.setEndDate(json.get("endDate") == null ? "" : (String) json.get("endDate"));
      dto.setExternalId((String) json.get("externalId"));

      if (json.get("level") != null) dto.setLevel(((Number) json.get("level")).intValue());
      if (json.get("classification") != null) dto.setClassification((String) json.get("classification"));
      if (json.get("owner") != null) dto.setOwner((Boolean) json.get("owner"));
      if (json.get("attendeeIds") != null) dto.setAttendeeIds(jsinterop.base.Js.uncheckedCast(json.get("attendeeIds")));
      if (json.get("attendeeNames") != null) dto.setAttendeeNames(jsinterop.base.Js.uncheckedCast(json.get("attendeeNames")));
      if (json.get("complete") != null) dto.setComplete((Boolean) json.get("complete"));
      return dto;
    }

  public JsPropertyMap<Object> toJSON() {
    JsPropertyMap<Object> json = JsPropertyMap.of();

    json.set("id", getId());
    json.set("name", getName());
    json.set("percentCompleted", getPercentCompleted());
    json.set("priority", getPriority());
    json.set("delegator", getDelegator());
    json.set("endDate", getEndDate());
    json.set("externalId", getExternalId());

    if (level != null) json.set("level", level.doubleValue());
    json.set("classification", classification);
    json.set("attendeeIds", attendeeIds);
    json.set("complete", complete);
    return json;
  }
}
