package com.webjing.pluginhongguodrama.model;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Complete non-sensitive snapshot for the site's single Hongguo account.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoSnapshotView {
    private HongguoAccountView account;
    private List<HongguoProgress> history = new ArrayList<>();
    private List<HongguoFavorite> favorites = new ArrayList<>();
    private List<HongguoReservation> reservationsOnline = new ArrayList<>();
    private List<HongguoReservation> reservationsOffline = new ArrayList<>();
    private List<HongguoReview> reviews = new ArrayList<>();
}
