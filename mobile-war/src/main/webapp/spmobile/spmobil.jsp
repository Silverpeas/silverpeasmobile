<%@ page import="com.fasterxml.jackson.databind.ObjectMapper" %>
<%@ page import="org.silverpeas.core.admin.domain.DomainType" %>
<%@ page import="org.silverpeas.core.admin.domain.DomainTypeRegistry" %>
<%@ page import="org.silverpeas.core.security.session.SessionInfo" %>
<%@ page import="org.silverpeas.core.security.session.SessionManagement" %>
<%@ page import="org.silverpeas.core.security.session.SessionManagementProvider" %>
<%@ page import="org.silverpeas.core.security.token.synchronizer.SynchronizerToken" %>
<%@ page import="org.silverpeas.kernel.bundle.LocalizationBundle" %>
<%@ page import="org.silverpeas.kernel.bundle.ResourceLocator" %>
<%@ page import="org.silverpeas.core.util.URLUtil" %>
<%@ page import="org.silverpeas.mobile.server.helpers.ResourceBundleHelper" %>
<%@ page import="java.util.Map" %>
<%@ page import="org.silverpeas.kernel.bundle.SettingBundle" %>
<%@ page import="org.silverpeas.bridge.MobilFilter" %>
<%@ page import="java.net.URLDecoder" %>
<%@ page import="java.nio.charset.StandardCharsets" %>

<%--
  ~ Copyright (C) 2000 - 2025 Silverpeas
  ~ This program is free software: you can redistribute it and/or modify
  ~ it under the terms of the GNU Affero General Public License as
  ~ published by the Free Software Foundation, either version 3 of the
  ~ License, or (at your option) any later version.
  ~
  ~ As a special exception to the terms and conditions of version 3.0 of
  ~ the GPL, you may redistribute this Program in connection with Free/Libre
  ~ Open Source Software ("FLOSS") applications as described in Silverpeas's
  ~ FLOSS exception.  You should have received a copy of the text describing
  ~ the FLOSS exception, and it is also available here:
  ~ "http://www.silverpeas.org/docs/core/legal/floss_exception.html"
  ~
  ~ This program is distributed in the hope that it will be useful,
  ~ but WITHOUT ANY WARRANTY; without even the implied warranty of
  ~ MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
  ~ GNU Affero General Public License for more details.
  ~
  ~ You should have received a copy of the GNU Affero General Public License
  ~ along with this program.  If not, see <http://www.gnu.org/licenses/>.
  --%>

<%@ page import="org.silverpeas.mobile.server.servlets.MobileVersion" %>
<%@ page import="org.silverpeas.mobile.server.servlets.ManifestServlet" %>
<%
  String mobileVersion = MobileVersion.get(application);
  if ("true".equals(request.getParameter("appVersion"))) {
    response.setContentType("text/plain;charset=UTF-8");
    response.setHeader("Cache-Control", "no-store");
    out.clearBuffer();
    out.print(mobileVersion);
    return;
  }
