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

import com.google.gwt.user.client.ui.*;
import org.silverpeas.mobile.client.apps.media.pages.widgets.MediaItem;
import org.silverpeas.mobile.client.components.base.PageContent;
import org.silverpeas.mobile.shared.dto.media.PhotoDTO;

import org.silverpeas.mobile.client.common.app.App;
import org.silverpeas.mobile.shared.dto.notifications.NotificationDTO;
import org.silverpeas.mobile.client.components.Snackbar;
import java.util.ArrayList;
import java.util.List;

public final class GalleryViewer extends GalleryPage {
  private final List<PhotoDTO> photos;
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
    FlowPanel viewport = new FlowPanel();
    initWidget(viewport);
    viewport.setStyleName("gallery-viewport");
    viewport.add(panel);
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
    FlowPanel legend = new FlowPanel();
    legend.setStyleName("gallery-legend");
    legend.add(caption);
    Button info = control("gallery-info-button", msg.info());
    info.addClickHandler(e -> {
      leave(getElement());
      new PhotoPage(this, photos.get(index)).show();
    });
    legend.add(info);
    panel.add(legend);
    FlowPanel overlay = new FlowPanel();
    overlay.setStyleName("gallery-overlay");
    Button fullscreen = control("gallery-fullscreen-button", msg.fullscreen());
    fullscreen.addClickHandler(e -> enter(getElement(),
        settings.fullscreenMode == GalleryOptions.FullscreenMode.CSS,
        settings.fullscreenMode == GalleryOptions.FullscreenMode.NATIVE));
    overlay.add(fullscreen);
    Button exit = control("gallery-exit", msg.exitFullscreen());
    exit.addClickHandler(e -> leave(getElement()));
    overlay.add(exit);
    panel.add(overlay);
    setPageTitle(position());
  }

  private static Button control(String style, String title) {
    Button button = new Button();
    button.setStyleName(style);
    button.setTitle(title);
    button.getElement().setAttribute("aria-label", title);
    return button;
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
    image.addLoadHandler(e -> {
      if (current.getParent() == track) fitOverlay(stage.getElement());
    });
    image.setUrl(preview(photo));
    gestures(image.getElement(), photo.getDownload() ? preview(photo).replace("resolution=PREVIEW", "resolution=ORIGINAL") : null,
        settings.maxZoom, settings.doubleTapZoom, settings.tapDelay, settings.swipeDistance,
        settings.moveDistance, settings.slideDuration, index > 0, index + 1 < photos.size());
    configureMenu(photo, NotificationDTO.TYPE_PHOTO);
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

  @Override
  public void hide() {
    leave(getElement());
    super.hide();
  }

  @Override
  public void stop() {
    leave(getElement());
    super.stop();
  }

  private static native void leave(com.google.gwt.dom.client.Element root) /*-{
    if (root.galleryExit) root.galleryExit();
  }-*/;

  // Rotate the whole viewer, including controls, only while the viewport stays portrait.
  private native void enter(com.google.gwt.dom.client.Element root, boolean simulated, boolean nativeOnly) /*-{
    if (root.galleryExit) return;
    var self = this;
    function denied() {
      if (root.galleryExit !== exit) return;
      if (nativeOnly) {
        exit();
        self.@org.silverpeas.mobile.client.apps.media.pages.GalleryViewer::fullscreenDenied()();
      } else layout();
    }
    var doc = root.ownerDocument, panel = root.firstElementChild;
    var stage = panel.querySelector(".gallery-stage");
    var orientation = $wnd.screen.orientation;
    var locking = false, nativeActive = false;
    function layout() {
      if (root.galleryExit !== exit) return;
      panel.classList.toggle("gallery-landscape", !nativeOnly && root.clientHeight > root.clientWidth);
      stage.galleryReset();
    }
    function changed() {
      if (doc.fullscreenElement === root) nativeActive = true;
      else if (nativeActive) exit();
    }
    function key(e) {
      if (e.key === "Escape") exit();
    }
    function exit() {
      if (root.galleryExit !== exit) return;
      delete root.galleryExit;
      doc.removeEventListener("fullscreenchange", changed);
      doc.removeEventListener("keydown", key);
      $wnd.removeEventListener("resize", layout);
      if (observer) observer.disconnect();
      if (locking) {
        try { orientation.unlock(); } catch (ignored) {}
      }
      if (doc.fullscreenElement === root) doc.exitFullscreen()["catch"](function(){});
      panel.classList.remove("gallery-landscape","gallery-quiet");
      root.classList.remove("gallery-full");
      stage.galleryReset();
    }
    root.galleryExit = exit;
    root.classList.add("gallery-full");
    panel.classList.add("gallery-quiet");
    doc.addEventListener("fullscreenchange", changed);
    doc.addEventListener("keydown", key);
    $wnd.addEventListener("resize", layout);
    var observer = $wnd.ResizeObserver ? new $wnd.ResizeObserver(layout) : null;
    if (observer) observer.observe(root);
    layout();
    if (simulated) return;
    if (!doc.fullscreenEnabled || !root.requestFullscreen) return denied();
    try {
      root.requestFullscreen().then(function() {
        if (root.galleryExit !== exit) {
          if (!root.galleryExit && doc.fullscreenElement === root) return doc.exitFullscreen();
          return;
        }
        changed();
        if (nativeActive && orientation && orientation.lock && orientation.unlock) {
          locking = true;
          try { return orientation.lock("landscape")["catch"](layout); }
          catch (ignored) { layout(); }
        }
      })["catch"]($entry(denied));
    } catch (ignored) { denied(); }
  }-*/;

  private void fullscreenDenied() {
    Snackbar.show(msg.fullscreenUnavailable(), Snackbar.DELAY, Snackbar.ERROR);
  }

  private final GalleryOptions settings = GalleryOptions.load();

  private static native void fitOverlay(com.google.gwt.dom.client.Element stage) /*-{
    if (stage.galleryFit) stage.galleryFit();
  }-*/;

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
    stage.galleryReset=function() {
      $wnd.clearTimeout(timer);
      timer=null;
      x=y=0;
      scale=1;
      dragging=false;
      if (!busy) move(0);
      apply();
    };
    function point(t) {
      return panel.classList.contains("gallery-landscape") ?
        {x:t.clientY,y:-t.clientX} : {x:t.clientX,y:t.clientY};
    }
    var x=0, y=0, scale=1, sx, sy, ox, oy, base, dist, multi, moved, timer;
    function distance(t) {
      return Math.sqrt(Math.pow(t[0].clientX-t[1].clientX,2)+Math.pow(t[0].clientY-t[1].clientY,2));
    }
    // The overlay follows the visible part of the contained image, not its black margins.
    stage.galleryFit=function() {
      if (!img.naturalWidth || !img.naturalHeight) return;
      var ratio=img.naturalWidth/img.naturalHeight;
      panel.style.setProperty("--photo-ratio",ratio);
      panel.style.setProperty("--photo-zoom",scale);
      panel.style.setProperty("--photo-x",x+"px");
      panel.style.setProperty("--photo-y",y+"px");
    };
    function apply() {
      scale = Math.min(maxZoom,Math.max(1,scale));
      var w=stage.clientWidth, h=stage.clientHeight;
      var iw=img.naturalWidth, ih=img.naturalHeight;
      var ratio=Math.min(w/(iw||w),h/(ih||h));
      var dx=Math.max(0,(ratio*iw*scale-w)/2);
      var dy=Math.max(0,(ratio*ih*scale-h)/2);
      x=Math.min(dx,Math.max(-dx,x)); y=Math.min(dy,Math.max(-dy,y));
      stage.galleryFit();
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
      var start=point(t[0]); sx=start.x; sy=start.y; ox=x; oy=y; base=scale;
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
        var pos=point(t[0]), dx=pos.x-sx, dy=pos.y-sy;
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
      var end=point(e.changedTouches[0]), dx=end.x-sx, dy=end.y-sy;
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
