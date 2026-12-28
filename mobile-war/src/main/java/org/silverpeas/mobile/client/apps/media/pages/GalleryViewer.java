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

package org.silverpeas.mobile.client.apps.media.pages;

import com.google.gwt.core.client.GWT;
import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.apps.media.pages.widgets.MediaItem;
import org.silverpeas.mobile.client.apps.media.resources.MediaMessages;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.media.PhotoDTO;

import com.google.gwt.user.client.Command;
import org.silverpeas.mobile.client.apps.documents.pages.NativeFileShare;
import org.silverpeas.mobile.client.apps.documents.resources.DocumentsMessages;
import org.silverpeas.mobile.client.apps.favorites.pages.widgets.AddToFavoritesButton;
import org.silverpeas.mobile.client.apps.notifications.pages.widgets.NotifyButton;
import org.silverpeas.mobile.client.common.Html5Utils;
import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.client.common.navigation.ApplicationContext;
import org.silverpeas.mobile.client.common.navigation.LinksManager;
import org.silverpeas.mobile.client.components.base.ActionItem;
import org.silverpeas.mobile.client.components.base.ActionsMenu;
import org.silverpeas.mobile.shared.dto.ContentsTypes;
import org.silverpeas.mobile.shared.dto.notifications.NotificationDTO;
import java.util.ArrayList;
import java.util.List;

public final class GalleryViewer extends PageContent {
  private final MediaMessages msg = GWT.create(MediaMessages.class);
  private final DocumentsMessages files = GWT.create(DocumentsMessages.class);
  private final List<PhotoDTO> photos;
  private final List<ActionItem> actions = new ArrayList<>();
  private final FlowPanel stage = new FlowPanel();
  private final Label caption = new Label();
  private final Label error = new Label(msg.unavailable());
  private final Button prev = new Button(), next = new Button();
  private int index;
  private final FlowPanel track = new FlowPanel();

  public static void open(App app, List<PhotoDTO> items, PhotoDTO selected) {
    GalleryViewer viewer = new GalleryViewer(items, selected);
    viewer.setApp(app);
    viewer.show();
    viewer.display(0);
  }

  private GalleryViewer(List<PhotoDTO> items, PhotoDTO selected) {
    photos = new ArrayList<>(items);
    index = photos.indexOf(selected);
    FlowPanel panel = new FlowPanel();
    initWidget(panel);
    panel.setStyleName("gallery-viewer");
    stage.setStyleName("gallery-stage");
    caption.setStyleName("gallery-caption");
    prev.setStyleName("gallery-prev");
    next.setStyleName("gallery-next");
    prev.getElement().setAttribute("aria-label", msg.previous());
    next.getElement().setAttribute("aria-label", msg.next());
    prev.addClickHandler(e -> slide(stage.getElement(), -1));
    next.addClickHandler(e -> slide(stage.getElement(), 1));
    stage.add(track);
    track.setStyleName("gallery-track");
    panel.add(stage);
    panel.add(error);
    panel.add(prev);
    panel.add(next);
    panel.add(caption);
    setPageTitle(position());
  }

  private String position() {
    return (index + 1) + " / " + photos.size();
  }

  static String preview(PhotoDTO photo) {
    return photo.getDataPhoto().replace("resolution=SMALL", "resolution=PREVIEW");
  }

  private void display(int step) {
    if (!isVisible() || index + step < 0 || index + step >= photos.size()) return;
    index += step;
    PhotoDTO photo = photos.get(index);
    setPageTitle(position());
    prev.setVisible(index > 0);
    next.setVisible(index + 1 < photos.size());
    caption.setText(MediaItem.title(photo));
    error.setVisible(false);
    track.clear();
    if (index > 0) addNeighbour(-1);
    FlowPanel current = new FlowPanel();
    current.setStyleName("gallery-slide");
    track.add(current);
    Image image = new Image();
    image.setAltText(MediaItem.title(photo));
    image.addErrorHandler(e -> {
      if (image.isAttached()) error.setVisible(true);
    });
    current.add(image);
    if (index + 1 < photos.size()) addNeighbour(1);
    image.setUrl(preview(photo));
    gestures(image.getElement(), photo.getDownload() ? preview(photo).replace("resolution=PREVIEW", "resolution=ORIGINAL") : null,
        settings.maxZoom, settings.doubleTapZoom, settings.tapDelay, settings.swipeDistance,
        settings.moveDistance, settings.slideDuration, index > 0, index + 1 < photos.size());
    configureActions(photo);
  }

