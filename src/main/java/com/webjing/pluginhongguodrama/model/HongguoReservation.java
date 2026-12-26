package com.webjing.pluginhongguodrama.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One scheduled or already published reservation.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoReservation {
    private HongguoSeries series;
    private boolean online;
    private long publishAt;
    private String publishText;
    private String itemId;
    private Integer itemType;
}
