package com.webjing.pluginhongguodrama.service;

import com.webjing.pluginhongguodrama.protocol.HongguoCredentials;
import com.webjing.pluginhongguodrama.util.HongguoValues;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.Secret;

/**
 * Persists the site's single Hongguo account credentials in an Opaque Halo Secret.
 *
 * <p>Reads and writes only {@link Secret#getData()}; {@link Secret#getStringData()} is intentionally unused.
 *
 * @author webjing
 * @since 1.0.0
 */
@Component
@RequiredArgsConstructor
public class HongguoCredentialStore {
    static final String PREFIX = "hongguo-drama-session-";
    static final String DATA_KEY = "credentials";
    static final String RESOURCE_NAME = HongguoValues.resourceName(PREFIX, "site-account");
    private final ReactiveExtensionClient client;

    public Mono<HongguoCredentials> get() {
        return client.fetch(Secret.class, RESOURCE_NAME)
                .flatMap(secret -> {
                    byte[] data = secret.getData() == null ? null : secret.getData().get(DATA_KEY);
                    if (data == null || data.length == 0 || data.length > 128 * 1024) {
                        return Mono.empty();
                    }
                    try {
                        return Mono.just(HongguoCredentials.fromJson(
                                new String(data, StandardCharsets.UTF_8)));
                    } catch (RuntimeException error) {
                        return Mono.error(error);
                    }
                });
    }

    public Mono<Void> save(HongguoCredentials credentials) {
        String encoded = credentials.toJson();
        return client.fetch(Secret.class, RESOURCE_NAME)
                .flatMap(existing -> {
                    existing.setType(Secret.SECRET_TYPE_OPAQUE);
                    var data = new LinkedHashMap<String, byte[]>();
                    if (existing.getData() != null) {
                        data.putAll(existing.getData());
                    }
                    data.put(DATA_KEY, encoded.getBytes(StandardCharsets.UTF_8));
                    existing.setData(data);
                    existing.setStringData(null);
                    return client.update(existing);
                })
                .switchIfEmpty(Mono.defer(() -> {
                    var secret = new Secret();
                    var metadata = new Metadata();
                    metadata.setName(RESOURCE_NAME);
                    metadata.setLabels(new LinkedHashMap<>(Map.of(
                            HongguoValues.MANAGED_BY_LABEL,
                            HongguoValues.MANAGED_BY_VALUE)));
                    secret.setMetadata(metadata);
                    secret.setType(Secret.SECRET_TYPE_OPAQUE);
                    secret.setData(Map.of(DATA_KEY, encoded.getBytes(StandardCharsets.UTF_8)));
                    return client.create(secret);
                }))
                .then();
    }

    public Mono<Void> delete() {
        return client.fetch(Secret.class, RESOURCE_NAME)
                .flatMap(client::delete)
                .then();
    }
}
