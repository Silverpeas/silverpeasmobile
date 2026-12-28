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
import com.google.gwt.dom.client.Element;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.apps.profile.resources.ProfileMessages;
import org.silverpeas.mobile.client.common.AuthentificationManager;
import org.silverpeas.mobile.client.common.Notification;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.client.common.network.NetworkHelper;
import org.silverpeas.mobile.client.common.resources.ResourcesManager;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.client.resources.ApplicationMessages;

public final class AvatarCropPage extends PageContent {
  private final ApplicationMessages app = GWT.create(ApplicationMessages.class);
  private final Runnable saved;
  private boolean busy;

  public AvatarCropPage(Element input, Runnable saved) {
    this.saved = saved;
    ProfileMessages msg = GWT.create(ProfileMessages.class);
    FlowPanel panel = new FlowPanel();
    initWidget(panel);
    panel.setStyleName("avatar-crop");
    setPageTitle(msg.cropTitle());
    panel.add(new HTML("<canvas></canvas>"));
    panel.add(new Label(msg.cropHelp()));
    HTML zoom = new HTML("<button type='button'></button><input type='range' min='1' value='1'><button type='button'></button>");
    zoom.setStyleName("crop-zoom");
    zoom.getElement().getFirstChildElement().setAttribute("aria-label", msg.zoomOut());
    zoom.getElement().getElementsByTagName("button").getItem(1).setAttribute("aria-label", msg.zoomIn());
    zoom.getElement().getElementsByTagName("input").getItem(0).setAttribute("aria-label", msg.zoom());
    panel.add(zoom);
    Button rotate = new Button();
    rotate.setStyleName("crop-rotate");
    rotate.setText(msg.rotate());
    panel.add(rotate);
    Button save = new Button();
    save.setStyleName("crop-save");
    save.setText(msg.save());
    save.setEnabled(false);
    save.addClickHandler(e -> save());
    panel.add(save);
    init(input, panel.getElement(), (int) setting("avatar.crop.size", 512, 96, 2048),
        setting("avatar.crop.quality", .9, .1, 1), setting("avatar.crop.maxZoom", 4, 2, 10),
        setting("avatar.crop.zoomIncrement", .25, .001, 1), setting("avatar.crop.zoomStep", .01, .001, 1));
  }

  private static double setting(String key, double fallback, double min, double max) {
    try {
      double value = Double.parseDouble(ResourcesManager.getParam(key));
      if (value >= min && value <= max) return value;
    } catch (NumberFormatException ignored) {
      // Existing installations may not yet have the crop settings.
    }
    return fallback;
  }

  private void save() {
    if (busy) return;
    if (!NetworkHelper.isOnline()) {
      Notification.alert(app.needToBeOnline());
      return;
    }
    busy = true;
    Notification.activityStartImmediately();
    AuthentificationManager auth = AuthentificationManager.getInstance();
    send(getElement(), ApplicationContext.path() + "/services/mobile/avatar",
        auth.getHeader(AuthentificationManager.XSTKN),
        auth.getHeader(AuthentificationManager.XSilverpeasSession), SpMobil.getUserToken());
  }

  private void finished(int code) {
    if (busy) Notification.activityStop();
    busy = false;
    if (!isVisible()) return;
    if (code == 204) {
      back();
      if (saved != null) saved.run();
    } else {
      if (code == -1) back();
      Notification.alert(code == -1 || code == 415 ? app.mediaNotSupportedError() :
          code == 413 ? app.maxUploadError() : code == 0 ? app.needToBeOnline() : app.systemError());
    }
  }

  @Override public boolean canLeave() { return !busy; }

  @Override public void stop() {
    dispose(getElement());
    if (busy) Notification.activityStop();
    busy = false;
    super.stop();
  }

