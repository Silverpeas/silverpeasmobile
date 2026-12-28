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

package org.silverpeas.mobile.client.apps.profile.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.ui.*;
import jsinterop.base.Js;
import jsinterop.base.JsPropertyMap;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.profile.events.ProfileEvents;
import org.silverpeas.mobile.client.apps.profile.resources.ProfileMessages;
import org.silverpeas.mobile.client.common.AuthentificationManager;
import org.silverpeas.mobile.client.common.EventBus;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.common.network.rest.RestMethod;
import org.silverpeas.mobile.client.common.network.rest.RestMethodCallbackOnlineOnly;
import org.silverpeas.mobile.client.components.Snackbar;
import org.silverpeas.mobile.client.components.base.*;
import org.silverpeas.mobile.client.components.base.events.page.PageEvent;
import org.silverpeas.mobile.client.components.base.widgets.AvatarUpload;
import org.silverpeas.mobile.client.resources.ApplicationMessages;
import org.silverpeas.mobile.client.resources.ApplicationResources;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import org.silverpeas.mobile.shared.dto.PropertyDTO;
import org.silverpeas.mobile.shared.services.rest.ServiceProfile;
import org.silverpeas.mobile.shared.services.rest.ServiceProfile.Profile;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class ProfilePage extends PageContent {
  private final ProfileMessages msg = GWT.create(ProfileMessages.class);
  private final ApplicationMessages app = GWT.create(ApplicationMessages.class);
  private final ApplicationResources resources = GWT.create(ApplicationResources.class);
  private final ServiceProfile service = new ServiceProfile();
  private final FlowPanel body = new FlowPanel();
  private Profile profile;
  private boolean saving;

  public ProfilePage() {
    initWidget(body);
    body.setStyleName("my-profile");
    setPageTitle(msg.title().asString());
    load();
  }

  private void load() {
    service.load(new RestMethodCallbackOnlineOnly<Profile>() {
      @Override public void onSuccess(RestMethod method, Profile result) {
        super.onSuccess(method, result);
        if (SpMobil.getUser() == null || !result.user.getId().equals(SpMobil.getUser().getId())) return;
        profile = result;
        AuthentificationManager.getInstance().refreshProfile(result.user, null);
        EventBus.getInstance().fireEvent(new PageEvent(getApp(), ProfileEvents.UPDATED.name(), null));
        if (isVisible()) render();
      }

      @Override public void onFailure(RestMethod method, Throwable t) {
        Notification.activityStop();
        body.clear();
        body.add(new Label(msg.unavailable()));
      }
    });
  }

  private static String text(String value) { return value == null ? "" : value; }

  private static void heading(FlowPanel panel, String title) {
    Label label = new Label(title);
    label.setStyleName("profile-heading");
    panel.add(label);
  }

  private static Button action(FlowPanel panel, String label, String style, Runnable command) {
    Button button = new Button();
    button.setText(label);
    button.setStyleName(style);
    button.addClickHandler(e -> command.run());
    panel.add(button);
    return button;
  }

  private void detail(String label, String value) {
    if (text(value).isEmpty()) return;
    FlowPanel row = new FlowPanel();
    row.setStyleName("profile-detail");
    row.add(new Label(label));
    row.add(new Label(value));
    body.add(row);
  }

  private void render() {
    resetPageActions();
    body.clear();
    DetailUserDTO user = profile.user;
    if (!profile.fields.isEmpty()) addActionMenu(new Entry("edit", msg.edit(), this::edit));
    FlowPanel identity = new FlowPanel();
    identity.setStyleName("profile-identity");
    AvatarUpload avatar = new AvatarUpload();
    avatar.setUser(user, resources);
    avatar.onChange(this::load);
    identity.add(avatar);
    if (profile.avatar) {
      Button camera = action(identity, "", "profile-camera", avatar::choose);
      camera.getElement().setAttribute("aria-label", msg.photo());
      if (!text(user.getAvatar()).isEmpty()) {
        addActionMenu(new Entry("remove", msg.removePhoto(), () ->
            Snackbar.showStackedConfirmation(msg.confirmPhoto(), msg.removePhoto(),
                app.cancelBtnLabel(), () -> service.removeAvatar(new Saved(null, msg.failed())), null))
            .asDestructive());
      }
    } else {
      avatar.getElement().getStyle().setProperty("pointerEvents", "none");
    }
    Label name = new Label((text(user.getFirstName()) + " " + text(user.getLastName())).trim());
    name.setStyleName("profile-name");
    identity.add(name);
    for (PropertyDTO property : user.getProperties()) {
      if ("company".equals(property.getKey())) {
        identity.add(new Label(property.getValue()));
        break;
      }
    }
    body.add(identity);
    heading(body, msg.titleStatus().asString());
    action(body, text(user.getStatus()).isEmpty() ? msg.statusEdit() : user.getStatus(),
        "profile-status", this::status);
    heading(body, msg.contact());
    detail(msg.email(), user.geteMail());
    List<PropertyDTO> others = new ArrayList<>();
    boolean xml = false;
    for (PropertyDTO property : user.getProperties()) {
      if (!text(property.getSection()).isEmpty()) xml = true;
      if (!xml && "company".equals(property.getKey())) continue;
      String href = text(property.getHref());
      if (!xml && (href.startsWith("tel:") || href.startsWith("mailto:"))) {
        detail(property.getLabel(), property.getValue());
      } else others.add(property);
    }
    boolean first = true;
    for (PropertyDTO property : others) {
      if (!text(property.getSection()).isEmpty()) heading(body, property.getSection());
      else if (first) heading(body, msg.details());
      first = false;
      detail(property.getLabel(), property.getValue());
    }
    if (profile.password) {
      heading(body, msg.security());
      action(body, msg.changePwd(), "profile-password", this::password);
    }
  }

  private static class Entry extends ActionItem {
    Entry(String id, String label, Runnable run) {
      setId("profile-" + id);
      Anchor link = new Anchor();
      link.setText(label);
      link.setHref("#");
      link.addClickHandler(e -> {
        e.preventDefault();
        ActionsMenu.close(getElement());
        run.run();
      });
      HTMLPanel item = new HTMLPanel("li", "");
      item.add(link);
      initWidget(item);
    }
  }

  private class Editor extends PageContent {
    final FlowPanel form = new FlowPanel();

    Editor(String title, String section) {
      initWidget(form);
      form.setStyleName("my-profile profile-editor");
      setPageTitle(title);
      if (section != null) heading(form, section);
    }

    void input(String label, Widget input) {
      if (!label.isEmpty()) form.add(new Label(label));
      input.getElement().setAttribute("aria-label", label.isEmpty() ? getPageTitle() : label);
      form.add(input);
    }

    void submit(String label, Runnable save) {
      action(form, label, "profile-save", () -> {
        if (!saving && valid(form.getElement())) save.run();
      });
    }
  }

  private static native boolean valid(com.google.gwt.dom.client.Element panel) /*-{
    return Array.prototype.every.call(panel.querySelectorAll('input,textarea,select'),
        function(input) { return input.reportValidity(); });
  }-*/;

  private void edit() {
    Editor editor = new Editor(msg.edit(), null);
    List<Supplier<String>> inputs = new ArrayList<>();
    boolean extra = false;
    for (JsPropertyMap<Object> item : profile.fields) {
      String key = (String) item.get("key");
      String label = (String) item.get("label");
      if ("firstName".equals(key)) label = msg.firstName();
      if ("lastName".equals(key)) label = msg.lastName();
      if ("email".equals(key)) label = msg.email();
      if (inputs.isEmpty() && !key.startsWith("xml.")) heading(editor.form, msg.contact());
      if (!extra && key.startsWith("xml.")) {
        heading(editor.form, msg.details());
        extra = true;
      }
      String value = (String) item.get("value");
      String type = (String) item.get("type");
      Widget input;
      if ("listbox".equals(type)) {
        ListBox list = new ListBox();
        list.addItem("", "");
        JsPropertyMap<String> choices = Js.cast(item.get("choices"));
        choices.forEach(k -> {
          list.addItem(choices.get(k), k);
          if (value.equals(k)) list.setSelectedIndex(list.getItemCount() - 1);
        });
        if (!value.isEmpty() && !choices.has(value)) {
          list.addItem(value, value);
          list.setSelectedIndex(list.getItemCount() - 1);
        }
        inputs.add(list::getSelectedValue);
        input = list;
      } else {
        TextBoxBase box = "textarea".equals(type) ? new TextArea() : new TextBox();
        if (box instanceof TextBox) box.getElement().setAttribute("type", type);
        if (item.has("max") && ((Number) item.get("max")).intValue() > 0)
          box.getElement().setAttribute("maxlength", String.valueOf(((Number) item.get("max")).intValue()));
        box.setText(value);
        inputs.add(box::getText);
        input = box;
      }
      if (Boolean.TRUE.equals(item.get("required"))) input.getElement().setAttribute("required", "");
      editor.input(label, input);
    }
    editor.submit(msg.save(), () -> {
      JsPropertyMap<String> changes = JsPropertyMap.of();
      boolean changed = false;
      for (int i = 0; i < inputs.size(); i++) {
        JsPropertyMap<Object> field = profile.fields.get(i);
        String value = inputs.get(i).get();
        if (!value.equals(field.get("value"))) {
          changes.set((String) field.get("key"), value);
          changed = true;
        }
      }
      if (changed) service.save(changes, new Saved(editor, msg.failed()));
      else editor.back();
    });
    editor.show();
  }

  private void status() {
    Editor editor = new Editor(msg.titleStatus().asString(), msg.statusEdit());
    TextArea area = new TextArea();
    area.setText(text(profile.user.getStatus()));
    editor.input("", area);
    area.getElement().setAttribute("required", "");
    editor.submit(msg.publish(), () -> service.status(area.getText(), new Saved(editor, msg.failed())));
    if (!area.getText().isEmpty()) {
      action(editor.form, msg.clearStatus(), "profile-clear", () -> {
        if (!saving) service.status("", new Saved(editor, msg.failed()));
      });
    }
    editor.show();
  }

  private void password() {
    Editor editor = new Editor(msg.titlePwd().asString(), msg.changePwd());
    PasswordTextBox current = new PasswordTextBox();
    PasswordTextBox next = new PasswordTextBox();
    PasswordTextBox confirm = new PasswordTextBox();
    PasswordTextBox[] boxes = {current, next, confirm};
    for (PasswordTextBox box : boxes) {
      box.getElement().setAttribute("required", "");
      box.getElement().setAttribute("autocomplete", box == current ? "current-password" : "new-password");
    }
    editor.input(msg.current(), current);
    editor.input(msg.newPwd(), next);
    editor.input(msg.repeatNewPwd(), confirm);
    CheckBox show = new CheckBox(msg.reveal());
    show.addValueChangeHandler(e -> {
      for (PasswordTextBox box : boxes) box.getElement().setAttribute("type", e.getValue() ? "text" : "password");
    });
    editor.form.add(show);
    editor.submit(msg.save(), () -> {
      if (!next.getText().equals(confirm.getText())) {
        Snackbar.show(msg.pwdNotTheSame(), Snackbar.DELAY, Snackbar.WARNING);
        return;
      }
      String replacement = next.getText();
      service.password(current.getText(), replacement, new Saved(editor, msg.pwdFailed()) {
        @Override public void onSuccess(RestMethod method, Void result) {
          AuthentificationManager.getInstance().refreshProfile(profile.user, replacement);
          super.onSuccess(method, result);
        }
      });
      for (PasswordTextBox box : boxes) box.setText("");
    });
    editor.show();
  }

  private class Saved extends RestMethodCallbackOnlineOnly<Void> {
    final Editor editor;
    final String error;

    Saved(Editor editor, String error) {
      this.editor = editor;
      this.error = error;
      saving = true;
      Notification.activityStart();
    }

    @Override public void onSuccess(RestMethod method, Void result) {
      super.onSuccess(method, result);
      saving = false;
      if (editor != null && editor.isVisible()) editor.back();
      Snackbar.show(msg.saved(), Snackbar.DELAY, Snackbar.INFO);
      load();
    }

    @Override public void onFailure(RestMethod method, Throwable t) {
      saving = false;
      Notification.activityStop();
      Snackbar.showWithCloseButton(error, Snackbar.WARNING);
    }
  }
}
