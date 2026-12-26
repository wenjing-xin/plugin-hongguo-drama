package com.webjing.pluginhongguodrama.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A Halo-local review owned by the current authenticated user.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoReview {
    private String seriesId;
    private String title;
    private String coverUrl;
    private int rating;
    private String review;
    private long updatedAt;
}
