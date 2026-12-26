package com.webjing.pluginhongguodrama.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Public metadata of a Hongguo short drama.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoSeries {
    private String id;
    private String title;
    private String coverUrl;
    private String description;
    private String badge;
    private String tags;
}
