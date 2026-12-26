package com.webjing.pluginhongguodrama.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class HongguoAccountApiClientTest {
    private static final String SERIES_A = "710000001";
    private static final String SERIES_B = "710000002";
    private static final String VIDEO_A = "810000001";
    private static final String VIDEO_B = "810000002";
    private static final HongguoCredentials CREDENTIALS = new HongguoCredentials(
            "sessionid=" + "test",
            "10001",
            "20002",
            "",
            Map.of(),
            HongguoCredentials.Source.APP);

    @Test
    void shouldParseVerifiedAccountProfile() {
        var root = HongguoHttpSupport.JSON.createObjectNode();
        var data = root.putObject("data");
        data.put("biz_user_id", "900001");
        data.put("user_name", "红果测试用户");
        data.put("avatar_url", "//cdn.example.com/avatar.jpg");

        var profile = HongguoAccountApiClient.parseProfile(root, CREDENTIALS, "1");

        assertEquals("900001", profile.accountId());
        assertEquals("红果测试用户", profile.displayName());
        assertEquals("https://cdn.example.com/avatar.jpg", profile.avatarUrl());
    }

    @Test
    void shouldRejectProfileThatEchoesDeviceIdentity() {
        var root = HongguoHttpSupport.JSON.createObjectNode();
        root.putObject("data").put("user_id", "10001");

        assertThrows(
                HongguoProtocolException.class,
                () -> HongguoAccountApiClient.parseProfile(root, CREDENTIALS, null));
    }

    @Test
    void shouldParseHistoryDeduplicateAndSortLatestProgress() {
        var root = HongguoHttpSupport.JSON.createObjectNode();
        var rows = root.putArray("video_data");
        var older = rows.addObject();
        older.put("series_id", SERIES_A);
        older.put("vid", VIDEO_A);
        older.put("series_title", "旧标题");
        older.put("episode_count", 20);
        older.put("vid_index", 2);
        older.put("current_play_position", 30_000);
        older.put("duration", 120_000);
        older.put("last_watch_time", 1_700_000_000L);

        var latest = rows.addObject();
        latest.put("book_id", SERIES_A);
        latest.put("item_id", VIDEO_B);
        latest.put("book_name", "新标题");
        latest.put("episode_count", 80);
        latest.put("vid_index", 9);
        latest.put("current_play_position", 45_000);
        latest.put("duration", 180_000);
        latest.put("last_watch_time", 1_800_000_000L);

        var result = HongguoAccountApiClient.parseHistory(root);

        assertEquals(1, result.size());
        var progress = result.get(0);
        assertEquals("新标题", progress.getSeries().getTitle());
        assertEquals(VIDEO_B, progress.getEpisodeId());
        assertEquals(8, progress.getEpisodeIndex());
        assertEquals(80, progress.getEpisodeCount());
        assertEquals(1_800_000_000_000L, progress.getUpdatedAt());
    }

    @Test
    void retainsNestedFavoriteTitleAndCoverWithoutBatchDetails() {
        var root = HongguoHttpSupport.JSON.createObjectNode();
        var row = root.putObject("data").putArray("video_shelf_info").addObject();
        row.put("title", "第 3 集");
        var video = row.putObject("video_data");
        video.put("series_id", SERIES_A);
        video.put("series_name", "收藏短剧");
        video.putObject("series_cover").putArray("url_list").add("//cdn.example.com/a.jpg");
        var result = HongguoAccountApiClient.parseFavoriteList(root).getFirst().getSeries();
        assertEquals(SERIES_A, result.getId());
        assertEquals("收藏短剧", result.getTitle());
        assertEquals("https://cdn.example.com/a.jpg", result.getCoverUrl());
    }

    @Test
    void shouldParseFavoriteDetailsAndReservationCategories() {
        var favoriteRoot = HongguoHttpSupport.JSON.createObjectNode();
        var favoriteRow = favoriteRoot.putObject("data")
                .putArray("video_shelf_info")
                .addObject();
        favoriteRow.put("collect_time", 1_700_000_000L);
        var video = favoriteRow.putObject("video_data");
        video.put("series_id", SERIES_A);
        video.put("title", "收藏短剧");
        video.put("cover", "https://cdn.example.com/favorite.jpg");
        video.put("episode_cnt", 64);

        var favorites = HongguoAccountApiClient.parseFavoriteInfo(favoriteRoot);

        assertEquals(1, favorites.size());
        assertEquals("收藏短剧", favorites.get(0).getSeries().getTitle());
        assertEquals("全 64 集", favorites.get(0).getSeries().getBadge());
        assertEquals(1_700_000_000_000L, favorites.get(0).getCollectedAt());

        var detailRoot = HongguoHttpSupport.JSON.createObjectNode();
        var detail = detailRoot.putArray("data").addObject();
        detail.put("book_id", SERIES_A);
        detail.put("book_name", "详情标题");
        detail.put("thumb_url", "https://cdn.example.com/detail.jpg");
        detail.put("abstract", "详情简介");
        detail.put("category", "都市");

        var details = HongguoAccountApiClient.parseDetails(detailRoot);

        assertEquals("详情标题", details.get(SERIES_A).getTitle());
        assertEquals("都市", details.get(SERIES_A).getTags());
        assertEquals("https://cdn.example.com/detail.jpg", details.get(SERIES_A).getCoverUrl());

        var reservationRoot = HongguoHttpSupport.JSON.createObjectNode();
        var reservations = reservationRoot.putArray("subscribe_items");
        var online = reservations.addObject();
        online.put("series_id", SERIES_A);
        online.put("item_id", VIDEO_A);
        online.put("series_title", "已上线短剧");
        online.put("is_online", true);
        online.put("publish_time", 1_700_000_000L);

        var offline = reservations.addObject();
        offline.put("item_id", VIDEO_B);
        offline.put("series_title", "待上线短剧");
        offline.put("is_online", false);
        offline.put("schedule_publish_time", 1_800_000_000L);
        offline.put("expected_rec_text", "下周三上线");

        var onlineItems = HongguoAccountApiClient.parseReservations(reservations, true);
        var offlineItems = HongguoAccountApiClient.parseReservations(reservations, false);

        assertEquals(1, onlineItems.size());
        assertTrue(onlineItems.get(0).isOnline());
        assertEquals(SERIES_A, onlineItems.get(0).getSeries().getId());
        assertEquals(1_700_000_000_000L, onlineItems.get(0).getPublishAt());

        assertEquals(1, offlineItems.size());
        assertFalse(offlineItems.get(0).isOnline());
        assertEquals("reservation:" + VIDEO_B, offlineItems.get(0).getSeries().getId());
        assertEquals("下周三上线", offlineItems.get(0).getPublishText());
        assertEquals(1_800_000_000_000L, offlineItems.get(0).getPublishAt());
    }
}
