package com.webjing.pluginhongguodrama.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class HongguoWebsiteRankingClientTest {

    @Test
    void readsOnlyMatchingPublicSeriesDetails() {
        String html = page("""
                {"loaderData":{"detail_page":{"isSuccess":true,"seriesDetail":{
                    "series_id":"7123456789012345678","series_name":"示例剧集：春日来信",
                    "series_cover":"//cdn.example.com/cover.jpg","episode_cnt":36,
                    "tags":["古装","奇幻"],"series_intro":"短剧简介"}}}}
                """);
        var series = HongguoWebsiteRankingClient.parseDetailHtml(html, "7123456789012345678");
        assertEquals("示例剧集：春日来信", series.getTitle());
        assertEquals("https://cdn.example.com/cover.jpg", series.getCoverUrl());
        assertEquals("全 36 集", series.getBadge());
        assertEquals("古装 · 奇幻", series.getTags());
        assertThrows(HongguoProtocolException.class,
                () -> HongguoWebsiteRankingClient.parseDetailHtml(html, "1234"));
    }

    @Test
    void shouldParseRankingPageAndNormalizeItems() {
        String html = page(
                """
                {
                  "loaderData": {
                    "rank_hot-drama/page": {
                      "content": {
                        "isSuccess": true,
                        "rankList": [
                          {
                            "rank": 1,
                            "series_id": "710000001",
                            "title": "  春日来信  ",
                            "cover": "//cdn.example.com/cover.jpg",
                            "description": "  一段短剧简介  ",
                            "episodeCnt": 80,
                            "heatText": "986 万热度",
                            "scoreText": "9.2 分"
                          },
                          {
                            "rank": 2,
                            "id": "710000001",
                            "title": "重复条目"
                          },
                          {
                            "rank": 3,
                            "id": "invalid",
                            "title": "无效编号"
                          },
                          {
                            "rank": 4,
                            "id": "710000002",
                            "title": "预约短剧",
                            "cover": "javascript:alert(1)",
                            "episodeVids": [1, 2, 3]
                          }
                        ],
                        "pagination": {
                          "totalPages": 2,
                          "pageNum": 1
                        }
                      }
                    }
                  }
                }
                """);

        var ranking = HongguoWebsiteRankingClient.parseBoardHtml(
                html, HongguoWebsiteRankingClient.Board.ALL, 1);

        assertEquals("all", ranking.getBoard());
        assertEquals("综合", ranking.getBoardLabel());
        assertEquals(2, ranking.getTotalPages());
        assertEquals(2, ranking.getItems().size());

        var first = ranking.getItems().get(0);
        assertEquals(1, first.getRank());
        assertEquals("春日来信", first.getTitle());
        assertEquals("https://cdn.example.com/cover.jpg", first.getCoverUrl());
        assertEquals("一段短剧简介", first.getDescription());
        assertEquals(80, first.getEpisodeCount());
        assertEquals("986 万热度", first.getHeat());
        assertEquals(9.2, first.getScore());

        var second = ranking.getItems().get(1);
        assertEquals("", second.getCoverUrl());
        assertEquals(3, second.getEpisodeCount());
        assertNull(second.getScore());
    }

    @Test
    void shouldRejectChangedOrIncompleteRankingPayload() {
        String failed = page(
                """
                {"loaderData":{"rank_hot-drama/page":{"content":{"isSuccess":false}}}}
                """);
        String missingPages = page(
                """
                {
                  "loaderData": {
                    "rank_hot-drama/page": {
                      "content": {
                        "isSuccess": true,
                        "rankList": [],
                        "pagination": {"totalPages": 0, "pageNum": 1}
                      }
                    }
                  }
                }
                """);

        assertThrows(
                HongguoProtocolException.class,
                () -> HongguoWebsiteRankingClient.parseBoardHtml(
                        failed, HongguoWebsiteRankingClient.Board.ALL, 1));
        assertThrows(
                HongguoProtocolException.class,
                () -> HongguoWebsiteRankingClient.parseBoardHtml(
                        missingPages, HongguoWebsiteRankingClient.Board.ALL, 1));
        assertThrows(
                HongguoProtocolException.class,
                () -> HongguoWebsiteRankingClient.parseBoardHtml(
                        "<html>changed</html>", HongguoWebsiteRankingClient.Board.ALL, 1));
    }

    @Test
    void shouldResolveSupportedBoards() {
        assertEquals(
                HongguoWebsiteRankingClient.Board.REAL,
                HongguoWebsiteRankingClient.Board.from("  REAL "));
        assertEquals("ai", HongguoWebsiteRankingClient.Board.AI.key());
        assertEquals("漫剧", HongguoWebsiteRankingClient.Board.COMIC.label());
        assertThrows(
                HongguoProtocolException.class,
                () -> HongguoWebsiteRankingClient.Board.from("unknown"));
    }

    private static String page(String payload) {
        return "<script>window._ROUTER_DATA = " + payload + ";</script>";
    }
}
