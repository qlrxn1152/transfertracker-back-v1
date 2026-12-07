package com.dhoon.transfertracker.internal.core.domain;

import com.dhoon.transfertracker.internal.core.exception.InvalidPostException;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "core_post",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_core_post_external_post_id", columnNames = "external_post_id")
        },
        indexes = {
                @Index(name = "idx_core_post_related", columnList = "is_transfer_related"),
                @Index(name = "idx_core_post_content_created_at", columnList = "content_created_at"),
                @Index(name = "idx_core_post_classification_status", columnList = "classification_status")
        }
)
public class CorePost {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "journalist_name", nullable = false)
    private PostJournalist journalist;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "external_post_id", nullable = false)
    private String externalPostId;

    @Column(name = "external_post_created_at", nullable = false)
    private Instant externalPostCreatedAt;

    @Column(name = "content_created_at", nullable = false)
    private Instant contentCreatedAt;

    @Column(name = "is_transfer_related", nullable = false)
    private boolean transferRelated;

    @Enumerated(EnumType.STRING)
    @Column(name = "classification_status", nullable = false)
    private ClassificationStatus classificationStatus;















    public static CorePost createPost(PostJournalist journalist, String content, String externalPostId, Instant externalPostCreatedAt, boolean transferRelated) {
        return new CorePost(journalist, content, externalPostId, externalPostCreatedAt, transferRelated);
    }

    private CorePost(PostJournalist journalist, String content, String externalPostId, Instant externalPostCreatedAt, boolean transferRelated) {
        Instant now = Instant.now();

        validate(journalist, content, externalPostId, externalPostCreatedAt, now);

        this.journalist = journalist;
        this.content = content;
        this.externalPostId = externalPostId;
        this.externalPostCreatedAt = externalPostCreatedAt;
        this.transferRelated = transferRelated;

        this.contentCreatedAt = now;
        this.classificationStatus = ClassificationStatus.PENDING;
    }

    public void completeClassification(){
        this.classificationStatus = ClassificationStatus.COMPLETED;
    }

    public void failClassification(){

        if ( classificationStatus == ClassificationStatus.COMPLETED) {
            return;
        }

        this.classificationStatus = ClassificationStatus.FAILED;
    }

    public void retryClassification(){
        if ( classificationStatus == ClassificationStatus.COMPLETED) {
            return;
        }
        this.classificationStatus = ClassificationStatus.PENDING;
    }

    private static void validate(PostJournalist journalist, String content, String externalPostId, Instant externalPostCreatedAt, Instant now) {
        if (journalist == null) {
            throw new InvalidPostException("기자는 null 일수 없습니다.");
        }

        validateString(content, "Content");
        validateString(externalPostId, "ExternalPostId");

        if (externalPostCreatedAt == null || externalPostCreatedAt.isAfter(now)) {
            throw new InvalidPostException("외부 게시물 생성일이 올바르지 않습니다.");
        }
    }

    private static void validateString(String str, String fieldName) {
        if ( str == null || str.isBlank() || str.strip().equalsIgnoreCase("null")) {
            throw new InvalidPostException(fieldName + " 값이 올바르지 않습니다.");
        }
    }


}
