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

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.silverpeas.core.admin.domain.DomainDriver;
import org.silverpeas.core.admin.domain.model.DomainProperty;
import org.silverpeas.core.admin.service.Administration;
import org.silverpeas.core.admin.user.model.UserFull;
import org.silverpeas.core.annotation.WebService;
import org.silverpeas.core.contribution.content.form.*;
import org.silverpeas.core.contribution.template.publication.PublicationTemplateManager;
import org.silverpeas.core.security.authentication.AuthenticationCredential;
import org.silverpeas.core.security.authentication.AuthenticationServiceProvider;
import org.silverpeas.core.security.authentication.CredentialsChangePolicyProvider;
import org.silverpeas.core.security.authentication.exception.AuthenticationException;
import org.silverpeas.core.security.authentication.password.service.PasswordRulesService;
import org.silverpeas.core.socialnetwork.status.Status;
import org.silverpeas.core.socialnetwork.status.StatusService;
import org.silverpeas.core.web.rs.UserPrivilegeValidation;
import org.silverpeas.core.web.rs.annotation.Authorized;
import org.silverpeas.kernel.bundle.ResourceLocator;
import org.silverpeas.mobile.server.helpers.DataURLHelper;
import org.silverpeas.mobile.server.helpers.ImageProfil;
import org.silverpeas.mobile.server.services.helpers.DirectoryFields;
import org.silverpeas.mobile.server.services.helpers.UserHelper;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;

import java.util.*;

