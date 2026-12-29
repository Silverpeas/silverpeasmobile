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

import org.junit.jupiter.api.Test;
import org.silverpeas.mobile.shared.dto.tickets.TicketDTO;
import static org.junit.jupiter.api.Assertions.*;

class ShareFilterTest {
  private final TicketDTO ticket = new TicketDTO();

  @Test void onlyCountDownloadsForFiles() {
    ticket.setNbAccess("0");
    ticket.setSharedObjectType("Publication");
    assertFalse(ShareFilter.NEVER_DOWNLOADED.matches(ticket, true, 0, 7));
    ticket.setSharedObjectType("Attachment");
    assertTrue(ShareFilter.NEVER_DOWNLOADED.matches(ticket, true, 0, 7));
    ticket.setNbAccess("1");
    assertFalse(ShareFilter.NEVER_DOWNLOADED.matches(ticket, true, 0, 7));
  }

  @Test void expiryRequiresActiveTicketInsideWindow() {
    assertFalse(ShareFilter.EXPIRING.matches(ticket, true, 0, 7));
    ticket.setEndDate("86400001");
    assertFalse(ShareFilter.EXPIRING.matches(ticket, true, 0, 1));
    assertTrue(ShareFilter.EXPIRING.matches(ticket, true, 1, 1));
    assertFalse(ShareFilter.EXPIRING.matches(ticket, false, 1, 7));
    assertFalse(ShareFilter.EXPIRING.matches(ticket, true, 86400001, 7));
  }

  @Test void quotaAndProtectionAreIndependent() {
    ticket.setNbAccess("2");
    ticket.setNbAccessMax("-1");
    assertFalse(ShareFilter.EXHAUSTED.matches(ticket, true, 0, 7));
    ticket.setNbAccessMax("2");
    assertTrue(ShareFilter.EXHAUSTED.matches(ticket, false, 0, 7));
    assertFalse(ShareFilter.PROTECTED.matches(ticket, false, 0, 7));
    ticket.setCodeProtected(true);
    assertTrue(ShareFilter.PROTECTED.matches(ticket, false, 0, 7));
  }
}
