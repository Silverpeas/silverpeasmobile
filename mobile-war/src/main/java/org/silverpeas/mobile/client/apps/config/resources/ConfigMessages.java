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

package org.silverpeas.mobile.client.apps.config.resources;

import com.google.gwt.i18n.client.Messages;

public interface ConfigMessages extends Messages {

  String title();
  String homePage();
  String display();
  String wakeLock();
  String fontSize();
  String points(int value);
  String tools();
  String shortcurts();
  String favorites();
  String events();
  String lastPublications();
  String lastNews();
  String filters();
  String grayscale();
  String sepia();
  String inverse();
  String standard();
  String notifications();
  String security();
  String about();
  String diagnostics();
  String blocksCount(int count);
  String pushOn();
  String pushOff();
  String displayHint();
  String unavailable();
  String bioOff();
  String bioOn();
  String after(String duration);
  String blocks();
  String homeHint();
  String device();
  String receive();
  String verification();
  String test();
  String pushHint();
  String pushContent();
  String pushPrivate();
  String pushSender();
  String pushDetailed();
  String pushWarning();
  String pushRestricted();
  String preview();
  String screen();
  String immediate();
  String minutes(int value);
  String seconds(int value);
  String authentication();
  String bioUnavailable();
  String biometrics();
  String bioHint();
  String unchanged();
  String autoLock();
  String inactivity();
  String delay();
  String delayHint();
  String versions();
  String checkUpdate();
  String checking();
  String current();
  String available();
  String failed();
  String share();
  String qr();
  String support();
  String build();
  String connection();
  String online();
  String offline();
  String supported();
  String navigation();
  String navigationHint();
  String navBar();
  String navSide();
  String navHint();
  String navReset();
  String navFavorites();
  String navDirectory();
  String navTasks();
  String navCustom(int number);
  String navSwap(String label);
  String navMove(String label);
  String navCancel();
  String navFixed();
  String navAdd();
  String navRemove();
  String navOrder();
  String navChoose();
  String navError();
}
