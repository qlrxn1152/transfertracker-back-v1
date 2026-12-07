package com.dhoon.transfertracker.internal.post.domain;

import com.dhoon.transfertracker.internal.post.exception.InvalidPostException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "post",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_post_external_post_id", columnNames = "external_post_id")
        },
        indexes = {
                @Index(name = "idx_post_related", columnList = "is_transfer_related"),
                @Index(name = "idx_post_content_created_at", columnList = "content_created_at"),
                @Index(name = "idx_post_classification_status", columnList = "classification_status")
        }
)
public class Post {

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

    @Column(name = "content_created_at", nullable = false)
    private Instant contentCreatedAt;

    @Column(name = "is_transfer_related", nullable = false)
    private boolean transferRelated;

    @Column(name = "external_post_created_at", nullable = false)
    private Instant externalPostCreatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "classification_status", nullable = false)
    private ClassificationStatus classificationStatus;


    public static Post createPost(PostJournalist journalist, String content, String externalPostId, Instant externalPostCreatedAt, boolean transferRelated) {
        return new Post(journalist, content, externalPostId, externalPostCreatedAt, transferRelated);
    }

    private Post(PostJournalist journalist, String content, String externalPostId, Instant externalPostCreatedAt, boolean transferRelated) {
        Instant now = Instant.now();

        validate(journalist, content, externalPostId, externalPostCreatedAt, now);

        this.journalist = journalist;
        this.content = content;
        this.externalPostId = externalPostId;
        this.transferRelated = transferRelated;

        this.classificationStatus = ClassificationStatus.PENDING;
        this.externalPostCreatedAt = externalPostCreatedAt;
        this.contentCreatedAt = now;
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




}
