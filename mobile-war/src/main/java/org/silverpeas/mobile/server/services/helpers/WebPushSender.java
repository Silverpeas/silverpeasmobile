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

import java.net.URI;
import java.net.http.*;
import java.net.http.HttpResponse.BodyHandler;
import java.security.*;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import nl.martijndwars.webpush.*;
import nl.martijndwars.webpush.jwt.jose4j.JOSE4jJwtFactory;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

final class WebPushSender extends AbstractPushService {
  private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6))
      .followRedirects(HttpClient.Redirect.NEVER).build();
  private record Token(long created, String value) {}

  // The JVM registry outlives the WAR. Only release the provider installed by this deployment.
  private static Provider registeredProvider;

  private static synchronized void registerProvider() {
    if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
      Provider provider = new BouncyCastleProvider();
      if (Security.addProvider(provider) != -1) {
        registeredProvider = provider;
      }
    }
  }

  static synchronized void releaseProvider() {
    if (registeredProvider != null &&
        Security.getProvider(registeredProvider.getName()) == registeredProvider) {
      Security.removeProvider(registeredProvider.getName());
    }
    registeredProvider = null;
  }

  private static Builder<?> setup(byte[] pkcs8, String contact) throws Exception {
    registerProvider();
    var key = (ECPrivateKey) KeyFactory.getInstance("EC","BC").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
    var signing = new JOSE4jJwtFactory();
    Map<String,Token> cache = new ConcurrentHashMap<>();
    return PushService.builder().withVapidPrivateKey(key).withVapidPublicKey((java.security.interfaces.ECPublicKey) Utils.loadPublicKey((org.bouncycastle.jce.interfaces.ECPrivateKey) key))
        .withVapidSubject(contact).withJwtFactory((headers, claims, privateKey) ->
          cache.compute((String)claims.get("aud"), (origin,old) -> {
            long now = Instant.now().getEpochSecond();
            if (old != null && now - old.created < 3900) return old;
            var payload = new HashMap<>(claims);
            payload.put("exp", now + 7200);
            return new Token(now,signing.serialize(headers,payload,privateKey));
          }).value());
  }
  WebPushSender(byte[] key, String contact) throws Exception { super(setup(key,contact)); }
  String publicKey() {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(Utils.encode(
        (org.bouncycastle.jce.interfaces.ECPublicKey)getVapidPublicKey()));
  }
  static URI endpoint(String value) {
    var u = URI.create(value);
    if (!"https".equals(u.getScheme()) || u.getHost()==null || !u.getHost().equals(u.getRawAuthority())
        || !Set.of("web.push.apple.com","fcm.googleapis.com","updates.push.services.mozilla.com").contains(u.getHost())
        || u.getFragment()!=null || u.getRawPath().length()<2 || value.length()>3072)
      throw new IllegalArgumentException();
    return u;
  }
  HttpRequest prepare(Notification n, Encoding encoding) throws Exception {
    URI uri = endpoint(n.endpoint().toString());
    var req = prepareRequest(n,encoding);
    // Keep the browser's original endpoint, including FCM's /fcm/send/ path.
    return HttpRequest.newBuilder(req, (name,value) -> !name.equalsIgnoreCase("Crypto-Key"))
        .uri(uri).timeout(Duration.ofSeconds(12)).build();
  }
  public <T> HttpResponse<T> send(Notification n,Encoding e,BodyHandler<T> h) throws Exception {
    return client.send(prepare(n,e),h);
  }
  public <T> CompletableFuture<HttpResponse<T>> sendAsync(Notification n,Encoding e,BodyHandler<T> h) throws Exception {
    return client.sendAsync(prepare(n,e),h);
  }
  public void close() {client.shutdownNow();}
}
