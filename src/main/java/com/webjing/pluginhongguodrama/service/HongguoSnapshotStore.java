package com.webjing.pluginhongguodrama.service;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.util.HongguoValues;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;

/**
 * Stores the site's single non-sensitive Hongguo snapshot as a Halo extension.
 *
 * @author webjing
 * @since 1.0.0
 */
@Component
@RequiredArgsConstructor
public class HongguoSnapshotStore {
    static final String PREFIX = "hongguo-drama-user-";
    static final String PUBLIC_ID = HongguoValues.sha256Hex("site-account").substring(0, 40);
    static final String RESOURCE_NAME = PREFIX + PUBLIC_ID;
    private final ReactiveExtensionClient client;

    public Mono<HongguoSnapshot> get() {
        return client.fetch(HongguoSnapshot.class, RESOURCE_NAME)
                .map(snapshot -> {
                    normalize(snapshot);
                    return snapshot;
                });
    }

    public Mono<HongguoSnapshot> getOrCreate() {
        return client.fetch(HongguoSnapshot.class, RESOURCE_NAME)
                .map(snapshot -> {
                    normalize(snapshot);
                    return snapshot;
                })
                .switchIfEmpty(Mono.defer(() -> {
                    var snapshot = new HongguoSnapshot();
                    var metadata = new Metadata();
                    metadata.setName(RESOURCE_NAME);
                    metadata.setLabels(new LinkedHashMap<>(Map.of(
                            HongguoValues.MANAGED_BY_LABEL,
                            HongguoValues.MANAGED_BY_VALUE)));
                    snapshot.setMetadata(metadata);
                    return client.create(snapshot);
                }));
    }

    public Mono<HongguoSnapshot> update(Consumer<HongguoSnapshot.SnapshotSpec> updater) {
        return getOrCreate()
                .flatMap(snapshot -> {
                    normalize(snapshot);
                    updater.accept(snapshot.getSpec());
                    normalize(snapshot);
                    return client.update(snapshot);
                });
    }

    // Use the version read before the website request. Never recreate a disconnected account.
    Mono<HongguoSnapshot> saveExisting(HongguoSnapshot snapshot) {
        return client.update(snapshot);
    }

    public Mono<HongguoSnapshot> getByPublicId(String publicId) {
        if (!PUBLIC_ID.equals(publicId)) {
            return Mono.empty();
        }
        return get();
    }

    public Mono<Void> delete() {
        return client.fetch(HongguoSnapshot.class, RESOURCE_NAME)
                .flatMap(client::delete)
                .then();
    }

    private static void normalize(HongguoSnapshot snapshot) {
        var spec = snapshot.getSpec();
        if (spec == null) {
            spec = new HongguoSnapshot.SnapshotSpec();
            snapshot.setSpec(spec);
        }
        if (spec.getHistory() == null) {
            spec.setHistory(new java.util.ArrayList<>());
        }
        if (spec.getFavorites() == null) {
            spec.setFavorites(new java.util.ArrayList<>());
        }
        if (spec.getReservationsOnline() == null) {
            spec.setReservationsOnline(new java.util.ArrayList<>());
        }
        if (spec.getReservationsOffline() == null) {
            spec.setReservationsOffline(new java.util.ArrayList<>());
        }
        if (spec.getReviews() == null) {
            spec.setReviews(new java.util.ArrayList<>());
        }
    }
}
