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

package org.silverpeas.mobile.server.services.helpers;

import org.junit.jupiter.api.Test;
import org.silverpeas.mobile.shared.dto.PropertyDTO;

import static org.junit.jupiter.api.Assertions.*;

class DirectoryFieldsTest {
  private PropertyDTO plain(String value) {
    return DirectoryFields.format("field", "Label", value, false);
  }

  @Test
  void decodesOnceAndKeepsLineBreaksAndLiteralSlashes() {
    PropertyDTO value = plain("Études &amp; qualit&eacute;<br/>A / B<br>2 &lt; 4");
    assertEquals("Études & qualité\nA / B\n2 < 4", value.getValue());
    assertNull(value.getFormattedHtml());
    assertEquals("&lt;", plain("&amp;lt;").getValue());
  }

  @Test
  void omitsBlankFields() {
    assertNull(plain(null));
    assertNull(plain(" <br> &nbsp; "));
    assertNull(DirectoryFields.format("bio", null, "<p><br></p>", true));
  }

  @Test
  void keepsOnlyAllowedFormatting() {
    PropertyDTO bio = DirectoryFields.format("bio", null,
        "<p class='x'>Expertise <strong>mobile</strong></p><script>ignore</script>", true);
    assertEquals("<p>Expertise <strong>mobile</strong></p>", bio.getFormattedHtml());
    assertEquals("bio", bio.getLabel());
    assertNull(plain("javascript:ignored").getHref());
  }

  @Test
  void linksContactsButNotDatesOrMultilineText() {
    assertEquals("tel:+33123456789", plain("+33 1 23 45 67 89").getHref());
    assertEquals("mailto:alice@example.org", plain("alice@example.org").getHref());
    assertEquals("https://example.org/", plain("https://example.org/").getHref());
    assertNull(plain("15/03/2024").getHref());
    assertNull(plain("https://example.org/<br>Autre").getHref());
  }
}
