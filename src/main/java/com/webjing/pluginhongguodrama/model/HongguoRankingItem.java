package com.webjing.pluginhongguodrama.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One item from the public Hongguo website ranking.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoRankingItem {
    private int rank;
    private String seriesId;
    private String title;
    private String coverUrl;
    private String description;
    private String heat;
    private int episodeCount;
    private Double score;
}
