package com.dhoon.transfertracker.internal.core.domain;

import com.dhoon.transfertracker.internal.core.exception.InvalidPostException;
import com.dhoon.transfertracker.internal.core.exception.PostErrorCode;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CorePostTest {

    private static final PostJournalist JOURNALIST =
            PostJournalist.FABRIZIO_ROMANO;

    private static final String CONTENT = "선수의 이적 소식입니다.";
    private static final String EXTERNAL_POST_ID = "external-post-1";

    private static final Instant EXTERNAL_POST_CREATED_AT =
            Instant.parse("2025-01-01T10:00:00Z");

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("유효한 게시물 정보로 CorePost를 생성할 수 있다")
    void createPost(boolean transferRelated) {
        // given
        Instant before = Instant.now();

        // when
        CorePost post = CorePost.createPost(
                JOURNALIST,
                CONTENT,
                EXTERNAL_POST_ID,
                EXTERNAL_POST_CREATED_AT,
                transferRelated
        );

        Instant after = Instant.now();

        // then
        assertThat(post.getId()).isNull();
        assertThat(post.getJournalist()).isEqualTo(JOURNALIST);
        assertThat(post.getContent()).isEqualTo(CONTENT);
        assertThat(post.getExternalPostId()).isEqualTo(EXTERNAL_POST_ID);

        assertThat(post.getExternalPostCreatedAt())
                .isEqualTo(EXTERNAL_POST_CREATED_AT);

        assertThat(post.isTransferRelated())
                .isEqualTo(transferRelated);

        assertThat(post.getContentCreatedAt())
                .isBetween(before, after);

        assertThat(post.getContentCreatedAt())
                .isAfterOrEqualTo(post.getExternalPostCreatedAt());
    }

    @Test
    @DisplayName("기자가 null이면 게시물을 생성할 수 없다")
    void createPostWithNullJournalist() {
        // when & then
        assertThatThrownBy(() -> CorePost.createPost(
                null,
                CONTENT,
                EXTERNAL_POST_ID,
                EXTERNAL_POST_CREATED_AT,
                false
        ))
                .isInstanceOfSatisfying(InvalidPostException.class,
                        exception -> {
                            assertThat(exception.getErrorCode()).isEqualTo(PostErrorCode.INVALID_POST);
                            assertThat(exception.getMessage()).isEqualTo("기자는 null 일수 없습니다.");
                        }
                );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "\t",
            "\n",
            "null",
            "NULL",
            "Null",
            " null "
    })
    @DisplayName("게시물 내용이 유효하지 않으면 게시물을 생성할 수 없다")
    void createPostWithInvalidContent(String content) {
        // when & then
        assertThatThrownBy(() -> CorePost.createPost(
                JOURNALIST,
                content,
                EXTERNAL_POST_ID,
                EXTERNAL_POST_CREATED_AT,
                false
        ))
                .isInstanceOfSatisfying(
                        InvalidPostException.class,
                        exception -> {
                            assertThat(exception.getErrorCode())
                                    .isEqualTo(PostErrorCode.INVALID_POST);

                            assertThat(exception.getMessage())
                                    .isEqualTo("Content 값이 올바르지 않습니다.");
                        }
                );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "\t",
            "\n",
            "null",
            "NULL",
            "Null",
            " null "
    })
    @DisplayName("외부 게시물 ID가 유효하지 않으면 게시물을 생성할 수 없다")
    void createPostWithInvalidExternalPostId(String externalPostId) {
        // when & then
        assertThatThrownBy(() -> CorePost.createPost(
                JOURNALIST,
                CONTENT,
                externalPostId,
                EXTERNAL_POST_CREATED_AT,
                false
        ))
                .isInstanceOfSatisfying(
                        InvalidPostException.class,
                        exception -> {
                            assertThat(exception.getErrorCode())
                                    .isEqualTo(PostErrorCode.INVALID_POST);

                            assertThat(exception.getMessage())
                                    .isEqualTo("ExternalPostId 값이 올바르지 않습니다.");
                        }
                );
    }

    @Test
    @DisplayName("외부 게시물 생성일이 null이면 게시물을 생성할 수 없다")
    void createPostWithNullExternalPostCreatedAt() {
        // when & then
        assertThatThrownBy(() -> CorePost.createPost(
                JOURNALIST,
                CONTENT,
                EXTERNAL_POST_ID,
                null,
                false
        ))
                .isInstanceOfSatisfying(
                        InvalidPostException.class,
                        exception -> {
                            assertThat(exception.getErrorCode())
                                    .isEqualTo(PostErrorCode.INVALID_POST);

                            assertThat(exception.getMessage())
                                    .isEqualTo("외부 게시물 생성일이 올바르지 않습니다.");
                        }
                );
    }

    @Test
    @DisplayName("외부 게시물 생성일이 미래 시간이면 게시물을 생성할 수 없다")
    void createPostWithFutureExternalPostCreatedAt() {
        // given
        Instant future = Instant.now().plusSeconds(3600);

        // when & then
        assertThatThrownBy(() -> CorePost.createPost(
                JOURNALIST,
                CONTENT,
                EXTERNAL_POST_ID,
                future,
                false
        ))
                .isInstanceOfSatisfying(
                        InvalidPostException.class,
                        exception -> {
                            assertThat(exception.getErrorCode())
                                    .isEqualTo(PostErrorCode.INVALID_POST);

                            assertThat(exception.getMessage())
                                    .isEqualTo("외부 게시물 생성일이 올바르지 않습니다.");
                        }
                );
    }
}