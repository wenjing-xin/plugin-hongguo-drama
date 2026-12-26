package com.webjing.pluginhongguodrama.model;

import lombok.Data;

/**
 * Request body for creating or replacing a local review.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
public class HongguoReviewRequest {
    private String seriesId;
    private String title;
    private String coverUrl;
    private Integer rating;
    private String review;
}
