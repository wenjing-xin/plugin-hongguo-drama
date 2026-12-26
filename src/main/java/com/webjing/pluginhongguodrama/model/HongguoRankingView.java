package com.webjing.pluginhongguodrama.model;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One page of a public short-drama ranking.
 *
 * @author webjing
 * @since 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HongguoRankingView {
    private String board;
    private String boardLabel;
    private int page;
    private int totalPages;
    private List<HongguoRankingItem> items = new ArrayList<>();
}
