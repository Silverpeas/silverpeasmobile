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

package org.silverpeas.mobile.client.common.network;

import com.google.gwt.core.client.JavaScriptObject;
import com.google.gwt.dom.client.Element;
import com.google.gwt.user.client.Command;
import org.silverpeas.mobile.client.SpMobil;
import com.google.gwt.user.client.ui.Anchor;
import org.silverpeas.mobile.client.common.mobil.MobilUtils;

/** GWT bridge to the shared upload and download transport. */
public final class FileTransferManager {
  private FileTransferManager() {}

  public static void download(Anchor link, String url, String name, long size, boolean cache) {
    link.setHref(url);
    bind(link.getElement(), name, size, cache);
  }

  public static void bind(Element link, String name, long size, boolean cache) {
    bindLink(link, name, (double) size, cache, MobilUtils.isIOS());
  }

  private static native void bindLink(Element link, String name, double size, boolean cache,
      boolean ios) /*-{
    $wnd.spTransfer.bind(link, {name:name, size:size, cache:cache, ios:ios});
  }-*/;

  public static void files(Element input, String url, String component, String field,
      String location, String success, Command refresh) {
    sendFiles(input, url, SpMobil.getUserToken(), component, field, location, success, refresh);
  }

  private static native void sendFiles(Element input, String url, String session,
      String component, String field, String location, String success, Command refresh) /*-{
    if (!input.files.length || $wnd.spTransfer.busy()) return;
    var data = new $wnd.FormData();
    data.append("componentId", component);
    data.append(field, location);
    for (var i = 0; i < input.files.length; i++) data.append("upload_file" + i, input.files[i]);
    input.value = "";
    var reload = $entry(function() { refresh.@com.google.gwt.user.client.Command::execute()(); });
    $wnd.spTransfer.send({url:url, data:data, session:session, success:success,
      verify:reload, done:function(ok) { if (ok) reload(); }});
  }-*/;

  public static native void form(String url, JavaScriptObject data, String session, String stkn, boolean onlineForm,
      Command saved) /*-{
    $wnd.spTransfer.send({url:url, data:data, session:session, stkn:stkn,
      bearer:onlineForm ? session : null, expectBoolean:onlineForm, success:onlineForm ? null : "action",
      done:$entry(function(ok) { if (ok) saved.@com.google.gwt.user.client.Command::execute()(); })});
  }-*/;

  public static native boolean busy() /*-{
    return !!($wnd.spTransfer && $wnd.spTransfer.busy());
  }-*/;
}
