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

package org.silverpeas.mobile.client.apps.sharesbox.pages;

import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;

enum ShareFilter {
  NEVER_DOWNLOADED, EXPIRING, EXHAUSTED, PROTECTED;

  boolean matches(TicketDTO ticket, boolean active, long now, int days) {
    switch (this) {
      case NEVER_DOWNLOADED:
        return TicketDTO.supportsDownloadLimit(ticket.getSharedObjectType())
            && "0".equals(ticket.getNbAccess());
      case EXPIRING:
        if (!active || ticket.getEndDate() == null) return false;
        long remaining = Long.parseLong(ticket.getEndDate()) - now;
        return remaining > 0 && remaining <= days * 86_400_000L;
      case EXHAUSTED:
        if (ticket.getNbAccessMax() == null || ticket.getNbAccess() == null) return false;
        int maximum = Integer.parseInt(ticket.getNbAccessMax());
        return maximum > 0 && Integer.parseInt(ticket.getNbAccess()) >= maximum;
      case PROTECTED:
        return ticket.isCodeProtected();
      default:
        return false;
    }
  }
}