  private native void init(Element input, Element root, int size, double quality, double maxZoom,
      double zoomIncrement, double zoomStep) /*-{
    var self = this, file = input.files[0], url = $wnd.URL.createObjectURL(file);
    input.value = '';
    var image = new $wnd.Image(), canvas = root.querySelector('canvas');
    var slider = root.querySelector('input'), save = root.querySelector('.crop-save');
    var pointers = {}, angle = 0, x = 0, y = 0, zoom = 1, ready = false;
    var request, stopped = false;
    slider.max = maxZoom;
    slider.step = zoomStep;
    canvas.width = canvas.height = size;
    var ctx = canvas.getContext('2d');
    function finish(code) {
      if (!stopped) self.@org.silverpeas.mobile.client.apps.profile.pages.AvatarCropPage::finished(I)(code);
    }
    // Positions are fractions of the square, independent of screen size and orientation.
    function draw() {
      if (!ready) return;
      var scale = zoom / Math.min(image.naturalWidth, image.naturalHeight);
      var w = image.naturalWidth * scale, h = image.naturalHeight * scale;
      var dx = ((angle % 2 ? h : w) - 1) / 2;
      var dy = ((angle % 2 ? w : h) - 1) / 2;
      x = Math.max(-dx, Math.min(dx, x));
      y = Math.max(-dy, Math.min(dy, y));
      ctx.fillStyle = '#fff';
      ctx.fillRect(0, 0, size, size);
      ctx.save();
      ctx.translate((.5 + x) * size, (.5 + y) * size);
      ctx.rotate(angle * Math.PI / 2);
      ctx.imageSmoothingQuality = 'high';
      ctx.drawImage(image, -w * size / 2, -h * size / 2, w * size, h * size);
      ctx.restore();
      slider.value = zoom;
    }
    function change(next, fromX, fromY, toX, toY) {
      var z = Math.max(1, Math.min(maxZoom, next));
      x = toX + (x - fromX) * z / zoom;
      y = toY + (y - fromY) * z / zoom;
      zoom = z;
      draw();
    }
    function center(value) { change(value, 0, 0, 0, 0); }
    slider.oninput = function() { center(Number(slider.value)); };
    slider.previousElementSibling.onclick = function() { center(zoom - zoomIncrement); };
    slider.nextElementSibling.onclick = function() { center(zoom + zoomIncrement); };
    root.querySelector('.crop-rotate').onclick = function() {
      var old = x;
      x = -y;
      y = old;
      angle = (angle + 1) % 4;
      draw();
    };
    function point(e) {
      var rect = canvas.getBoundingClientRect();
      return {x:(e.clientX - rect.left) / rect.width - .5, y:(e.clientY - rect.top) / rect.height - .5};
    }
    function gesture() {
      var ids = Object.keys(pointers), a = pointers[ids[0]], b = pointers[ids[1]] || a;
      return {x:(a.x + b.x)/2, y:(a.y + b.y)/2, d:Math.hypot(a.x-b.x, a.y-b.y)};
    }
    canvas.onpointerdown = function(e) {
      if (!ready || Object.keys(pointers).length >= 2) return;
      canvas.setPointerCapture(e.pointerId);
      pointers[e.pointerId] = point(e);
    };
    canvas.onpointermove = function(e) {
      if (!pointers[e.pointerId]) return;
      var prev = gesture();
      pointers[e.pointerId] = point(e);
      var now = gesture();
      change(prev.d ? zoom * now.d / prev.d : zoom, prev.x, prev.y, now.x, now.y);
    };
    canvas.onpointerup = canvas.onpointercancel = canvas.onlostpointercapture = function(e) {
      delete pointers[e.pointerId];
    };
    root.disposeCrop = function() {
      stopped = true;
      if (request) request.abort();
      image.onload = image.onerror = null;
      $wnd.URL.revokeObjectURL(url);
      image.src = '';
      canvas.width = canvas.height = 0;
    };
    root.sendCrop = function(endpoint, token, session, userToken) {
      canvas.toBlob(function(blob) {
        if (stopped) return;
        if (!blob) { finish(500); return; }
        var body = new $wnd.FormData();
        body.append('upload_file0', blob, 'avatar.jpg');
        request = new $wnd.XMLHttpRequest();
        request.open('POST', endpoint, true);
        request.setRequestHeader('X-Silverpeas-Session', session);
        request.setRequestHeader('Authorization', 'Bearer ' + userToken);
        request.setRequestHeader('X-STKN', token);
        request.onloadend = $entry(function() { finish(request.status); });
        request.send(body);
      }, 'image/jpeg', quality);
    };
    image.onload = $entry(function() {
      if (!image.naturalWidth || !image.naturalHeight) { finish(-1); return; }
      ready = true;
      draw();
      save.disabled = false;
    });
    image.onerror = $entry(function() { finish(-1); });
    image.src = url;
  }-*/;

  private static native void send(Element root, String url, String token, String session, String userToken) /*-{
    root.sendCrop(url, token, session, userToken);
  }-*/;

  private static native void dispose(Element root) /*-{
    if (root.disposeCrop) root.disposeCrop();
  }-*/;
}
