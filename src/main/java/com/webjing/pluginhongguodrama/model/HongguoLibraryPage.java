package com.webjing.pluginhongguodrama.model;

import java.util.List;

/** One console page and the totals used by the section tabs. */
public record HongguoLibraryPage(
        HongguoSnapshotView snapshot,
        int page,
        int size,
        int total,
        int historyCount,
        int favoritesCount,
        int reservationsCount,
        int reviewsCount,
        List<String> reviewedIds) {
}
