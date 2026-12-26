package com.webjing.pluginhongguodrama.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One cloud watch-history entry.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoProgress {
    private HongguoSeries series;
    private String episodeId;
    private int episodeIndex;
    private long position;
    private long duration;
    private long updatedAt;
    private int episodeCount;
}
