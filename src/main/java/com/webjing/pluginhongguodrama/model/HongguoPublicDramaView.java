package com.webjing.pluginhongguodrama.model;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Public, opt-in projection of one Halo user's Hongguo data.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoPublicDramaView {
    private String publicId;
    private String displayName;
    private String avatarUrl;
    private String lastSyncedAt;
    private HongguoDataVisibility visibility;
    private List<HongguoProgress> history = new ArrayList<>();
    private List<HongguoFavorite> favorites = new ArrayList<>();
    private List<HongguoReservation> reservationsOnline = new ArrayList<>();
    private List<HongguoReservation> reservationsOffline = new ArrayList<>();
    private List<HongguoReview> reviews = new ArrayList<>();
}