%>
<!doctype html>
<html>
<head>
  <meta http-equiv="content-type" content="text/html; charset=UTF-8"/>
  <meta name="robots" content="noindex">
  <style>
    #sp-biometric-retry {
      position: fixed;
      z-index: 2147483647;
      top: 50%;
      left: 50%;
      transform: translate(-50%, -50%);
      padding: 14px 28px;
      border: 0;
      border-radius: 0;
      background: var(--main-color, #7eb73b);
      color: #111;
      font: 600 16px sans-serif;
    }
    html[data-biometric-locked] body {
      filter: blur(16px) !important;
      -webkit-filter: blur(16px) !important;
      pointer-events: none !important;
      user-select: none !important;
      -webkit-user-select: none !important;
    }
  </style>
  <meta name="viewport"
        content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=0"/>

  <meta name="mobile-web-app-capable" content="yes">
  <meta name="HandheldFriendly" content="true">
  <meta name="apple-mobile-web-app-capable" content="yes"/>
  <meta name="apple-mobile-web-app-status-bar-style" content="default"/>
  <script src="pwa-install.js"></script>
  <link rel="manifest" href="manifest.json">
  <link rel="web-app-origin-association" href="web-app-origin-association">

  <%
    String l = request.getHeader("Accept-Language");
    String appUrl = URLUtil.getApplicationURL();
    if (l != null && !l.isEmpty()) {

      l = l.substring(0, 2);
      if (!l.equalsIgnoreCase("fr")) {
        l = "en";
      }
    } else {
      l = "en";
    }

    boolean offlineShell = "true".equals(request.getParameter("offlineShell"));
    String loginPage = request.getParameter("forceLoginPage");
    boolean displayLoginPage = false;
    if (loginPage != null && loginPage.equalsIgnoreCase("true")) {
      displayLoginPage = true;
    }

    // SSO case
    SynchronizerToken token =
        (SynchronizerToken) ((HttpServletRequest) request).getSession().getAttribute("X-STKN");
    LocalizationBundle resourceGeneralLook =
        ResourceLocator.getLocalizationBundle("org.silverpeas.lookAndFeel.generalLook", l);
    String ssoPath = resourceGeneralLook.getString("login.sso.path");
    if (!displayLoginPage && token == null && (DomainTypeRegistry.get().exists(DomainType.GOOGLE) ||
        DomainTypeRegistry.get().exists(DomainType.SCIM)) &&
        (ssoPath != null && !ssoPath.isEmpty())) {
      if (!ssoPath.startsWith("/")) {
        ssoPath = "/" + ssoPath;
      }
      ssoPath = appUrl + ssoPath;
      response.sendRedirect(ssoPath);
    } else {
      session.removeAttribute(MobilFilter.SESSION_PARAMS_KEY);
    }

    if (!offlineShell && token != null) {
      out.print("<meta name='sp_token' content='" + token.getValue() + "'/>");

      SessionManagement sessionManagement = SessionManagementProvider.getSessionManagement();
      SessionInfo sessionInfo = sessionManagement.validateSession(session.getId());
      out.print("<meta name='sp_session' content='" + sessionInfo.getSessionId() + "'/>");

    }

    LocalizationBundle resourceLabels =
        ResourceLocator.getLocalizationBundle("org.silverpeas.mobile.multilang.mobileBundle", l);
    Map<String, String> map = ResourceBundleHelper.convertResourceBundleToMap(resourceLabels);
    String jsonLabels = new ObjectMapper().writeValueAsString(map);

    LocalizationBundle resource =
        ResourceLocator.getLocalizationBundle("org.silverpeas.mobile.mobileSettings", l);
    Map<String, String> mapConfig = ResourceBundleHelper.convertResourceBundleToMap(resource);
    mapConfig.put("comments.admin", Boolean.toString(ResourceLocator.getSettingBundle(
        "org.silverpeas.util.comment.Comment").getBoolean("AdminAllowedToUpdate", true)));

    mapConfig.remove("push.notification.contact");
    String reportRecipient = mapConfig.remove("error.report.email");
    if (reportRecipient == null || reportRecipient.isBlank()) {
      mapConfig.put("error.report.enabled", "false");
    }
    java.util.Properties build = new java.util.Properties();
    try (java.io.InputStream in = application.getResourceAsStream("/WEB-INF/classes/spmobile-build.properties")) {
      if (in != null) build.load(in);
    }
    for (String key : build.stringPropertyNames()) mapConfig.put("build." + key, build.getProperty(key));

    // Use the Core palette when the optional mobile override is absent or invalid.
    String palette = mapConfig.get("calendar.colors");
    if (palette == null || !palette.matches("\\s*#[0-9a-fA-F]{6}(\\s*,\\s*#[0-9a-fA-F]{6})*\\s*")) {
      SettingBundle calendarSettings =
          ResourceLocator.getSettingBundle("org.silverpeas.calendar.settings.calendar");
      mapConfig.put("calendar.colors", calendarSettings.getString("calendar.ui.colors", ""));
    }

    org.apache.commons.lang3.tuple.Pair<Integer, org.silverpeas.core.date.TimeUnit> defaultReminder =
        org.silverpeas.core.reminder.ReminderSettings.getDefaultReminder();
    mapConfig.put("calendar.default.reminder",
        defaultReminder.getLeft().toString() + defaultReminder.getRight().name());

    // Trusted device is a global authentication setting, not a mobile-specific setting.
    SettingBundle authenticationSettings =
        ResourceLocator.getSettingBundle("org.silverpeas.authentication.settings.authenticationSettings");
    mapConfig.put("twoFactorTrustedDeviceEnabled",
        authenticationSettings.getString("twoFactorTrustedDeviceEnabled", "false"));

    mapConfig.put("manifest.name", ManifestServlet.applicationName(application,
        resourceLabels.getString("shortcut_title")));
    // Discussion is optional. Its provider returns the same validated values as the desktop.
    Object provider = application.getAttribute("org.silverpeas.components.discussion.clientSettings");
    if (provider instanceof java.util.function.Supplier<?>) {
      Object values = ((java.util.function.Supplier<?>) provider).get();
      if (values instanceof Map<?, ?>) {
        ((Map<?, ?>) values).forEach((key, value) -> mapConfig.put(key.toString(), value.toString()));
      }
    }
    mapConfig.put("serverUrl", URLUtil.getServerURL(request));
    mapConfig.put("localServerUrl", URLUtil.getLocalServerURL(request));
    mapConfig.put("applicationPath", appUrl);
    // Resolve the version shipped by Core, including deployments in an unexploded WAR.
    java.util.Set<String> vendors = application.getResourcePaths("/util/javaScript/richEditor/vendor/");
    if (vendors != null) {
      vendors.stream().filter(path -> path.matches(".*/markdown-it-[0-9.]+min[.]js"))
          .sorted().findFirst().ifPresent(path -> mapConfig.put("markdownScript", appUrl + path));
    }

    String jsonParams = new ObjectMapper().writeValueAsString(mapConfig).replace("<", "\\u003c");
    
    String nocache = resource.getString("nocache");
    if (nocache.equalsIgnoreCase("true")) {
      response.setHeader("Clear-Site-Data", "\"cache\", \"storage\"");
    }
    Cookie[] cookies = request.getCookies();
    if (!offlineShell && cookies != null) {
      for (int i = 0; i < cookies.length; i++) {
        Cookie cookie = cookies[i];
        if (cookie.getName().equalsIgnoreCase("svpLogin")) {
          out.print("<input type='hidden' id='svpLogin' value='" + URLDecoder.decode(cookie.getValue(), StandardCharsets.UTF_8.toString()) + "'>");
        }
        if (cookie.getName().equalsIgnoreCase("defaultDomain")) {
          out.print("<input type='hidden' id='defaultDomain' value='" + URLDecoder.decode(cookie.getValue(), StandardCharsets.UTF_8.toString()) + "'>");
        }
      }
    }
  %>

  <meta name="gwt:property" content="locale=<%=l%>">

  <link rel="apple-touch-icon" href="<%= resource.getString("apple-touch-icon")%>"/>
  <link rel="apple-touch-icon" sizes="72x72"
        href="<%= resource.getString("apple-touch-icon72x72")%>"/>
  <link rel="apple-touch-icon" sizes="114x114"
        href="<%= resource.getString("apple-touch-icon114x114")%>"/>
  <link rel="shortcut icon" sizes="196x196"
        href="<%= resource.getString("shortcut_icon196x196")%>"/>
  <link rel="shortcut icon" sizes="128x128"
        href="<%= resource.getString("shortcut_icon128x128")%>"/>

  <title><%= resourceLabels.getString("shortcut_title")%>
  </title>
  <script>
    var labels = <% out.println(jsonLabels); %>;
    var params = <% out.println(jsonParams); %>;

    // Protect the first paint, before the GWT application renders any content.
    if (String(params["authentification.biometrics"]).toLowerCase() === "true") {
      try {
        if (window.localStorage.getItem("localCredential") !== null) {
          document.documentElement.setAttribute("data-biometric-locked", "");
        }
      } catch (e) {
        // Keep the content protected if credential storage cannot be read.
        document.documentElement.setAttribute("data-biometric-locked", "");
      }
    }

    function resize() {
      var windowHeight = window.innerHeight;
      document.body.style.height = windowHeight + "px";
    }
    function navigate(url) {
      window.navigateTo(url);
    }
  </script>
  <meta name="gwt:onLoadErrorFn" content="window.spOffline && window.spOffline.recoverModule">
  <script src="error-report.js?v=<%=mobileVersion%>" data-version="<%=mobileVersion%>"></script>
  <script src="biometric-lock.js"></script>
  <script src="refresh-guard.js"></script>
  <script src="app-update.js" data-version="<%=mobileVersion%>"></script>
  <script src="offline.js"></script>
  <script src="ticket-share.js"></script>
  <script src="spmobile-viewer.js"></script>
  <script src="app-qr.js"></script>
  <script src="document-scan.js?v=4"></script>
  <link rel="stylesheet" href="config.css">
  <link rel="stylesheet" href="document-scan.css?v=4">
  <script type="text/javascript" src="<%=appUrl%>/spmobile/spmobile.nocache.js"></script>
  <script type="text/javascript" src="<%=appUrl%>/spmobile/ckeditor/ckeditor.js"></script>
  <link  href="<%=appUrl%>/spmobile/cropjs/cropper.min.css" rel="stylesheet">
  <script type="text/javascript" src="<%=appUrl%>/spmobile/cropjs/cropper.min.js"></script>
  <script type="text/javascript" src="<%=appUrl%>/spmobile/cropjs/spmobilecropper.js"></script>

  <%
    String css = resource.getString("styleSheet");
    if (css != null && !css.isEmpty()) {
      out.println("<link rel='stylesheet' type='text/css' href='" + css + "'>");
    }
  %>


</head>
<body class="ui-panel-wrapper ui-page-theme-a csspinner traditional" onload="resize();">
<%
  String fullSsoPath = "";
  if (!ssoPath.trim().isEmpty()) {
    fullSsoPath = request.getRequestURL().toString();
    fullSsoPath = fullSsoPath.replace("/spmobile/spmobil.jsp", "");
    fullSsoPath = fullSsoPath + ssoPath;
  }
%>
<input type="hidden" id="ssoPath" value="<%=fullSsoPath%>">
<div id="oneinch"
     style="position: absolute;padding: 0;visibility: hidden;width: 1in;height: 1in;"></div>

</body>

</html>
