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

    @Test
    @DisplayName("게시물 최초 생성 시 분류 상태는 PENDING이다")
    void createPostWithPendingClassificationStatus() {
        // when
        CorePost post = createClassificationTestPost();

        // then
        assertThat(post.getClassificationStatus())
                .isEqualTo(ClassificationStatus.PENDING);
    }

    @Test
    @DisplayName("게시물 분류가 완료되면 COMPLETED 상태로 변경한다")
    void completeClassification() {
        // given
        CorePost post = createClassificationTestPost();

        // when
        post.completeClassification();

        // then
        assertThat(post.getClassificationStatus())
                .isEqualTo(ClassificationStatus.COMPLETED);
    }

    @Test
    @DisplayName("게시물 분류에 실패하면 FAILED 상태로 변경한다")
    void failClassification() {
        // given
        CorePost post = createClassificationTestPost();

        // when
        post.failClassification();

        // then
        assertThat(post.getClassificationStatus())
                .isEqualTo(ClassificationStatus.FAILED);
    }

    @Test
    @DisplayName("분류에 실패한 게시물을 재처리하면 PENDING 상태로 변경한다")
    void retryClassification() {
        // given
        CorePost post = createClassificationTestPost();
        post.failClassification();

        // when
        post.retryClassification();

        // then
        assertThat(post.getClassificationStatus())
                .isEqualTo(ClassificationStatus.PENDING);
    }

    @Test
    @DisplayName("분류가 완료된 게시물은 FAILED 상태로 변경되지 않는다")
    void failCompletedClassification() {
        // given
        CorePost post = createClassificationTestPost();
        post.completeClassification();

        // when
        post.failClassification();

        // then
        assertThat(post.getClassificationStatus())
                .isEqualTo(ClassificationStatus.COMPLETED);
    }

    @Test
    @DisplayName("분류가 완료된 게시물은 PENDING 상태로 변경되지 않는다")
    void retryCompletedClassification() {
        // given
        CorePost post = createClassificationTestPost();
        post.completeClassification();

        // when
        post.retryClassification();

        // then
        assertThat(post.getClassificationStatus())
                .isEqualTo(ClassificationStatus.COMPLETED);
    }

    @Test
    @DisplayName("분류에 실패한 게시물도 분류에 성공하면 COMPLETED 상태로 변경한다")
    void completeFailedClassification() {
        // given
        CorePost post = createClassificationTestPost();
        post.failClassification();

        // when
        post.completeClassification();

        // then
        assertThat(post.getClassificationStatus())
                .isEqualTo(ClassificationStatus.COMPLETED);
    }

    @Test
    @DisplayName("분류 완료 메서드를 중복 호출해도 COMPLETED 상태를 유지한다")
    void completeClassificationMultipleTimes() {
        // given
        CorePost post = createClassificationTestPost();
        post.completeClassification();

        // when
        post.completeClassification();

        // then
        assertThat(post.getClassificationStatus())
                .isEqualTo(ClassificationStatus.COMPLETED);
    }

    private CorePost createClassificationTestPost() {
        return CorePost.createPost(
                PostJournalist.FABRIZIO_ROMANO,
                "테스트 게시물",
                "100",
                Instant.parse("2025-01-01T10:00:00Z"),
                true
        );
    }
}