  private void addNeighbour(int step) {
    FlowPanel slide = new FlowPanel();
    slide.setStyleName(step < 0 ? "gallery-slide gallery-before" : "gallery-slide gallery-after");
    slide.getElement().setAttribute("aria-hidden", "true");
    Image image = new Image(preview(photos.get(index + step)));
    image.setAltText("");
    slide.add(image);
    track.add(slide);
  }

  private static native void slide(com.google.gwt.dom.client.Element stage, int step) /*-{
    stage.gallerySlide(step);
  }-*/;

  private static native void rotate(com.google.gwt.dom.client.Element stage) /*-{
    stage.galleryRotate();
  }-*/;

  private void menu(ActionItem action) {
    actions.add(action);
    addActionMenu(action);
  }

  private void configureActions(PhotoDTO photo) {
    for (ActionItem action : actions) removeActionMenu(action);
    actions.clear();
    clearActions();
    Action rotation = new Action("gallery-rotate", msg.rotateView(), () -> rotate(stage.getElement()));
    rotation.link.setStyleName("gallery-rotate-button");
    rotation.link.setTitle(msg.rotateView());
    rotation.link.getElement().setAttribute("aria-label", msg.rotateView());
    addActionShortcut(rotation);
    Action info = new Action("gallery-info", msg.info(), () -> new PhotoPage(this, photo).show());
    info.link.setStyleName("gallery-info-button");
    addActionShortcut(info);

    String title = MediaItem.title(photo);
    AddToFavoritesButton favorite = new AddToFavoritesButton();
    favorite.init(photo.getInstance(), photo.getId(), ContentsTypes.Media.name(), title);
    menu(favorite);
    String permalink = LinksManager.createMediaPermalink(photo.getId());
    if (Html5Utils.canShare(title, title, permalink)) {
      menu(new Action("gallery-link", msg.shareLink(), () -> Html5Utils.share(title, title, permalink)));
    }
    if (getApp().getApplicationInstance().getNotifiable()) {
      NotifyButton notify = new NotifyButton();
      notify.init(photo.getInstance(), photo.getId(), NotificationDTO.TYPE_PHOTO, title, title);
      menu(notify);
    }
    if (!photo.getDownload()) return;
    String url = ApplicationContext.path() + "/services/spmobile/MediaAction?action=view&id="
        + photo.getId() + "&instanceId=" + photo.getInstance();
    Action download = new Action("gallery-download", files.downloadFile(), null);
    download.link.setHref(url);
    download.link.getElement().setAttribute("download", photo.getName());
    menu(download);
    if (NativeFileShare.supports(photo.getName(), photo.getMimeType())) {
      NativeFileShare share = new NativeFileShare(this, photo.getName(), photo.getMimeType(), url, photo.getDownload());
      menu(new Action("gallery-share", files.shareFileCopy(), share::start));
    }
  }

  private static final class Action extends ActionItem {
    final Anchor link;
    Action(String id, String label, Command command) {
      setId(id);
      HTMLPanel item = new HTMLPanel("li", "");
      link = new Anchor(label, "#");
      link.setStyleName("");
      link.addClickHandler(event -> {
        ActionsMenu.close(getElement());
        if (command != null) {
          event.preventDefault();
          command.execute();
        }
      });
      item.add(link);
      initWidget(item);
    }
  }

  private final GalleryOptions settings = GalleryOptions.load();