@WebService
@Authorized
@Path(ServiceProfile.PATH)
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ServiceProfile extends AbstractRestWebService {
  static final String PATH = "mobile/profile";
  @Inject private PasswordRulesService passwords;
  @Inject private StatusService statuses;

  private UserFull current() throws Exception {
    UserFull user = Administration.get().getUserFull(getUser().getId());
    if (user == null || user.isAnonymous() || user.isAccessGuest()) throw new ForbiddenException();
    return user;
  }

  private boolean writable(UserFull user) throws Exception {
    return (Administration.get().getDomainActions(user.getDomainId()) &
        DomainDriver.ActionConstants.ACTION_UPDATE_USER) != 0;
  }

  private boolean passwordAllowed(UserFull user) {
    return CredentialsChangePolicyProvider.get().getPolicyForDomain(user.getDomainId())
        .canPasswordBeChanged();
  }

  // Read via POST to keep personal information out of the offline GET cache.
  @POST
  public Map<String, Object> read() throws Exception {
    UserFull user = current();
    String language = user.getUserPreferences().getLanguage();
    DetailUserDTO details = new DetailUserDTO();
    UserHelper.initUserDTO(user, details);
    details.setStatus(statuses.getLastStatus(Integer.parseInt(user.getId())).getDescription());
    details.setAvatar(DataURLHelper.convertAvatarToUrlData(user.getAvatarFileName(),
        getSettings().getString("profil.avatar.size", "96x")));
    var labels = ResourceLocator.getLocalizationBundle(
        user.getDomain().getSettings().getString("property.ResourceFile"), language);
    DirectoryFields.populate(details, user, user.getId(), language, labels, null);
    details.getProperties().removeIf(property -> user.getProperty(property.getKey()) != null &&
        user.getProperty(property.getKey()).isSensitive());
    return Map.of("user", details,
        "password", passwordAllowed(user), "avatar", getSettings().getBoolean("avatar.updatable", false),
        "fields", writable(user) ? fields(user, form(user)) : List.of());
  }

  private Form form(UserFull user) {
    var context = PagesContext.getDirectoryContext(user.getId(), user.getId(),
        user.getUserPreferences().getLanguage());
    context.setDomainId(user.getDomainId());
    return PublicationTemplateManager.getInstance().getDirectoryForm(context, false);
  }

  private Map<String, Object> field(String key, String label, String value, String type, boolean required) {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put("key", key);
    item.put("label", Objects.toString(label, key));
    item.put("value", Objects.toString(value, ""));
    item.put("type", type);
    item.put("required", required);
    return item;
  }

  // The same server-side allowlist drives the editor and validates every submitted key.
  private List<Map<String, Object>> fields(UserFull user, Form form) throws Exception {
    var settings = ResourceLocator.getSettingBundle(
        "org.silverpeas.personalization.settings.personalizationPeasSettings");
    String lang = user.getUserPreferences().getLanguage();
    List<Map<String, Object>> result = new ArrayList<>();
    if (settings.getBoolean("updateFirstName", false))
      result.add(field("firstName", "", user.getFirstName(), "text", false));
    if (settings.getBoolean("updateLastName", false))
      result.add(field("lastName", "", user.getLastName(), "text", true));
    if (settings.getBoolean("updateEmail", false))
      result.add(field("email", "", user.getEmailAddress(), "email", true));
    var labels = user.getSpecificLabels(lang);
    for (String key : user.getPropertiesNames()) {
      DomainProperty property = user.getProperty(key);
      if (property == null || property.isSensitive() ||
          !(user.isPropertyUpdatableByUser(key) ||
              (user.isAccessAdmin() && user.isPropertyUpdatableByAdmin(key)))) continue;
      if (!DomainProperty.PROPERTY_TYPE_STRING.equals(property.getType())) continue;
      var entry = field("domain." + key, labels.getOrDefault(key, key), user.getValue(key), "text", false);
      entry.put("max", property.getMaxLength());
      result.add(entry);
    }
    if (form == null || form.getData() == null) return result;
    for (FieldTemplate t : form.getFieldTemplates()) {
      if (t.isHidden() || t.isDisabled() || t.isReadOnly()) continue;
      String type = t.getDisplayerName();
      if (type == null || !List.of("text", "textarea", "listbox", "date").contains(type)) continue;
      for (int i = 0; i < t.getMaximumNumberOfOccurrences(); i++) {
        Field f = form.getData().getField(t.getFieldName(), i);
        if (f == null) continue;
        var entry = field("xml." + i + "." + t.getFieldName(),
            t.getLabel(lang) + (i == 0 ? "" : " (" + (i + 1) + ")"), f.getValue(), type,
            t.isMandatory() && i == 0);
        if ("listbox".equals(type)) {
          var params = t.getParameters(lang);
          if (!params.containsKey("values")) continue;
          String[] values = params.get("values").split("##");
          String[] keys = params.getOrDefault("keys", params.get("values")).split("##");
          if (keys.length != values.length) continue;
          Map<String, String> choices = new LinkedHashMap<>();
          for (int j = 0; j < keys.length; j++) choices.put(keys[j], values[j]);
          entry.put("choices", choices);
        }
        result.add(entry);
      }
    }
    return result;
  }

  @PUT
  public void save(Map<String, String> changes) throws Exception {
    UserFull user = current();
    if (!writable(user)) throw new ForbiddenException();
    Form form = form(user);
    if (changes == null || changes.isEmpty()) throw new BadRequestException();
    var allowed = fields(user, form);
    Set<String> remaining = new HashSet<>(changes.keySet());
    boolean xml = false, account = false;
    for (var entry : allowed) {
      String key = (String) entry.get("key");
      if (!remaining.remove(key)) continue;
      String value = changes.get(key);
      if (value == null || (Boolean.TRUE.equals(entry.get("required")) && value.isBlank()) ||
          (entry.get("max") instanceof Integer max && max > 0 && value.length() > max) ||
          (entry.get("choices") instanceof Map<?, ?> options && !value.isEmpty() && !options.containsKey(value)))
        throw new BadRequestException();
      if (key.startsWith("xml.")) {
        String[] parts = key.split("[.]", 3);
        Field f = form.getData().getField(parts[2], Integer.parseInt(parts[1]));
        if ("date".equals(entry.get("type")) && !value.isEmpty()) {
          try {
            java.time.LocalDate.parse(value);
          } catch (java.time.format.DateTimeParseException invalid) {
            throw new BadRequestException();
          }
        }
        if (value.isEmpty()) f.setNull();
        else {
          if (!f.acceptValue(value)) throw new BadRequestException();
          f.setValue(value);
        }
        xml = true;
      } else {
        switch (key) {
          case "firstName" -> user.setFirstName(value);
          case "lastName" -> user.setLastName(value);
          case "email" -> {
            try {
              var address = new jakarta.mail.internet.InternetAddress(value, true);
              address.validate();
              if (!address.getAddress().equals(value)) throw new BadRequestException();
            } catch (jakarta.mail.internet.AddressException invalid) {
              throw new BadRequestException();
            }
            user.setEmailAddress(value);
          }
          default -> user.setValue(key.substring("domain.".length()), value);
        }
        account = true;
      }
    }
    if (!remaining.isEmpty()) throw new BadRequestException();
    if (account) Administration.get().updateUserFull(user);
    if (xml) {
      var ctx = PagesContext.getDirectoryContext(user.getId(), user.getId(),
          user.getUserPreferences().getLanguage());
      PublicationTemplateManager.getInstance().getDirectoryTemplate(ctx).getRecordSet().save(form.getData());
    }
  }

  @PUT @Path("password")
  public void password(Map<String, String> input) throws Exception {
    UserFull user = current();
    if (!passwordAllowed(user)) throw new ForbiddenException();
    if (input == null) throw new BadRequestException();
    String old = input.get("current"), next = input.get("next");
    if (old == null || old.isEmpty() || next == null || next.isEmpty() ||
        !passwords.check(next).isCorrect()) throw new BadRequestException();
    try {
      AuthenticationServiceProvider.getService().changePassword(
          AuthenticationCredential.newWithAsLogin(user.getLogin()).withAsDomainId(user.getDomainId())
              .withAsPassword(old), next);
    } catch (AuthenticationException ex) {
      throw new BadRequestException();
    }
  }

  @PUT @Path("status")
  public void status(Map<String, String> input) throws Exception {
    UserFull user = current();
    if (input == null) throw new BadRequestException();
    String text = input.get("status");
    if (text == null) throw new BadRequestException();
    if (statuses.changeStatus(new Status(Integer.parseInt(user.getId()), new Date(), text.trim())) == null)
      throw new BadRequestException();
  }

  @DELETE @Path("avatar")
  public void removeAvatar() throws Exception {
    if (!getSettings().getBoolean("avatar.updatable", false)) throw new ForbiddenException();
    new ImageProfil(current().getAvatarFileName()).removeImage();
  }

  @Override protected String getResourceBasePath() { return PATH; }
  @Override public String getComponentId() { return null; }
  @Override public void validateUserAuthorization(UserPrivilegeValidation validation) {
    if (getUser().isAnonymous() || getUser().isAccessGuest()) throw new ForbiddenException();
  }
}
