package com.webjing.pluginhongguodrama.service;

import com.webjing.pluginhongguodrama.extension.HongguoSnapshot;
import com.webjing.pluginhongguodrama.model.HongguoAccountView;
import com.webjing.pluginhongguodrama.model.HongguoDataVisibility;
import com.webjing.pluginhongguodrama.model.HongguoSnapshotView;

/**
 * Converts persisted snapshots into non-sensitive API views.
 *
 * @author webjing
 * @since 1.0.0
 */
final class HongguoViewMappers {
    private HongguoViewMappers() {
    }

    static HongguoSnapshotView snapshot(HongguoSnapshot snapshot) {
        var view = new HongguoSnapshotView();
        if (snapshot == null || snapshot.getSpec() == null) {
            view.setAccount(disconnected());
            return view;
        }
        var spec = snapshot.getSpec();
        var account = new HongguoAccountView();
        account.setConnected(isConnected(snapshot));
        account.setAccountId(spec.getAccountId());
        account.setDisplayName(spec.getDisplayName());
        account.setAvatarUrl(spec.getAvatarUrl());
        account.setConnectedAt(spec.getConnectedAt());
        account.setLastSyncedAt(spec.getLastSyncedAt());
        account.setVisibility(visibility(snapshot));
        view.setAccount(account);
        view.setHistory(spec.getHistory() == null ? new java.util.ArrayList<>() : spec.getHistory());
        view.setFavorites(spec.getFavorites() == null ? new java.util.ArrayList<>() : spec.getFavorites());
        view.setReservationsOnline(
                spec.getReservationsOnline() == null ? new java.util.ArrayList<>() : spec.getReservationsOnline());
        view.setReservationsOffline(
                spec.getReservationsOffline() == null ? new java.util.ArrayList<>() : spec.getReservationsOffline());
        view.setReviews(spec.getReviews() == null ? new java.util.ArrayList<>() : spec.getReviews());
        return view;
    }

    static HongguoDataVisibility visibility(HongguoSnapshot snapshot) {
        var visibility = new HongguoDataVisibility();
        if (snapshot == null || snapshot.getSpec() == null) {
            return visibility;
        }
        var spec = snapshot.getSpec();
        visibility.setProfile(spec.isPublicProfile());
        visibility.setHistory(spec.isPublicHistory());
        visibility.setFavorites(spec.isPublicFavorites());
        visibility.setReservations(spec.isPublicReservations());
        visibility.setReviews(spec.isPublicReviews());
        return visibility;
    }

    static HongguoAccountView disconnected() {
        var account = new HongguoAccountView();
        account.setConnected(false);
        account.setVisibility(new HongguoDataVisibility());
        return account;
    }

    static boolean isConnected(HongguoSnapshot snapshot) {
        return snapshot != null
                && snapshot.getSpec() != null
                && snapshot.getSpec().getConnectedAt() != null
                && !snapshot.getSpec().getConnectedAt().isBlank();
    }
}
