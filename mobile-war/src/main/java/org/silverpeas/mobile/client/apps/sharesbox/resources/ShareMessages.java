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

package org.silverpeas.mobile.client.apps.sharesbox.resources;

import com.google.gwt.i18n.client.Messages;

public interface ShareMessages extends Messages {
    String title();
    String shareOf();
    String delete();


    String deleteConfirmation();

    String creationDate();

    String name();

    String nbAccess();

    String link();

    String active();
    String created();
    String copy();
    String nativeShare();
    String copied();
    String manualCopy();
    String shareFailed();
    String edit();
    String editTitle();
    String expires();
    String permanent();
    String temporary();
    String status();
    String expired();
    String exhausted();
    String unavailable();
    String confirmOne();
    String save();
    String limit();
    String protect();
    String generate();
    String code();
    String copyCode();
    String shareCode();
    String codeCopied();
    String invalidCode();
    String keepCode();
    String removeCode();
    String protectedLink();
    String unprotectedLink();
    String protection();
    String sendSeparately();
    String codeShareFailed();
    String fileLimitHint();
    String noLimitHint();
    String positiveLimit();
    String invalidDate();
    String invalidLimit();
}
