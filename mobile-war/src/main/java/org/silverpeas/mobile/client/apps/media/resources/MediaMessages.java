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

package org.silverpeas.mobile.client.apps.media.resources;

import com.google.gwt.i18n.client.Messages;

public interface MediaMessages extends Messages {
    String albums();
    String searchAlbums();
    String noAlbums();
    String noMatch();
    String noMedia();
    String oneMedia();
    String manyMedia(int count);
    String oneAlbum();
    String manyAlbums(int count);
    String filter();
    String allTypes();
    String photos();
    String videos();
    String audio();
    String streaming();
    String order();
    String byTitle();
    String byDate();
    String grid();
    String list();
    String info();
    String description();
    String filename();
    String weight();
    String definition();
    String author();
    String created();
    String updated();
    String previous();
    String next();
    String fullscreen();
    String fullscreenUnavailable();
    String exitFullscreen();
    String unavailable();
    String shareLink();
    String videoTitle();
    String streamTitle();
    String duration();
    String fileFormat();
    String source();
    String openSource(String site);
    String previousMedia();
    String nextMedia();
    String photoTitle();
    String title();

    String lastUpdate(String updateDate, String updater);

    String creation(String creationDate, String creator);

    String sizeK(String size);

    String sizeM(String size);

    String dimensions(String l, String h);

    String importMedia();

    String maxUploadError();

    String mediaNotSupportedError();

    String fileNotVerifiedError();

    String fileInfectedError();
}
