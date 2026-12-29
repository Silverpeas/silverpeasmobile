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

package org.silverpeas.mobile.shared.dto.tickets;

import jsinterop.base.JsPropertyMap;

import java.io.Serializable;

/**
 * @author svu
 */
public class TicketDTO implements Serializable {
  public static final int MAX_CODE_LENGTH = 50;

  private boolean codeProtected;
  private boolean removeCode;
  private String securityCode;

  public boolean isCodeProtected() { return codeProtected; }
  public void setCodeProtected(boolean value) { codeProtected = value; }
  public boolean isRemoveCode() { return removeCode; }
  public void setRemoveCode(boolean value) { removeCode = value; }

  @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
  public String getSecurityCode() { return securityCode; }
  public void setSecurityCode(String value) { securityCode = value; }

  public static boolean validCode(String value) {
    // The recipient sends the code in an HTTP header.
    return value != null && value.length() <= MAX_CODE_LENGTH && value.matches("[!-~]+");
  }

  private String sharedObjectId;
  private String sharedObjectType;
  private String componentId;
  private String validity;
  private String url;

  private String uri;
  private String endDateStr;
  private String endDateFormat;
  private String nbAccessMax;
  private String users;
  private String externalEmails;
  private String additionalMessage;

  private String creationDate;
  private String endDate;

  /****/

  private String nbAccess;
  private String token;
  private String valid;
  private String modified;
  private String continuous;

  private String name;

  public static boolean supportsDownloadLimit(String type) {
    return "Attachment".equalsIgnoreCase(type) || "Versionned".equalsIgnoreCase(type);
  }

  public String getNbAccess() {
    return nbAccess;
  }

  public void setNbAccess(String nbAccess) {
    this.nbAccess = nbAccess;
  }

  public String getToken() {
    return token;
  }

  public void setToken(String token) {
    this.token = token;
  }

  public String getValid() {
    return valid;
  }

  public void setValid(String valid) {
    this.valid = valid;
  }

  public String getModified() {
    return modified;
  }

  public void setModified(String modified) {
    this.modified = modified;
  }

  public String getContinuous() {
    return continuous;
  }

  public void setContinuous(String continuous) {
    this.continuous = continuous;
  }

  public String getSharedObjectId() {
    return sharedObjectId;
  }

  public void setSharedObjectId(String sharedObjectId) {
    this.sharedObjectId = sharedObjectId;
  }

  public String getSharedObjectType() {
    return sharedObjectType;
  }

  public void setSharedObjectType(String sharedObjectType) {
    this.sharedObjectType = sharedObjectType;
  }

  public String getComponentId() {
    return componentId;
  }

  public void setComponentId(String componentId) {
    this.componentId = componentId;
  }

  public String getValidity() {
    return validity;
  }

  public void setValidity(String validity) {
    this.validity = validity;
  }

  public String getUrl() {
    return url;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public String getEndDateStr() {
    return endDateStr;
  }

  public void setEndDateStr(String endDateStr) {
    this.endDateStr = endDateStr;
  }

  public String getEndDateFormat() {
    return endDateFormat;
  }

  public void setEndDateFormat(String endDateFormat) {
    this.endDateFormat = endDateFormat;
  }

  public String getNbAccessMax() {
    return nbAccessMax;
  }

  public void setNbAccessMax(String nbAccessMax) {
    this.nbAccessMax = nbAccessMax;
  }

  public String getUsers() {
    return users;
  }

  public void setUsers(String users) {
    this.users = users;
  }

  public String getExternalEmails() {
    return externalEmails;
  }

  public void setExternalEmails(String externalEmails) {
    this.externalEmails = externalEmails;
  }

  public String getAdditionalMessage() {
    return additionalMessage;
  }

  public void setAdditionalMessage(String additionalMessage) {
    this.additionalMessage = additionalMessage;
  }

  public String getEndDate() {
    return endDate;
  }

  public void setEndDate(String endDate) {
    this.endDate = endDate;
  }

  public String getCreationDate() {
    return creationDate;
  }

  public void setCreationDate(String creationDate) {
    this.creationDate = creationDate;
  }

  public String getUri() {
    return uri;
  }

  public void setUri(String uri) {
    this.uri = uri;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getName() {
    return name;
  }
  public static TicketDTO fromJSON(JsPropertyMap<Object> json) {
    if (json == null) {
      return null;
    }

    TicketDTO dto = new TicketDTO();
    dto.setSharedObjectId(json.get("sharedObjectId") != null ? json.get("sharedObjectId").toString() : null);
    dto.setSharedObjectType(json.get("sharedObjectType") != null ? json.get("sharedObjectType").toString() : null);
    dto.setComponentId(json.get("componentId") != null ? json.get("componentId").toString() : null);
    dto.setValidity(json.get("validity") != null ? json.get("validity").toString() : null);
    dto.setUrl(json.get("url") != null ? json.get("url").toString() : null);
    dto.setUri(json.get("uri") != null ? json.get("uri").toString() : null);
    dto.setEndDateStr(json.get("endDateStr") != null ? json.get("endDateStr").toString() : null);
    dto.setEndDateFormat(json.get("endDateFormat") != null ? json.get("endDateFormat").toString() : null);
    dto.setNbAccessMax(json.get("nbAccessMax") != null ? json.get("nbAccessMax").toString() : null);
    dto.setUsers(json.get("users") != null ? json.get("users").toString() : null);
    dto.setExternalEmails(json.get("externalEmails") != null ? json.get("externalEmails").toString() : null);
    dto.setAdditionalMessage(json.get("additionalMessage") != null ? json.get("additionalMessage").toString() : null);
    dto.setCreationDate(json.get("creationDate") != null ? json.get("creationDate").toString() : null);
    dto.setEndDate(json.get("endDate") != null ? json.get("endDate").toString() : null);
    dto.setNbAccess(json.get("nbAccess") != null ? json.get("nbAccess").toString() : null);
    dto.setToken(json.get("token") != null ? json.get("token").toString() : null);
    dto.setValid(json.get("valid") != null ? json.get("valid").toString() : null);
    dto.setModified(json.get("modified") != null ? json.get("modified").toString() : null);
    dto.setContinuous(json.get("continuous") != null ? json.get("continuous").toString() : null);
    dto.setCodeProtected("true".equals(json.get("codeProtected") == null ? null : json.get("codeProtected").toString()));
    dto.setName(json.get("name") != null ? json.get("name").toString() : null);

    return dto;
  }

  public JsPropertyMap<Object> toJSON() {
    JsPropertyMap<Object> json = JsPropertyMap.of();

    if (securityCode != null) json.set("securityCode", securityCode);
    if (removeCode) json.set("removeCode", true);
    json.set("sharedObjectId", sharedObjectId);
    json.set("sharedObjectType", sharedObjectType);
    json.set("componentId", componentId);
    json.set("validity", validity);
    json.set("url", url);
    json.set("uri", uri);
    json.set("endDateStr", endDateStr);
    json.set("endDateFormat", endDateFormat);
    json.set("nbAccessMax", nbAccessMax);
    json.set("users", users);
    json.set("externalEmails", externalEmails);
    json.set("additionalMessage", additionalMessage);
    json.set("creationDate", creationDate);
    json.set("endDate", endDate);
    json.set("nbAccess", nbAccess);
    json.set("token", token);
    json.set("valid", valid);
    json.set("modified", modified);
    json.set("continuous", continuous);
    json.set("name", name);

    return json;
  }

}