  private native void gestures(com.google.gwt.dom.client.Element img, String original,
      int maxZoom, int doubleZoom, int delay, int swipe, int moveDistance, int duration,
      boolean before, boolean after) /*-{
    var self = this, current = img.parentNode, track = current.parentNode;
    var stage = track.parentNode, panel = stage.parentNode;
    var busy=false, dragging=false, offset=0;
    track.style.transform="";
    function move(px) {
      offset=px;
      track.style.transform="translate3d("+px+"px,0,0)";
    }
    function available(step) {
      return step<0 ? before : after;
    }
    function settle(step) {
      if(busy || (step && !available(step))) return;
      dragging=false;
      $wnd.clearTimeout(timer);
      timer=null;
      busy=true;
      var start=track.style.transform || "translate3d(0px,0,0)";
      move(-step*stage.clientWidth);
      var finish=$entry(function() {
        busy=false;
        if(step && self.@org.silverpeas.mobile.client.components.base.PageContent::isVisible()()) {
          self.@org.silverpeas.mobile.client.apps.media.pages.GalleryViewer::display(I)(step);
        } else move(0);
      });
      if(!track.animate || $wnd.matchMedia("(prefers-reduced-motion: reduce)").matches || duration<=0) {
        finish();
        return;
      }
      var animation=track.animate([{transform:start},{transform:track.style.transform}],
        {duration:duration,easing:"ease-out"});
      animation.onfinish=finish;
      animation.oncancel=finish;
    }
    stage.gallerySlide=settle;
    stage.galleryRotate=function() {
      if(busy) return;
      stage.galleryAngle=((stage.galleryAngle||0)+90)%360;
      stage.style.setProperty("--gallery-angle",stage.galleryAngle+"deg");
      stage.classList.toggle("gallery-sideways",stage.galleryAngle%180!==0);
      x=y=0;
      apply();
    };
    var x=0, y=0, scale=1, sx, sy, ox, oy, base, dist, multi, moved, timer;
    function distance(t) {
      return Math.sqrt(Math.pow(t[0].clientX-t[1].clientX,2)+Math.pow(t[0].clientY-t[1].clientY,2));
    }
    function apply() {
      scale = Math.min(maxZoom,Math.max(1,scale));
      var w=stage.clientWidth, h=stage.clientHeight;
      var sideways=stage.classList.contains("gallery-sideways");
      var iw=sideways?img.naturalHeight:img.naturalWidth;
      var ih=sideways?img.naturalWidth:img.naturalHeight;
      var ratio=Math.min(w/(iw||w),h/(ih||h));
      var dx=Math.max(0,(ratio*iw*scale-w)/2);
      var dy=Math.max(0,(ratio*ih*scale-h)/2);
      x=Math.min(dx,Math.max(-dx,x)); y=Math.min(dy,Math.max(-dy,y));
      current.style.transform="translate("+x+"px,"+y+"px) scale("+scale+")";
      if (scale>1 && original) {
        var large = new $wnd.Image();
        large.onload=function(){ if(current.parentNode === track) img.src=large.src; };
        large.src=original;
        original=null;
      }
    }
    stage.ontouchstart=function(e) {
      if(busy) return;
      var t=e.touches;
      dragging=false;
      if(offset) move(0);
      sx=t[0].clientX; sy=t[0].clientY; ox=x; oy=y; base=scale;
      multi=t.length>1; moved=false;
      if(multi) {
        $wnd.clearTimeout(timer);
        timer=null;
        dist=distance(t)||1;
      }
    };
    stage.ontouchmove=function(e) {
      if(busy) return;
      var t=e.touches;
      if(t.length>1) scale=base*distance(t)/dist;
      else if(!multi) {
        var dx=t[0].clientX-sx, dy=t[0].clientY-sy;
        moved=moved || Math.abs(dx)+Math.abs(dy)>moveDistance;
        if(scale===1) {
          if(moved && Math.abs(dx)>Math.abs(dy)) dragging=true;
          if(dragging) {
            var limit=stage.clientWidth;
            move(available(dx<0?1:-1) ? Math.min(limit,Math.max(-limit,dx)) : 0);
          }
          return;
        }
        x=ox+dx; y=oy+dy;
      }
      apply();
    };
    stage.ontouchcancel=function(){multi=true; if(offset) settle(0);};
    stage.ontouchend=$entry(function(e) {
      if(busy || multi || e.touches.length || scale!==1) return;
      var dx=e.changedTouches[0].clientX-sx, dy=e.changedTouches[0].clientY-sy;
      var step=dx<0?1:-1;
      if(available(step) && Math.abs(dx)>swipe && Math.abs(dx)>Math.abs(dy)) {
        settle(step);
      } else if(offset) settle(0);
    });
    stage.onclick=function() {
      if(busy || moved || multi) return;
      if(timer) {
        $wnd.clearTimeout(timer); timer=null;
        scale=scale===1?doubleZoom:1; x=y=0; apply();
      } else timer=$wnd.setTimeout(function(){
        if(current.parentNode===track) { panel.classList.toggle("gallery-quiet"); apply(); }
        timer=null;
      },delay);
    };
  }-*/;
}
