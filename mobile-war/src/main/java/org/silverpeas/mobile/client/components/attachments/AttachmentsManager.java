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

package org.silverpeas.mobile.client.components.attachments;

import org.silverpeas.mobile.client.common.network.FileTransferManager;
import org.silverpeas.mobile.shared.dto.FormFieldDTO;
import org.silverpeas.mobile.client.SpMobil;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import com.google.gwt.http.client.URL;
import com.google.gwt.user.client.ui.Anchor;
import org.silverpeas.mobile.client.pages.error.ErrorPage;
import org.silverpeas.mobile.client.common.navigation.UrlUtils;
import org.silverpeas.mobile.client.components.IframePage;

/**
 * @author svu
 */
public class AttachmentsManager {

  public static String viewerUrl(String id, String lang) {
    return ApplicationContext.path() + "/services/media/viewer/embed/pdf?documentId=" + URL.encodeQueryString(id)
        + "&documentType=attachment&language=" + URL.encodeQueryString(lang == null ? "" : lang)
        + "&embedPlayer=true";
  }

  public static void viewDocument(String id, String lang, String title) {
    ErrorPage.interaction("openAttachment", id);
    IframePage page = new IframePage(viewerUrl(id, lang));
    page.setPageTitle(title);
    page.show();
  }

  public static String url(String id, String instanceId, String lang, String name) {
    if (lang == null || lang.isEmpty()) lang = SpMobil.getUser().getLanguage();
    return UrlUtils.getAttachedFileLocation() + "componentId/" + URL.encodePathSegment(instanceId)
        + "/attachmentId/" + URL.encodePathSegment(id) + "/lang/" + URL.encodePathSegment(lang)
        + "/name/" + URL.encodePathSegment(name);
  }

  public static void formLink(FormFieldDTO data, Anchor link) {
    String name = data.getValue();
    if (data.getValueId() == null || data.getInstanceId() == null || name == null) return;
    String href = url(data.getValueId(), data.getInstanceId(), SpMobil.getUser().getLanguage(), name);
    FileTransferManager.download(link, href, name, data.getFileSize(), false);
  }

  public static void generateLink(String id, String instanceId, String lang, String title, long size, Anchor link) {
    if (id == null || instanceId == null || title == null) return;
    FileTransferManager.download(link, url(id, instanceId, lang, title), title, size, false);
    link.addClickHandler(event -> ErrorPage.interaction("downloadAttachment", id));
  }
}
