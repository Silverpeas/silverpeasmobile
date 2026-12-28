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

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;
import org.silverpeas.core.admin.user.model.UserFull;
import org.silverpeas.core.contribution.content.form.Field;
import org.silverpeas.core.contribution.content.form.FieldDisplayer;
import org.silverpeas.core.contribution.content.form.FieldTemplate;
import org.silverpeas.core.contribution.content.form.Form;
import org.silverpeas.core.contribution.content.form.PagesContext;
import org.silverpeas.core.contribution.content.form.TypeManager;
import org.silverpeas.core.contribution.template.publication.PublicationTemplateManager;
import org.silverpeas.kernel.bundle.LocalizationBundle;
import org.silverpeas.kernel.logging.SilverLogger;
import org.silverpeas.mobile.shared.dto.DetailUserDTO;
import org.silverpeas.mobile.shared.dto.PropertyDTO;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class DirectoryFields {
  private static final Safelist FORMATTING = Safelist.none()
      .addTags("p", "br", "b", "strong", "em", "i", "u", "s", "ul", "ol", "li", "blockquote",
          "pre", "code", "a", "div", "sub", "sup")
      .addAttributes("a", "href").addProtocols("a", "href", "https", "http", "mailto")
      .addEnforcedAttribute("a", "rel", "noopener noreferrer");

  private DirectoryFields() {
  }

  // A null selection denotes the full profile. An empty list means no optional list fields.
  public static void populate(DetailUserDTO dto, UserFull user, String viewerId, String language,
      LocalizationBundle labels, List<String> selection) {
    if (selection != null && selection.isEmpty()) return;
    Map<String, String> domain = new TreeMap<>(user.getDefinedDomainValues());
    List<PropertyDTO> properties = new ArrayList<>();
    for (String key : domain.keySet()) {
      if (selection != null && !selection.contains(key)) continue;
      String label = labels.keySet().contains(key) ? labels.getString(key) : key;
      PropertyDTO property = format(key, label, domain.get(key), false);
      if (property != null) properties.add(property);
    }
    PagesContext context = PagesContext.getDirectoryContext(user.getId(), viewerId, language);
    context.setDomainId(user.getDomainId());
    Form form = PublicationTemplateManager.getInstance().getDirectoryForm(context, true);
    appendForm(dto, form, context, selection, properties);
  }

  public static void appendForm(DetailUserDTO dto, Form form, PagesContext context,
      List<String> selection, List<PropertyDTO> properties) {
    if (form != null && form.getData() != null) {
      boolean first = true;
      for (FieldTemplate field : form.getFieldTemplates()) {
        String key = field.getFieldName();
        if (field.isHidden() || (selection != null && !selection.contains(key))) continue;
        try {
          PropertyDTO property = render(form, field, context);
          if (property != null) {
            if (first && selection == null) property.setSection(form.getTitle());
            properties.add(property);
            first = false;
          }
        } catch (Exception ex) {
          SilverLogger.getLogger(DirectoryFields.class).error(ex);
        }
      }
    }
    if (selection != null) {
      properties.sort(java.util.Comparator.comparingInt(p -> selection.indexOf(p.getKey())));
    }
    for (PropertyDTO property : properties) {
      dto.addPropertyLabel(property.getKey(), property.getLabel());
    }
    dto.setProperties(properties);
  }

  private static PropertyDTO render(Form form, FieldTemplate template, PagesContext context)
      throws Exception {
    String key = template.getFieldName();
    boolean rich = "wysiwyg".equals(template.getDisplayerName());
    boolean date = "date".equals(template.getTypeName());
    FieldDisplayer<Field> displayer = date ? null : TypeManager.getInstance().getDisplayer(
        template.getTypeName(), rich ? "wysiwyg" : "simpletext");
    List<String> values = new ArrayList<>();
    for (int i = 0; i < template.getMaximumNumberOfOccurrences(); i++) {
      Field field = form.getData().getField(key, i);
      if (field == null || field.isNull()) continue;
      if (date) {
        String value = field.getValue(context.getLanguage());
        if (value != null && !value.isBlank()) values.add(value);
        continue;
      }
      StringWriter output = new StringWriter();
      displayer.display(new PrintWriter(output), field, template, context);
      String value = output.toString().trim();
      if (!value.isEmpty()) values.add(value);
    }
    return format(key, template.getLabel(context.getLanguage()), String.join("<br>", values), rich);
  }

  static PropertyDTO format(String key, String label, String markup, boolean rich) {
    if (markup == null || markup.isBlank()) return null;
    String html = rich ? Jsoup.clean(markup, "", FORMATTING,
        new Document.OutputSettings().prettyPrint(false)) : markup;
    String text = Jsoup.parseBodyFragment(html).body().wholeText().replace('\u00a0', ' ').strip();
    if (text.isEmpty()) return null;
    PropertyDTO property = new PropertyDTO();
    property.setKey(key);
    property.setLabel(label == null || label.isBlank() ? key : label);
    property.setValue(text);
    if (rich) {
      property.setFormattedHtml(html);
    } else if (text.matches("(?i)https?://[^\\s<>]+")) {
      property.setHref(text);
    } else if (text.matches("[^\\s@:?&#]+@[^\\s@:?&#]+\\.[^\\s@:?&#]+")) {
      property.setHref("mailto:" + text);
    } else if (text.matches("\\+?[0-9][0-9 ().-]{5,}[0-9]") && text.replaceAll("\\D", "").length() >= 9) {
      property.setHref("tel:" + text.replaceAll("[^+0-9]", ""));
    }
    return property;
  }
}
