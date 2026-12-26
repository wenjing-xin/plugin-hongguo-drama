package com.webjing.pluginhongguodrama.extension;

import com.webjing.pluginhongguodrama.model.HongguoFavorite;
import com.webjing.pluginhongguodrama.model.HongguoDataVisibility;
import com.webjing.pluginhongguodrama.model.HongguoProgress;
import com.webjing.pluginhongguodrama.model.HongguoReservation;
import com.webjing.pluginhongguodrama.model.HongguoReview;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

/**
 * Non-sensitive data for the single Hongguo account bound to this Halo site.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@GVK(
        group = HongguoSnapshot.GROUP,
        version = HongguoSnapshot.VERSION,
        kind = HongguoSnapshot.KIND,
        plural = "hongguosnapshots",
        singular = "hongguosnapshot")
public class HongguoSnapshot extends AbstractExtension {
    public static final String GROUP = "hongguo.webjing.com";
    public static final String VERSION = "v1alpha1";
    public static final String KIND = "HongguoSnapshot";

    private SnapshotSpec spec = new SnapshotSpec();

    /**
     * Persisted user data. Credentials are never stored here.
     */
    @Data
    public static class SnapshotSpec {
        private String accountId;
        private String displayName;
        private String avatarUrl;
        private String connectedAt;
        private String lastSyncedAt;
        private boolean publicProfile;
        private boolean publicHistory;
        private boolean publicFavorites;
        private boolean publicReservations;
        private boolean publicReviews;
        private List<HongguoProgress> history = new ArrayList<>();
        private List<HongguoFavorite> favorites = new ArrayList<>();
        private List<HongguoReservation> reservationsOnline = new ArrayList<>();
        private List<HongguoReservation> reservationsOffline = new ArrayList<>();
        private List<HongguoReview> reviews = new ArrayList<>();
    }
}
