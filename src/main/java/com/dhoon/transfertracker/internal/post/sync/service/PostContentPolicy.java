package com.dhoon.transfertracker.internal.post.sync.service;

import java.util.Locale;

final class PostContentPolicy {

    static final String NON_NEWS_ERROR = "NON_NEWS_CONTENT";

    private PostContentPolicy() { }

    static boolean isNonNews(String content) {
        return content != null && content.strip().toLowerCase(Locale.ROOT)
                .startsWith("no substantive football news was provided");
    }
}
