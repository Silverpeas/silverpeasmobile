package org.silverpeas.mobile.shared.dto;

import jsinterop.base.JsPropertyMap;

import java.io.Serializable;

public class PropertyDTO implements Serializable {
    private String key;
    private String value;

    private String label;

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    private String section;

    public String getSection() {
        return section;
    }

    public void setSection(String section) {
        this.section = section;
    }

    private String formattedHtml;

    public String getFormattedHtml() {
        return formattedHtml;
    }

    public void setFormattedHtml(String formattedHtml) {
        this.formattedHtml = formattedHtml;
    }

    private String href;

    public String getHref() {
        return href;
    }

    public void setHref(String href) {
        this.href = href;
    }

    public static PropertyDTO fromJSON(JsPropertyMap<Object> json) {
        PropertyDTO dto = new PropertyDTO();
        dto.setKey((String) json.get("key"));
        dto.setValue((String) json.get("value"));
        dto.setLabel((String) json.get("label"));
        dto.setSection((String) json.get("section"));
        dto.setFormattedHtml((String) json.get("formattedHtml"));
        dto.setHref((String) json.get("href"));
        return dto;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }
    public JsPropertyMap<Object> toJSON() {
        JsPropertyMap<Object> json = JsPropertyMap.of();
        json.set("key", key);
        json.set("value", value);
        if (label != null) json.set("label", label);
        if (section != null) json.set("section", section);
        if (formattedHtml != null) json.set("formattedHtml", formattedHtml);
        if (href != null) json.set("href", href);
        return json;
    }
}
